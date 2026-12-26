package com.sanctumlabs.otp.datastore.models

import org.jetbrains.exposed.dao.id.IntIdTable
import org.jetbrains.exposed.sql.Column
import org.jetbrains.exposed.sql.javatime.CurrentDateTime
import org.jetbrains.exposed.sql.javatime.datetime
import java.time.LocalDateTime

object OtpTable : IntIdTable(name = "otps") {
    // Not unique: codes are short, so different users (or one user re-requesting a TOTP code) can get the same value
    val code: Column<String> = varchar("code", length = 10)
    val userId: Column<String> = varchar(name = "user_id", length = 255).index()
    val expiryTime: Column<LocalDateTime> = datetime(name = "expiry_time")
    // a database-side default; default(LocalDateTime.now()) is evaluated once, when the class loads
    val createdOn: Column<LocalDateTime> = datetime(name = "created_on").defaultExpression(CurrentDateTime)
    val updatedOn: Column<LocalDateTime> = datetime(name = "updated_on").defaultExpression(CurrentDateTime)
    val used: Column<Boolean> = bool(name = "used").default(false)
    // wrong guesses against this code; reaching the configured maximum also marks it used (see OtpRepository)
    val failedAttempts: Column<Int> = integer(name = "failed_attempts").default(0)
}
