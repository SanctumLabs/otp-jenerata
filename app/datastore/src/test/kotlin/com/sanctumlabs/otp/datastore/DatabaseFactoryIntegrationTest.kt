package com.sanctumlabs.otp.datastore

import com.sanctumlabs.otp.datastore.models.OtpEntity
import com.sanctumlabs.otp.datastore.models.OtpTable
import com.sanctumlabs.otp.testfixtures.extensions.DatabaseExtension
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_DRIVER
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_DRIVER_CLASS
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_PASSWORD
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_URL
import com.sanctumlabs.otp.testfixtures.utils.DATABASE_USERNAME
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import kotlin.test.assertEquals

@ExtendWith(DatabaseExtension::class)
@Tag("integration")
class DatabaseFactoryIntegrationTest {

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

    // Called from a pool of threads other than the one that runs init, as the server's request threads are.
    private fun queryFromOtherThreads(): List<Long> = runBlocking {
        (1..QUERIES).map { async(Dispatchers.Default) { DatabaseFactory.dbQuery { OtpEntity.all().count() } } }
            .awaitAll()
    }

    @Test
    fun `dbQuery uses the latest database after init is called again`() {
        DatabaseFactory.init(params)
        // Exposed caches the transaction manager per thread, so this leaves the first database's manager on the
        // threads that started these queries.
        queryFromOtherThreads()

        // As the E2E tests do: a second init closes the first pool and connects again.
        DatabaseFactory.init(params)

        // Each query must use the new pool; one that picks up the closed pool fails with "has been closed".
        assertEquals(List(QUERIES) { 0L }, queryFromOtherThreads())
    }

    private companion object {
        const val QUERIES = 64
    }
}
