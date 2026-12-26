package com.sanctumlabs.otp.domain.services

import com.sanctumlabs.otp.core.entities.OtpCode
import com.sanctumlabs.otp.core.entities.OtpVerificationStatus
import com.sanctumlabs.otp.core.entities.UserId
import com.sanctumlabs.otp.core.entities.VerifyOtpCode
import com.sanctumlabs.otp.core.ports.OtpDataStore
import com.sanctumlabs.otp.core.exceptions.NotFoundException
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coJustRun
import io.mockk.mockk
import io.mockk.coVerifySequence
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.toKotlinLocalDateTime
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import java.time.LocalDateTime
import kotlin.test.assertEquals

@Tag("unit")
class VerifyOtpServiceImplTest {
    private val mockDataStore = mockk<OtpDataStore>()
    private val coVerifyOtpService = VerifyOtpServiceImpl(mockDataStore)

    @Test
    fun `should return FAILED_VERIFICATION if the user has no OTP code`() {
        coEvery {
            mockDataStore.getLatestOtpCode(any())
        } throws NotFoundException("OTP code not found")

        val request = VerifyOtpCode(
            otpCode = "123456",
            userId = UserId("09876")
        )

        val actual = runBlocking { coVerifyOtpService.execute(request) }

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, actual)

        coVerify {
            mockDataStore.getLatestOtpCode(request.userId)
        }
    }

    @Test
    fun `should return OtpVerificationStatus_VERIFIED if OTP expiry time is after now`() {
        val code = "123456"
        val userId = UserId("09876")
        val expiryTime = LocalDateTime.now().plusMinutes(5).toKotlinLocalDateTime()

        val otpCode = OtpCode(
            code = code,
            userId = userId,
            expiryTime = expiryTime
        )

        coEvery {
            mockDataStore.getLatestOtpCode(any())
        } returns otpCode

        coJustRun {
            mockDataStore.markOtpAsUsed(any())
        }

        val request = VerifyOtpCode(
            otpCode = code,
            userId = userId
        )

        val actual = assertDoesNotThrow {
            runBlocking {
                coVerifyOtpService.execute(request)
            }
        }

        assertEquals(OtpVerificationStatus.VERIFIED, actual)

        coVerify {
            mockDataStore.getLatestOtpCode(request.userId)
            mockDataStore.markOtpAsUsed(otpCode)
        }
    }

    @Test
    fun `should return OtpVerificationStatus_CODE_EXPIRED if OTP expiry time is before now`() {
        val code = "123456"
        val userId = UserId("09876")
        val expiryTime = LocalDateTime.now().minusMinutes(10).toKotlinLocalDateTime()

        val otpCode = OtpCode(
            code = code,
            userId = userId,
            expiryTime = expiryTime
        )

        coEvery {
            mockDataStore.getLatestOtpCode(any())
        } returns otpCode

        val request = VerifyOtpCode(
            otpCode = code,
            userId = userId
        )

        val actual = assertDoesNotThrow {
            runBlocking {
                coVerifyOtpService.execute(request)
            }
        }

        assertEquals(OtpVerificationStatus.CODE_EXPIRED, actual)

        coVerify {
            mockDataStore.getLatestOtpCode(request.userId)
        }

        coVerify(exactly = 0) {
            mockDataStore.markOtpAsUsed(any())
        }
    }

    @Test
    fun `should return OtpVerificationStatus_FAILED_VERIFICATION if there is a failure marking otp as used`() {
        val code = "123456"
        val userId = UserId("09876")
        val expiryTime = LocalDateTime.now().plusMinutes(10).toKotlinLocalDateTime()

        val otpCode = OtpCode(
            code = code,
            userId = userId,
            expiryTime = expiryTime
        )

        coEvery {
            mockDataStore.getLatestOtpCode(any())
        } returns otpCode

        coEvery {
            mockDataStore.markOtpAsUsed(any())
        } throws Exception("Failed to mark OTP as used")

        val request = VerifyOtpCode(
            otpCode = code,
            userId = userId
        )

        val actual = assertDoesNotThrow {
            runBlocking {
                coVerifyOtpService.execute(request)
            }
        }

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, actual)

        coVerifySequence {
            mockDataStore.getLatestOtpCode(request.userId)
            mockDataStore.markOtpAsUsed(otpCode)
        }
    }

    private fun validOtpCode(code: String = "123456", used: Boolean = false) = OtpCode(
        code = code,
        userId = UserId("09876"),
        expiryTime = LocalDateTime.now().plusMinutes(5).toKotlinLocalDateTime(),
        used = used
    )

    private fun verify(code: String): OtpVerificationStatus = runBlocking {
        coVerifyOtpService.execute(VerifyOtpCode(otpCode = code, userId = UserId("09876")))
    }

    @Test
    fun `should return FAILED_VERIFICATION and not use the code if the code does not match`() {
        val latest = validOtpCode()
        coEvery { mockDataStore.getLatestOtpCode(any()) } returns latest
        coJustRun { mockDataStore.recordFailedAttempt(any(), any()) }

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, verify("654321"))

        coVerify(exactly = 0) { mockDataStore.markOtpAsUsed(any()) }
        // a wrong guess counts against the code it was compared with, with the default limit
        coVerify(exactly = 1) {
            mockDataStore.recordFailedAttempt(latest, VerifyOtpServiceImpl.DEFAULT_MAX_ATTEMPTS)
        }
    }

    @Test
    fun `should return FAILED_VERIFICATION if the code was already used`() {
        coEvery { mockDataStore.getLatestOtpCode(any()) } returns validOtpCode(used = true)

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, verify("123456"))

        coVerify(exactly = 0) { mockDataStore.markOtpAsUsed(any()) }
        coVerify(exactly = 0) { mockDataStore.recordFailedAttempt(any(), any()) }
    }

    @Test
    fun `should return FAILED_VERIFICATION if a concurrent request used the code first`() {
        coEvery { mockDataStore.getLatestOtpCode(any()) } returns validOtpCode()
        coEvery { mockDataStore.markOtpAsUsed(any()) } throws NotFoundException("No unused OTP")

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, verify("123456"))
    }

    @Test
    fun `should look the code up by user, not by code value`() {
        coEvery { mockDataStore.getLatestOtpCode(any()) } returns validOtpCode()
        coJustRun { mockDataStore.markOtpAsUsed(any()) }

        assertEquals(OtpVerificationStatus.VERIFIED, verify("123456"))

        coVerify(exactly = 1) { mockDataStore.getLatestOtpCode(UserId("09876")) }
        coVerify(exactly = 0) { mockDataStore.getOtpCode(any()) }
    }
}
