package com.sanctumlabs.otp.core.ports

import com.sanctumlabs.otp.core.entities.UserId
import com.sanctumlabs.otp.core.entities.OtpCode

interface OtpDataStore {
    /**
     * Save generated OTP or updates an existing OTP
     */
    suspend fun create(otpCode: OtpCode): OtpCode

    /**
     * Find OTP code by the code by otp code & channel
     * @param code [OtpCode] passed in OTP code
     * @return [OtpCode] OTP entity
     */
    suspend fun getOtpCode(code: String): OtpCode

    /**
     * Finds the most recently created OTP code for a user. Only this code can be verified: issuing a new code
     * supersedes earlier ones.
     * @throws com.sanctumlabs.otp.core.exceptions.NotFoundException if the user has no OTP code
     */
    suspend fun getLatestOtpCode(userId: UserId): OtpCode

    /**
     * Records a wrong guess against [otpCode], the stored code the guess was compared with (it must have an id).
     * When this brings its count to [maxAttempts] the code is also marked used, so it can no longer be verified.
     * Does nothing if that code is already used. A code issued after [otpCode] was read is never affected.
     */
    suspend fun recordFailedAttempt(otpCode: OtpCode, maxAttempts: Int)

    /**
     * Finds all OtpCode(s)
     */

    suspend fun getAllByUserId(userId: UserId): Collection<OtpCode>

    suspend fun getAll(): Collection<OtpCode>

    /**
     * Marks the user's unused OTP code as used. Atomic: of concurrent calls for the same code only one succeeds.
     * @throws com.sanctumlabs.otp.core.exceptions.NotFoundException if there is no such unused code
     */
    suspend fun markOtpAsUsed(otpCode: OtpCode)
}
