package com.sanctumlabs.otp.datastore

import com.sanctumlabs.otp.core.entities.OtpCode
import com.sanctumlabs.otp.core.entities.UserId
import com.sanctumlabs.otp.core.exceptions.DatabaseException
import com.sanctumlabs.otp.core.exceptions.NotFoundException
import com.sanctumlabs.otp.core.ports.OtpDataStore

class OtpDatastoreImpl(private val otpRepository: OtpRepository) : OtpDataStore {

    override suspend fun create(otpCode: OtpCode): OtpCode = runCatching {
        otpRepository.insert(otpCode)
        otpCode
    }
        .getOrElse { throw DatabaseException("Failed to create OTP code $otpCode", it) }

    override suspend fun markOtpAsUsed(otpCode: OtpCode) {
        val updated = runCatching { otpRepository.markAsUsed(otpCode.code, otpCode.userId.value) }
            .getOrElse { throw DatabaseException("Failed to mark OTP for ${otpCode.userId} as used", it) }

        if (updated == 0) {
            throw NotFoundException("No unused OTP for ${otpCode.userId}")
        }
    }

    override suspend fun recordFailedAttempt(otpCode: OtpCode, maxAttempts: Int) {
        val id = requireNotNull(otpCode.id) { "Cannot record a failed attempt against an OTP that is not stored" }
        runCatching { otpRepository.recordFailedAttempt(id, maxAttempts) }
            .getOrElse { throw DatabaseException("Failed to record a failed attempt for ${otpCode.userId}", it) }
    }

    override suspend fun getLatestOtpCode(userId: UserId): OtpCode {
        val otpEntity = otpRepository.findLatestByUserId(userId.value)
            ?: throw NotFoundException("No OTP for $userId")
        return mapModelToEntity(otpEntity)
    }

    override suspend fun getOtpCode(code: String): OtpCode {
        val otpEntity = otpRepository.findByCode(code) ?: throw NotFoundException("Otp $code not found")
        return mapModelToEntity(otpEntity)
    }

    override suspend fun getAll(): Collection<OtpCode> = runCatching { otpRepository.findAll() }
        .mapCatching { it.map(::mapModelToEntity) }
        .getOrElse { throw DatabaseException("Failed to get all OTP codes", it) }

    override suspend fun getAllByUserId(userId: UserId): Collection<OtpCode> = runCatching {
        otpRepository.findAllByUserId(userId.value)
    }
        .mapCatching { it.map(::mapModelToEntity) }
        .getOrElse { throw DatabaseException("Failed to get all OTP codes", it) }
}
