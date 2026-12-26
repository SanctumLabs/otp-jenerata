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
                "GBOTP_ENABLED" to "true",
                "GENERATOR_HMAC_ALGORITHM" to "SHA512",
            )
        )

        assertEquals("jwt-secret-from-env", config.getString("jwt.secret"))
        assertEquals("db-from-env", config.getString("database.name"))
        assertEquals("true", config.getString("generators.gbotp.enabled"))
        assertEquals("SHA512", config.getString("generators.tbotp.hmacAlgorithm"))
        assertEquals("SHA512", config.getString("generators.hbotp.hmacAlgorithm"))
    }

    @Test
    fun `TBOTP_ENABLED does not enable the Google generator`() {
        val config = load(mapOf("TBOTP_ENABLED" to "true"))

        assertEquals("false", config.getString("generators.gbotp.enabled"))
    }
}
