package com.sanctumlabs.otp.domain.generators

import com.sanctumlabs.otp.core.services.GeneratedOtpCode
import com.sanctumlabs.otp.core.services.OtpCodeGenerator
import dev.turingcomplete.kotlinonetimepassword.GoogleAuthenticator
import kotlinx.datetime.toKotlinLocalDateTime
import java.time.LocalDateTime
import org.apache.commons.codec.binary.Base32
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date

// number of seconds the current OTP is still valid
private const val AMOUNT_TO_ADD_IN_SECONDS = 30L

class GoogleCodeGenerator(private val key: String) : OtpCodeGenerator {

    override fun generate(value: String): GeneratedOtpCode {
        // Include the user, as the other generators do; with the key alone every user got the same code.
        // GoogleAuthenticator expects a Base32 secret and drops other characters, so encode it.
        val encodedSecret = Base32().encode("$key{$value}".toByteArray(Charsets.UTF_8))

        val currentTime = Date(System.currentTimeMillis())

        val generator = GoogleAuthenticator(encodedSecret)

        val otpCode = generator.generate(timestamp = currentTime)

        // Calendar.MONTH is 0-based and Calendar.HOUR is 12-hour, so building the expiry from Calendar fields
        // produced a time in the past (or an exception in January).
        val expiryTime = LocalDateTime.ofInstant(currentTime.toInstant(), ZoneId.systemDefault())
            .plusSeconds(AMOUNT_TO_ADD_IN_SECONDS)
            .truncatedTo(ChronoUnit.SECONDS)
            .toKotlinLocalDateTime()

        return GeneratedOtpCode(
            code = otpCode,
            expiryTime = expiryTime
        )
    }
}
