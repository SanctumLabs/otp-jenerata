package com.sanctumlabs.otp.domain.generators

import kotlinx.datetime.toJavaLocalDateTime
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Tag("unit")
class RandomOtpCodeGeneratorTest {

    @Test
    fun `codes have the configured number of digits`() {
        val generator = RandomOtpCodeGenerator(codeDigits = 8, validity = Duration.ofMinutes(5))

        repeat(SAMPLES) {
            val code = generator.generate().code
            assertEquals(8, code.length)
            assertTrue(code.all { it.isDigit() }, code)
        }
    }

    @Test
    fun `codes keep leading zeros`() {
        val alwaysFortyTwo = object : SecureRandom() {
            override fun nextInt(bound: Int) = 42
        }
        val generator = RandomOtpCodeGenerator(6, Duration.ofMinutes(5), random = alwaysFortyTwo)

        assertEquals("000042", generator.generate().code)
    }

    @Test
    fun `codes differ between calls`() {
        val generator = RandomOtpCodeGenerator(codeDigits = 6, validity = Duration.ofMinutes(5))

        val codes = List(SAMPLES) { generator.generate().code }.toSet()

        // 200 draws from a million values almost never repeat; a constant or input-derived source would
        assertTrue(codes.size > SAMPLES - 3, "only ${codes.size} distinct codes in $SAMPLES")
    }

    @Test
    fun `expiry is now plus the validity, in whole seconds`() {
        val clock = Clock.fixed(Instant.parse("2026-01-31T23:59:50.123Z"), ZoneOffset.UTC)
        val generator = RandomOtpCodeGenerator(6, Duration.ofSeconds(30), clock = clock)

        val expiry = generator.generate().expiryTime.toJavaLocalDateTime()

        // crosses midnight and the end of the month
        assertEquals(LocalDateTime.of(2026, 2, 1, 0, 0, 20), expiry)
    }

    @Test
    fun `rejects unsupported settings`() {
        assertThrows<IllegalArgumentException> { RandomOtpCodeGenerator(3, Duration.ofMinutes(5)) }
        assertThrows<IllegalArgumentException> { RandomOtpCodeGenerator(10, Duration.ofMinutes(5)) }
        assertThrows<IllegalArgumentException> { RandomOtpCodeGenerator(6, Duration.ZERO) }
    }

    private companion object {
        const val SAMPLES = 200
    }
}
