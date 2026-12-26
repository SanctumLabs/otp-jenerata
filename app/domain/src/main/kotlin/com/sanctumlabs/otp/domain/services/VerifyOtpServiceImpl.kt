package com.sanctumlabs.otp.domain.services

import com.sanctumlabs.otp.core.entities.OtpVerificationStatus
import com.sanctumlabs.otp.core.entities.VerifyOtpCode
import com.sanctumlabs.otp.core.ports.OtpDataStore
import com.sanctumlabs.otp.core.services.VerifyOtpService
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import java.security.MessageDigest

/**
 * Verifies a code against the user's latest OTP code. A code verifies once: it must belong to the user, be the
 * user's most recent code, be unused and not be expired.
 */
class VerifyOtpServiceImpl(
    private val dataStore: OtpDataStore,
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
) : VerifyOtpService {

    override suspend fun execute(request: VerifyOtpCode): OtpVerificationStatus = runCatching {
        // throws NotFoundException if the user has no code; handled below as a failed verification
        val otpCode = dataStore.getLatestOtpCode(request.userId)

        if (otpCode.used) {
            return@runCatching OtpVerificationStatus.FAILED_VERIFICATION
        }

        if (!constantTimeEquals(otpCode.code, request.otpCode)) {
            // counts against the code it was compared with; at maxAttempts that code is locked (marked used)
            dataStore.recordFailedAttempt(otpCode, maxAttempts)
            return@runCatching OtpVerificationStatus.FAILED_VERIFICATION
        }

        val now = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).toJavaLocalDateTime()
        if (!now.isBefore(otpCode.expiryTime.toJavaLocalDateTime())) {
            return@runCatching OtpVerificationStatus.CODE_EXPIRED
        }

        // conditional update: if a concurrent request already used the code this throws NotFoundException
        runCatching { dataStore.markOtpAsUsed(otpCode) }
            .fold(
                onSuccess = { OtpVerificationStatus.VERIFIED },
                onFailure = { OtpVerificationStatus.FAILED_VERIFICATION }
            )
    }
        // no code on record fails like a wrong code, so the response doesn't reveal which users have codes
        .getOrElse { OtpVerificationStatus.FAILED_VERIFICATION }

    private fun constantTimeEquals(expected: String, actual: String): Boolean =
        MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), actual.toByteArray(Charsets.UTF_8))

    companion object {
        /** Wrong guesses allowed against one code before it is locked. */
        const val DEFAULT_MAX_ATTEMPTS = 3
    }
}
