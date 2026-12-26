package com.sanctumlabs.otp.plugins

import com.auth0.jwt.JWT
import com.auth0.jwt.algorithms.Algorithm
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationEnvironment
import io.ktor.server.auth.authentication
import io.ktor.server.auth.jwt.JWTPrincipal
import io.ktor.server.auth.jwt.jwt

/**
 * JWT bearer authentication for the OTP API (see Routing.kt). Tokens must be HMAC256-signed with jwt.secret and carry
 * jwt.domain as issuer and jwt.audience as audience.
 */
fun Application.configureSecurity(environment: ApplicationEnvironment) {
    authentication {
        jwt {
            val jwtAudience = environment.config.property("jwt.audience").getString()
            val jwtDomain = environment.config.property("jwt.domain").getString()
            val jwtSecret = environment.config.property("jwt.secret").getString()
            val algorithm = Algorithm.HMAC256(jwtSecret)
            realm = environment.config.property("jwt.realm").getString()
            verifier(
                JWT
                    .require(algorithm)
                    .withAudience(jwtAudience)
                    .withIssuer(jwtDomain)
                    .build()
            )
            validate { credential ->
                if (credential.payload.audience.contains(jwtAudience)) JWTPrincipal(credential.payload) else null
            }
        }
    }
}
