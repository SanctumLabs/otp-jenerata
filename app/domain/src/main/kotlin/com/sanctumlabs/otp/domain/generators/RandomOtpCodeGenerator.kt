package com.sanctumlabs.otp.domain.generators

import com.sanctumlabs.otp.core.services.GeneratedOtpCode
import com.sanctumlabs.otp.core.services.OtpCodeGenerator
import kotlinx.datetime.toKotlinLocalDateTime
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * Generates codes of [codeDigits] random decimal digits that are valid for [validity].
 *
 * Every digit string is equally likely, and nothing about a code can be derived from the user, the time or a
 * server key. The expiry is in the server's local time, the clock that VerifyOtpServiceImpl compares it with.
 */
class RandomOtpCodeGenerator(
    private val codeDigits: Int,
    private val validity: Duration,
    private val random: SecureRandom = SecureRandom(),
    private val clock: Clock = Clock.systemDefaultZone(),
) : OtpCodeGenerator {

    init {
        require(codeDigits in MIN_DIGITS..MAX_DIGITS) {
            "codeDigits must be $MIN_DIGITS to $MAX_DIGITS, was $codeDigits"
        }
        require(!validity.isNegative && !validity.isZero) { "validity must be positive, was $validity" }
    }

    private val bound = (1..codeDigits).fold(1) { acc, _ -> acc * DECIMAL_BASE }

    override fun generate(): GeneratedOtpCode {
        val code = random.nextInt(bound).toString().padStart(codeDigits, '0')
        val expiryTime = LocalDateTime.now(clock).plus(validity).truncatedTo(ChronoUnit.SECONDS)
        return GeneratedOtpCode(code = code, expiryTime = expiryTime.toKotlinLocalDateTime())
    }

    private companion object {
        const val DECIMAL_BASE = 10
        const val MIN_DIGITS = 4

        // 10^9 is the largest power of ten that fits in an Int
        const val MAX_DIGITS = 9
    }
}
