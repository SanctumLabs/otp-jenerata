package com.sanctumlabs.otp

import com.sanctumlabs.otp.domain.BaseIntegrationTest
import com.sanctumlabs.otp.plugins.configureRateLimitPlugin
import com.sanctumlabs.otp.plugins.configureRouting
import com.sanctumlabs.otp.plugins.configureSecurity
import com.sanctumlabs.otp.plugins.plugins
import com.sanctumlabs.otp.utils.testAppConfig
import com.sanctumlabs.otp.utils.testJwtToken
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
import org.junit.jupiter.api.Assertions.assertNotEquals
import io.ktor.server.config.MapApplicationConfig
import io.ktor.http.contentType
import io.ktor.http.ContentType
import io.ktor.client.request.setBody
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.testing.testApplication
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test

@Tag("integration")
class ApplicationTest : BaseIntegrationTest() {
    @Test
    fun testRoot() = testApplication {
        environment {
            config = testAppConfig
        }

        application {
            configureSecurity(this.environment)
            configureRateLimitPlugin()
            configureRouting()
        }
        client.get("/health").apply {
            assertEquals(HttpStatusCode.OK, status)
            assertEquals("Healthy", bodyAsText())
        }
    }

    @Test
    fun `all plugins install and the application serves requests`() = testApplication {
        environment {
            config = testAppConfig
        }

        application {
            plugins()
        }
        client.get("/health").apply {
            assertEquals(HttpStatusCode.OK, status)
        }
    }

    @Test
    fun `OTP routes are rate limited per user`() = testApplication {
        environment {
            config = MapApplicationConfig(
                "jwt.domain" to "https://jwt-provider-domain/",
                "jwt.audience" to "jwt-audience",
                "jwt.realm" to "otp",
                "jwt.secret" to "secret",
                "rateLimit.limit" to "2",
                "rateLimit.refillPeriodSeconds" to "60",
            )
        }

        application {
            plugins()
        }

        suspend fun verify(userId: String) = client.post("/api/v1/otp/verify") {
            contentType(ContentType.Application.Json)
            bearerAuth(testJwtToken())
            setBody("""{"userId":"$userId","code":"123456"}""")
        }.status

        assertNotEquals(HttpStatusCode.TooManyRequests, verify("alice"))
        assertNotEquals(HttpStatusCode.TooManyRequests, verify("alice"))
        assertEquals(HttpStatusCode.TooManyRequests, verify("alice"))
        // another user has their own allowance
        assertNotEquals(HttpStatusCode.TooManyRequests, verify("bob"))
    }

    @Test
    fun `OTP routes require a valid JWT`() = testApplication {
        environment {
            config = testAppConfig
        }

        application {
            plugins()
        }
        client.post("/api/v1/otp").apply {
            assertEquals(HttpStatusCode.Unauthorized, status)
        }
        client.post("/api/v1/otp/verify") {
            bearerAuth("not-a-jwt")
        }.apply {
            assertEquals(HttpStatusCode.Unauthorized, status)
        }
    }

    @Test
    fun `the demo session route is gone`() = testApplication {
        environment {
            config = testAppConfig
        }

        application {
            plugins()
        }
        client.get("/session/increment").apply {
            assertEquals(HttpStatusCode.NotFound, status)
        }
    }
}
