package com.sanctumlabs.otp.testfixtures.utils

const val POSTGRESQL_VERSION = "postgres:15"
const val POSTGRESQL_DATABASE_PORT = 5432

const val DATABASE_DRIVER = "postgresql"
const val DATABASE_DRIVER_CLASS = "org.testcontainers.jdbc.ContainerDatabaseDriver"
const val DATABASE_USERNAME = "otp-user"
const val DATABASE_PASSWORD = "otp-password"
const val DATABASE_NAME = "otpdb"
// Postgres 15, as in docker-compose.yml (without a tag the driver uses 9.6).
// TC_DAEMON keeps the container up when DatabaseFactory.init closes the last pool to it; without it the
// Testcontainers driver stops the container and the next test can hit a database that is going away.
const val DATABASE_URL = "jdbc:tc:postgresql:15:///$DATABASE_NAME?TC_DAEMON=true"
