package com.sanctumlabs.otp.domain.generators

import com.sanctumlabs.otp.core.services.GeneratedOtpCode
import com.sanctumlabs.otp.core.services.OtpCodeGenerator
import dev.turingcomplete.kotlinonetimepassword.HmacAlgorithm
import dev.turingcomplete.kotlinonetimepassword.HmacOneTimePasswordConfig
import dev.turingcomplete.kotlinonetimepassword.HmacOneTimePasswordGenerator
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.LocalDateTime
import java.security.SecureRandom
import java.time.temporal.ChronoUnit

// number of seconds the current OTP is still valid
private const val AMOUNT_TO_ADD_IN_SECONDS = 30L

private val secureRandom = SecureRandom()

data class HmacCodeGeneratorConfig(
    val codeDigits: Int,
    val hmacAlgorithm: HmacAlgorithms = HmacAlgorithms.SHA1
)

class HmacBasedCodeGenerator(
    private val key: String,
    private val config: HmacCodeGeneratorConfig
) : OtpCodeGenerator {

    override fun generate(value: String): GeneratedOtpCode {
        val hmacConfig = HmacOneTimePasswordConfig(
            codeDigits = config.codeDigits,
            hmacAlgorithm = when (config.hmacAlgorithm) {
                HmacAlgorithms.SHA256 -> HmacAlgorithm.SHA256
                HmacAlgorithms.SHA1 -> HmacAlgorithm.SHA1
                HmacAlgorithms.SHA512 -> HmacAlgorithm.SHA512
            },
        )

        val secret = "$key{$value}"
        val encodedSecret = secret.toByteArray()

        val generator = HmacOneTimePasswordGenerator(secret = encodedSecret, config = hmacConfig)
        // A fixed counter would give a user the same code on every request. The service keeps no per-user
        // counter, so use a random one: codes are stored and checked server-side, not recomputed.
        val otpCode = generator.generate(counter = secureRandom.nextLong())

        // Calendar.MONTH is 0-based and Calendar.HOUR is 12-hour, so building the expiry from Calendar fields
        // produced a time in the past (or an exception in January).
        val expiryTime = LocalDateTime.now()
            .plusSeconds(AMOUNT_TO_ADD_IN_SECONDS)
            .truncatedTo(ChronoUnit.SECONDS)
            .toKotlinLocalDateTime()

        return GeneratedOtpCode(
            code = otpCode,
            expiryTime = expiryTime
        )
    }
}
