package com.sanctumlabs.otp.domain.generators

import org.junit.jupiter.api.Tag
import kotlin.test.assertTrue
import java.time.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.Test
import kotlin.test.assertNotEquals

@Tag("unit")
class GoogleCodeGeneratorTest {
    private val key = "1234567"
    private val googleCodeGenerator by lazy {
        GoogleCodeGenerator(key)
    }

    @Test
    fun `should always generate a new OTP code for the different secrets`() {
        val secretOne = "secret"
        val secretTwo = "secretTwo"
        val actualOne = assertDoesNotThrow {
            googleCodeGenerator.generate(secretOne)
        }

        // new codes are generated every 30 seconds
        Thread.sleep(30000)

        val actualTwo = assertDoesNotThrow {
            googleCodeGenerator.generate(secretTwo)
        }

        assertNotEquals(actualOne.code, actualTwo.code)
    }

    @Test
    fun `should expire about 30 seconds from now`() {
        val before = LocalDateTime.now()
        val expiry = googleCodeGenerator.generate("user").expiryTime.toJavaLocalDateTime()

        assertTrue(expiry.isAfter(before.plusSeconds(28)) && expiry.isBefore(before.plusSeconds(32)))
    }

    @Test
    fun `should generate different codes for different users at the same time`() {
        val codes = (1..5).map { googleCodeGenerator.generate("user-$it").code }.toSet()

        assertTrue(codes.size > 1)
    }
}
