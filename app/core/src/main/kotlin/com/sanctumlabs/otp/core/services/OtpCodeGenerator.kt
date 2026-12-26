package com.sanctumlabs.otp.core.services

import kotlinx.datetime.LocalDateTime

/**
 * @param code [String] Generated OTP code value
 * @param expiryTime [LocalDateTime] When the OTP code is set to expire
 */
data class GeneratedOtpCode(
    val code: String,
    val expiryTime: LocalDateTime,
)

interface OtpCodeGenerator {

    /**
     * Generates a new code. Codes don't depend on the user: the service stores each code it issues and checks
     * submissions against the stored value, so a code only has to be unpredictable.
     * @return [GeneratedOtpCode] a new code and when it expires
     */
    fun generate(): GeneratedOtpCode
}
