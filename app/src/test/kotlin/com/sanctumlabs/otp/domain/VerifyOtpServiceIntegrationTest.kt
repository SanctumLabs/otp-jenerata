package com.sanctumlabs.otp.domain

import com.sanctumlabs.otp.core.entities.OtpCode
import com.sanctumlabs.otp.core.entities.OtpVerificationStatus
import com.sanctumlabs.otp.core.entities.UserId
import com.sanctumlabs.otp.core.entities.VerifyOtpCode
import com.sanctumlabs.otp.core.ports.OtpDataStore
import com.sanctumlabs.otp.datastore.OtpDatastoreImpl
import com.sanctumlabs.otp.datastore.OtpRepository
import com.sanctumlabs.otp.datastore.models.OtpEntity
import com.sanctumlabs.otp.datastore.models.OtpTable
import com.sanctumlabs.otp.domain.services.VerifyOtpServiceImpl
import com.sanctumlabs.otp.testfixtures.utils.generateRandomString
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toJavaLocalDateTime
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.exposed.sql.transactions.transaction
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.extension.RegisterExtension
import org.koin.core.component.inject
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.junit5.KoinTestExtension
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.days

@Tag("integration")
class VerifyOtpServiceIntegrationTest : BaseIntegrationTest(), KoinTest {
    private val otpDatastore by inject<OtpDataStore>()
    private val otpRepository by inject<OtpRepository>()
    private val verifyOtpService by inject<VerifyOtpServiceImpl>()

    @JvmField
    @RegisterExtension
    val koinTestExtension = KoinTestExtension.create {
        modules(
            module {
                single { OtpRepository }
                single<OtpDataStore> { OtpDatastoreImpl(get()) }
                single { VerifyOtpServiceImpl(get()) }
            })
    }

    @Test
    fun `context is created for the test`() {
        assertNotNull(otpRepository)
        assertNotNull(otpDatastore)
        assertNotNull(verifyOtpService)
    }

    @Test
    fun `should return CODE_EXPIRED when verifying otp code for user id that was initially generated`() {
        val code = generateRandomString(6)
        val userCode = generateRandomString(12)
        val userId = UserId(value = userCode)
        val expiryTime = LocalDateTime(2023, 1, 1, 1, 1)
        val used = false
        val otpCode = OtpCode(code = code, userId = userId, expiryTime = expiryTime, used = used)

        // insert an existing record
        val savedOtpRecord = runBlocking {
            assertDoesNotThrow {
                otpRepository.insert(otpCode)
            }
        }

        assertNotNull(savedOtpRecord)
        assertEquals(savedOtpRecord.code, code)
        assertEquals(savedOtpRecord.used, used)
        assertEquals(savedOtpRecord.userId, userId.value)
        assertEquals(savedOtpRecord.expiryTime, expiryTime.toJavaLocalDateTime())

        val request = VerifyOtpCode(
            otpCode = code,
            userId = userId
        )

        val actual = assertDoesNotThrow {
            runBlocking {
                verifyOtpService.execute(request)
            }
        }

        assertEquals(actual, OtpVerificationStatus.CODE_EXPIRED)
    }

    @Test
    fun `should successfully verify otp code for user id that was initially generated`() {
        // PostgreSQL stores timestamps with microsecond precision
        val currentTime = Instant.fromEpochMilliseconds(Clock.System.now().toEpochMilliseconds())

        val code = generateRandomString(6)
        val userCode = generateRandomString(12)
        val userId = UserId(value = userCode)
        val expiryTime = currentTime.plus(1.days).toLocalDateTime(TimeZone.currentSystemDefault())
        val used = false
        val otpCode = OtpCode(code = code, userId = userId, expiryTime = expiryTime, used = used)

        // insert an existing record
        val savedOtpRecord = runBlocking {
            assertDoesNotThrow {
                otpRepository.insert(otpCode)
            }
        }

        assertNotNull(savedOtpRecord)
        assertEquals(savedOtpRecord.code, code)
        assertEquals(savedOtpRecord.used, used)
        assertEquals(savedOtpRecord.userId, userId.value)
        assertEquals(savedOtpRecord.expiryTime, expiryTime.toJavaLocalDateTime())

        val request = VerifyOtpCode(
            otpCode = code,
            userId = userId
        )

        val actual = assertDoesNotThrow {
            runBlocking {
                verifyOtpService.execute(request)
            }
        }

        assertEquals(actual, OtpVerificationStatus.VERIFIED)

        // check that we actually updated the OTP record
        val updatedOtpRecord = transaction { OtpEntity.find { OtpTable.code eq code }.firstOrNull() }

        assertNotNull(updatedOtpRecord)
        assertEquals(updatedOtpRecord.code, code)
        assertEquals(updatedOtpRecord.used, true)
        assertEquals(updatedOtpRecord.userId, userId.value)
        assertEquals(updatedOtpRecord.expiryTime, expiryTime.toJavaLocalDateTime())
    }

    @Test
    fun `should return FAILED_VERIFICATION if the user has no OTP code`() {
        val request = VerifyOtpCode(
            otpCode = "123456",
            userId = UserId("09876")
        )

        val actual = runBlocking { verifyOtpService.execute(request) }

        assertEquals(OtpVerificationStatus.FAILED_VERIFICATION, actual)
    }

    @Test
    fun `should verify a code only once and only for the user it was issued to`() {
        val expiryTime = Clock.System.now().plus(1.days).toLocalDateTime(TimeZone.currentSystemDefault())
        val owner = UserId("owner-${generateRandomString(12)}")
        val otherUser = UserId("other-${generateRandomString(12)}")
        // fixed, distinct codes: random ones could collide, and the other user's code would then legitimately verify
        val code = "111111"

        runBlocking {
            otpRepository.insert(OtpCode(code = code, userId = owner, expiryTime = expiryTime))
            otpRepository.insert(OtpCode(code = "222222", userId = otherUser, expiryTime = expiryTime))

            assertEquals(
                OtpVerificationStatus.FAILED_VERIFICATION,
                verifyOtpService.execute(VerifyOtpCode(otpCode = code, userId = otherUser))
            )
            assertEquals(OtpVerificationStatus.VERIFIED, verifyOtpService.execute(VerifyOtpCode(code, owner)))
            assertEquals(
                OtpVerificationStatus.FAILED_VERIFICATION,
                verifyOtpService.execute(VerifyOtpCode(code, owner))
            )
        }
    }

    @Test
    fun `should lock a code after three wrong guesses and allow it after two`() {
        val expiryTime = Clock.System.now().plus(1.days).toLocalDateTime(TimeZone.currentSystemDefault())
        val lockedUser = UserId("locked-${generateRandomString(12)}")
        val allowedUser = UserId("allowed-${generateRandomString(12)}")

        runBlocking {
            otpRepository.insert(OtpCode(code = "111111", userId = lockedUser, expiryTime = expiryTime))
            otpRepository.insert(OtpCode(code = "222222", userId = allowedUser, expiryTime = expiryTime))

            repeat(3) { verifyOtpService.execute(VerifyOtpCode("000000", lockedUser)) }
            assertEquals(
                OtpVerificationStatus.FAILED_VERIFICATION,
                verifyOtpService.execute(VerifyOtpCode("111111", lockedUser))
            )

            repeat(2) { verifyOtpService.execute(VerifyOtpCode("000000", allowedUser)) }
            assertEquals(OtpVerificationStatus.VERIFIED, verifyOtpService.execute(VerifyOtpCode("222222", allowedUser)))
        }
    }
}
