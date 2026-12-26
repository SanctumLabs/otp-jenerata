package com.sanctumlabs.otp.di

import com.sanctumlabs.otp.config.Config
import com.sanctumlabs.otp.core.services.CreateOtpService
import com.sanctumlabs.otp.core.services.OtpCodeGenerator
import com.sanctumlabs.otp.core.services.VerifyOtpService
import com.sanctumlabs.otp.domain.generators.RandomOtpCodeGenerator
import com.sanctumlabs.otp.domain.services.CreateOtpServiceImpl
import com.sanctumlabs.otp.domain.services.VerifyOtpServiceImpl
import org.koin.dsl.module
import java.time.Duration

val domainModule = module {
    single<OtpCodeGenerator> {
        val config = get<Config>()
        RandomOtpCodeGenerator(
            codeDigits = config.getPropertyOrThrow("generator.codeDigits").toInt(),
            validity = Duration.ofSeconds(config.getPropertyOrThrow("generator.validitySeconds").toLong()),
        )
    }
    single<CreateOtpService> { CreateOtpServiceImpl(get(), get()) }
    single<VerifyOtpService> {
        val maxAttempts = get<Config>().getProperty(
            "verification.maxAttempts",
            "${VerifyOtpServiceImpl.DEFAULT_MAX_ATTEMPTS}"
        ).toInt()
        VerifyOtpServiceImpl(get(), maxAttempts)
    }
}
