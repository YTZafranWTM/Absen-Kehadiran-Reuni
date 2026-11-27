package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// 1. users
@Entity(
    tableName = "users",
    indices = [Index(value = ["email"], unique = true)]
)
data class UserEntity(
    @PrimaryKey val id: String,
    val fullName: String,
    val email: String,
    val passwordHash: String,
    val role: String, // UserRole.name
    val linkedParticipantId: String? = null,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// 2. participants
@Entity(
    tableName = "participants",
    indices = [
        Index(value = ["eventId"]),
        Index(value = ["registrationNumber"], unique = true),
        Index(value = ["qrToken"], unique = true),
        Index(value = ["email"])
    ]
)
data class ParticipantEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val registrationNumber: String,
    val fullName: String,
    val alumniIdNumber: String = "",
    val batch: String, // Angkatan e.g. "2010"
    val graduationYear: String,
    val classOrMajor: String = "",
    val gender: String = "Laki-laki",
    val birthPlaceDate: String = "",
    val whatsappNumber: String,
    val email: String,
    val address: String = "",
    val organizationOrJob: String = "",
    val photoUri: String? = null,
    val categoryId: String,
    val categoryName: String,
    val paymentStatus: String, // PaymentStatus.name
    val attendanceStatus: String, // AttendanceStatus.name
    val qrToken: String,
    val queueNumber: Int = 0,
    val isConfirmedAttending: Boolean = true,
    val registeredAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncStatus: String = "SYNCED"
)

// 3. events
@Entity(tableName = "events")
data class EventEntity(
    @PrimaryKey val id: String,
    val name: String,
    val theme: String,
    val dateText: String,
    val timeText: String,
    val location: String,
    val description: String,
    val registrationDeadline: String,
    val maxQuota: Int,
    val eventQrToken: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

// 4. attendance
@Entity(
    tableName = "attendance",
    indices = [Index(value = ["eventId"]), Index(value = ["participantId"])]
)
data class AttendanceEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val participantId: String,
    val participantName: String,
    val registrationNumber: String,
    val batch: String,
    val categoryName: String,
    val checkedInAt: Long = System.currentTimeMillis(),
    val checkedInByUserId: String,
    val checkedInByName: String,
    val method: String, // AttendanceMethod.name
    val status: String, // AttendanceRecordStatus.name
    val correctionNote: String = "",
    val syncStatus: String = "SYNCED"
)

// 5. payments
@Entity(
    tableName = "payments",
    indices = [Index(value = ["eventId"]), Index(value = ["participantId"])]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val participantId: String,
    val participantName: String,
    val registrationNumber: String,
    val categoryName: String,
    val amount: Long,
    val method: String, // PaymentMethod.name
    val proofUri: String? = null,
    val status: String, // PaymentStatus.name
    val verifiedByUserId: String? = null,
    val verifiedByName: String? = null,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val verifiedAt: Long? = null
)

// 6. notifications
@Entity(
    tableName = "notifications",
    indices = [Index(value = ["eventId"])]
)
data class NotificationEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val title: String,
    val message: String,
    val type: String, // NotificationType.name
    val targetRole: String = "ALL", // ALL, ADMIN, PESERTA
    val isRead: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

// 7. categories
@Entity(
    tableName = "categories",
    indices = [Index(value = ["eventId"])]
)
data class CategoryEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val name: String,
    val feeAmount: Long,
    val description: String,
    val isVip: Boolean = false,
    val isInvitedGuest: Boolean = false
)

// 8. activity_logs
@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val userName: String,
    val userRole: String,
    val action: String,
    val targetEntity: String,
    val details: String,
    val createdAt: Long = System.currentTimeMillis()
)

// 9. event_schedules
@Entity(
    tableName = "event_schedules",
    indices = [Index(value = ["eventId"])]
)
data class EventScheduleEntity(
    @PrimaryKey val id: String,
    val eventId: String,
    val timeSlot: String,
    val title: String,
    val speakerOrPic: String,
    val locationDetail: String,
    val description: String,
    val orderIndex: Int = 0
)

// 10. app_settings
@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: String = "default",
    val appName: String = "Reunion Attend",
    val activeEventId: String,
    val qrPrefix: String = "REU1",
    val darkModeEnabled: Boolean = false,
    val themeMode: String = "SYSTEM",
    val dynamicColorEnabled: Boolean = false,
    val offlineModeEnabled: Boolean = false,
    val allowSelfRegistration: Boolean = true,
    val requirePaymentBeforeCheckIn: Boolean = false,
    val lastSyncAt: Long = System.currentTimeMillis(),
    val lastBackupAt: Long? = null
)
