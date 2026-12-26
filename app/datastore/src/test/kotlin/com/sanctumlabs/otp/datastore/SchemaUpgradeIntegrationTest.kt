package com.sanctumlabs.otp.datastore

import com.sanctumlabs.otp.datastore.models.OtpEntity
import com.sanctumlabs.otp.datastore.models.OtpTable
import com.sanctumlabs.otp.testfixtures.extensions.DatabaseExtension
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_DRIVER
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_DRIVER_CLASS
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_PASSWORD
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_URL
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_USERNAME
import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.javatime.datetime
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import java.time.LocalDateTime
import kotlin.test.assertEquals

/**
 * Starting the service against a database created by an earlier version must bring the schema up to date.
 */
@ExtendWith(DatabaseExtension::class)
@Tag("integration")
class SchemaUpgradeIntegrationTest {

    /** The `otps` table as released before codes stopped being unique and failed attempts were counted. */
    private object LegacyOtpTable : IntIdTable(name = "otps") {
        val code: Column<String> = varchar("code", length = 10).uniqueIndex()
        val userId: Column<String> = varchar(name = "user_id", length = 255)
        val expiryTime: Column<LocalDateTime> = datetime(name = "expiry_time")
        val createdOn: Column<LocalDateTime> = datetime(name = "created_on").default(LocalDateTime.now())
        val updatedOn: Column<LocalDateTime> = datetime(name = "updated_on").default(LocalDateTime.now())
        val used: Column<Boolean> = bool(name = "used").default(false)
    }

    private val params = DatabaseParams(
        driver = DATABASE_DRIVER,
        url = DATABASE_URL,
        driverClass = DATABASE_DRIVER_CLASS,
        username = DATABASE_USERNAME,
        password = DATABASE_PASSWORD
    )

    @AfterEach
    fun teardown() {
        transaction { SchemaUtils.drop(OtpTable) }
    }

    @Test
    fun `init upgrades a table created by an earlier version`() {
        val legacy = DatabaseFactory.init(params)
        transaction(legacy) {
            SchemaUtils.drop(OtpTable)
            SchemaUtils.create(LegacyOtpTable)
        }

        val database = DatabaseFactory.init(params)

        transaction(database) {
            // two users can now hold the same code, and new rows count failed attempts from zero
            listOf("owner-a", "owner-b").forEach { user ->
                OtpEntity.new {
                    code = "123456"
                    userId = user
                    expiryTime = LocalDateTime.now().plusMinutes(5)
                }
            }
            val rows = OtpEntity.find { OtpTable.code eq "123456" }.toList()
            assertEquals(2, rows.size)
            assertEquals(listOf(0, 0), rows.map { it.failedAttempts })
        }
    }
}
