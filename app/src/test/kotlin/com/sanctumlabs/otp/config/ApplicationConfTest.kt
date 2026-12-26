package com.sanctumlabs.otp.config

import com.typesafe.config.Config
import com.typesafe.config.ConfigFactory
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals

@Tag("unit")
class ApplicationConfTest {

    // ${?VAR} substitutions look the path up in the config first, so root keys stand in for environment variables
    private fun load(env: Map<String, String> = emptyMap()): Config =
        ConfigFactory.parseMap(env)
            .withFallback(ConfigFactory.parseResources("application.conf"))
            .resolve()

    @Test
    fun `environment variables override the defaults`() {
        val config = load(
            mapOf(
                "JWT_SECRET" to "jwt-secret-from-env",
                "DATABASE_NAME" to "db-from-env",
                "OTP_CODE_DIGITS" to "8",
                "OTP_VALIDITY_SECONDS" to "60",
            )
        )

        assertEquals("jwt-secret-from-env", config.getString("jwt.secret"))
        assertEquals("db-from-env", config.getString("database.name"))
        assertEquals(8, config.getInt("generator.codeDigits"))
        assertEquals(60, config.getInt("generator.validitySeconds"))
    }

    @Test
    fun `codes default to six digits valid for five minutes`() {
        val config = load()

        assertEquals(6, config.getInt("generator.codeDigits"))
        assertEquals(300, config.getInt("generator.validitySeconds"))
    }
}
