package com.sanctumlabs.otp.plugins

import com.sanctumlabs.otp.api.otpApiRoutes
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.auth.authenticate
import io.ktor.server.response.respondText
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun Application.configureRouting() {
    routing {
        get("/health") {
            call.respondText("Healthy")
        }

        // callers must present a valid JWT (see Security.kt); /health stays open for probes.
        // Inside that, each user's requests are rate limited (see RateLimitPlugin.kt).
        authenticate {
            rateLimit(OTP_RATE_LIMIT) {
                otpApiRoutes()
            }
        }
    }
}
