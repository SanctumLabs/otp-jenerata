package com.sanctumlabs.otp.datastore

import com.sanctumlabs.otp.datastore.models.OtpTable
import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import kotlinx.coroutines.Dispatchers
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.transactions.TransactionManager
import org.jetbrains.exposed.sql.transactions.experimental.newSuspendedTransaction
import org.jetbrains.exposed.sql.transactions.transaction

object DatabaseFactory {
    private var dataSource: HikariDataSource? = null
    private var database: Database? = null

    /**
     * Connects to the database and creates the schema. Calling it again closes the previous connection pool,
     * so re-initialising (as the tests do) does not leak connections.
     */
    fun init(config: DatabaseParams): Database {
        database?.let { TransactionManager.closeAndUnregister(it) }
        dataSource?.close()
        val newDataSource = createDataSource(
            dbUrl = config.url,
            user = config.username,
            dbPassword = config.password,
            driverName = config.driverClass
        )
        val database = Database.connect(newDataSource)
        this.dataSource = newDataSource
        this.database = database

        transaction(database) {
            if (config.cleanDB) {
                SchemaUtils.drop(OtpTable)
                SchemaUtils.create(OtpTable)
            } else {
                // also adds columns introduced since the table was created (e.g. failed_attempts)
                SchemaUtils.createMissingTablesAndColumns(OtpTable)
            }
        }

        return database
    }

    private fun createDataSource(
        dbUrl: String,
        user: String,
        dbPassword: String,
        driverName: String
    ): HikariDataSource {
        return HikariDataSource(HikariConfig()
            .apply {
                jdbcUrl = dbUrl
                username = user
                password = dbPassword
                driverClassName = driverName
                isAutoCommit = true
                transactionIsolation = "TRANSACTION_REPEATABLE_READ"
                addDataSourceProperty("cachePrepStmts", "true")
                addDataSourceProperty("prepStmtCacheSize", "250")
                addDataSourceProperty("prepStmtCacheSqlLimit", "2048")
                validate()
            })
    }

    suspend fun <T> dbQuery(block: suspend () -> T): T =
        newSuspendedTransaction(Dispatchers.IO) { block() }
}
