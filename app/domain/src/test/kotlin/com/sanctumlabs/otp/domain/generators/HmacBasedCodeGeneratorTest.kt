package com.sanctumlabs.otp.domain.generators

import org.junit.jupiter.api.Tag
import kotlin.test.assertTrue
import java.time.LocalDateTime
import kotlinx.datetime.toJavaLocalDateTime
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@Tag("unit")
class HmacBasedCodeGeneratorTest {
    private val codeDigits = 6
    private val key = "1234567"

    private val hmacConfig = HmacCodeGeneratorConfig(
        codeDigits = codeDigits,
        hmacAlgorithm = HmacAlgorithms.SHA1,
    )

    private val hmacBasedOtpCodeGenerator by lazy {
        HmacBasedCodeGenerator(key, hmacConfig)
    }

    @Test
    fun `should always generate a new OTP code for the different secrets`() {
        val secretOne = "secret"
        val secretTwo = "secretTwo"
        val actualOne = assertDoesNotThrow {
            hmacBasedOtpCodeGenerator.generate(secretOne)
        }

        val actualTwo = assertDoesNotThrow {
            hmacBasedOtpCodeGenerator.generate(secretTwo)
        }

        assertNotEquals(actualOne, actualTwo)
        assertEquals(codeDigits, actualOne.code.length)
        assertEquals(codeDigits, actualTwo.code.length)
    }

    @Test
    fun `should expire about 30 seconds from now`() {
        val before = LocalDateTime.now()
        val expiry = hmacBasedOtpCodeGenerator.generate("user").expiryTime.toJavaLocalDateTime()

        assertTrue(expiry.isAfter(before.plusSeconds(28)) && expiry.isBefore(before.plusSeconds(32)))
    }

    @Test
    fun `should not generate the same code on every request for a user`() {
        val codes = (1..5).map { hmacBasedOtpCodeGenerator.generate("user").code }.toSet()

        assertTrue(codes.size > 1)
    }
}
