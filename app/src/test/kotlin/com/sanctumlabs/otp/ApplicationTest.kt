package com.sanctumlabs.otp

import com.sanctumlabs.otp.domain.BaseIntegrationTest
import com.sanctumlabs.otp.plugins.configureRouting
import com.sanctumlabs.otp.plugins.configureSecurity
import com.sanctumlabs.otp.plugins.plugins
import com.sanctumlabs.otp.utils.testAppConfig
import io.ktor.client.request.bearerAuth
import io.ktor.client.request.get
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
