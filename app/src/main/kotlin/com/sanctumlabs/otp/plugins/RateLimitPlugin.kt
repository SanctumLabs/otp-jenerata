package com.sanctumlabs.otp.plugins

import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.doublereceive.DoubleReceive
import io.ktor.server.plugins.origin
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.request.receiveText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Duration.Companion.seconds

/** Rate limiter applied to the OTP routes (see Routing.kt). */
val OTP_RATE_LIMIT = RateLimitName("otp")

private const val DEFAULT_RATE_LIMIT = 5
private const val DEFAULT_REFILL_PERIOD_SECONDS = 60L

/**
 * Limits requests per OTP user: the key is the userId in the JSON body, so guesses for one user are limited however
 * many clients send them. Requests without a readable userId share a key per client address. Counters are kept in
 * memory, per instance.
 */
fun Application.configureRateLimitPlugin() {
    val limit = environment.config.propertyOrNull("rateLimit.limit")?.getString()?.toInt() ?: DEFAULT_RATE_LIMIT
    val refillPeriod = (
        environment.config.propertyOrNull("rateLimit.refillPeriodSeconds")?.getString()?.toLong()
            ?: DEFAULT_REFILL_PERIOD_SECONDS
        ).seconds

    // lets the limiter read the body and the route handler read it again
    install(DoubleReceive)

    install(RateLimit) {
        register(OTP_RATE_LIMIT) {
            rateLimiter(limit = limit, refillPeriod = refillPeriod)
            requestKey { call ->
                runCatching {
                    Json.parseToJsonElement(call.receiveText()).jsonObject["userId"]?.jsonPrimitive?.content
                }.getOrNull() ?: "address:${call.request.origin.remoteHost}"
            }
        }
    }
}
