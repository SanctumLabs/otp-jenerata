package com.sanctumlabs.otp.datastore

import com.sanctumlabs.otp.core.entities.OtpCode
import com.sanctumlabs.otp.datastore.DatabaseFactory.dbQuery
import com.sanctumlabs.otp.datastore.models.OtpEntity
import com.sanctumlabs.otp.datastore.models.OtpTable
import kotlinx.datetime.toJavaLocalDateTime
import org.jetbrains.exposed.sql.SortOrder
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.max
import org.jetbrains.exposed.sql.select
import org.jetbrains.exposed.sql.transactions.transaction
import org.jetbrains.exposed.sql.update

object OtpRepository {

    suspend fun insert(otpCode: OtpCode): OtpEntity = dbQuery {
        OtpEntity.new {
            code = otpCode.code
            userId = otpCode.userId.value
            expiryTime = otpCode.expiryTime.toJavaLocalDateTime()
            used = otpCode.used
        }
    }

    suspend fun findAll(): Collection<OtpEntity> = dbQuery {
        transaction { OtpEntity.all().toList() }
    }

    suspend fun findAllByUserId(userId: String): Collection<OtpEntity> = dbQuery {
        transaction { OtpEntity.find { OtpTable.userId eq userId }.toList() }
    }

    suspend fun findByCode(code: String): OtpEntity? = dbQuery {
        OtpEntity.find {
            OtpTable.code eq code
        }
            .firstOrNull()
    }

    suspend fun findLatestByUserId(userId: String): OtpEntity? = dbQuery {
        OtpEntity.find { OtpTable.userId eq userId }
            .orderBy(OtpTable.id to SortOrder.DESC)
            .limit(1)
            .firstOrNull()
    }

    suspend fun update(otpEntity: OtpEntity) = dbQuery {
        OtpTable.update({ OtpTable.code eq otpEntity.code }) {
            it[used] = otpEntity.used
            it[userId] = otpEntity.userId
            it[expiryTime] = otpEntity.expiryTime
        }
    }

    /**
     * Marks the user's unused code as used, in one conditional UPDATE so concurrent verifications cannot both succeed.
     * Only the user's latest code qualifies, so a code superseded by a newer one after it was read cannot be used.
     * @return the number of rows updated
     */
    suspend fun markAsUsed(code: String, userId: String): Int = dbQuery {
        val latestId = OtpTable.slice(OtpTable.id.max()).select { OtpTable.userId eq userId }
        OtpTable.update({
            (OtpTable.code eq code) and (OtpTable.userId eq userId) and (OtpTable.used eq false) and
                (OtpTable.id eqSubQuery latestId)
        }) {
            it[used] = true
        }
    }
}
