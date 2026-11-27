package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users")
    suspend fun getAll(): List<UserEntity>

    @Query("SELECT * FROM users WHERE LOWER(email) = LOWER(:email) LIMIT 1")
    suspend fun findByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(users: List<UserEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(user: UserEntity)

    @Query("DELETE FROM users WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface ParticipantDao {
    @Query("SELECT * FROM participants WHERE eventId = :eventId ORDER BY queueNumber ASC, registeredAt DESC")
    fun observeByEvent(eventId: String): Flow<List<ParticipantEntity>>

    @Query("SELECT * FROM participants ORDER BY registeredAt DESC")
    suspend fun getAll(): List<ParticipantEntity>

    @Query("SELECT * FROM participants WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): ParticipantEntity?

    @Query("SELECT * FROM participants WHERE qrToken = :token LIMIT 1")
    suspend fun findByQrToken(token: String): ParticipantEntity?

    @Query("SELECT * FROM participants WHERE eventId = :eventId AND (LOWER(email) = LOWER(:email) OR whatsappNumber = :whatsapp) LIMIT 1")
    suspend fun findDuplicate(eventId: String, email: String, whatsapp: String): ParticipantEntity?

    @Query("SELECT COALESCE(MAX(queueNumber), 0) FROM participants WHERE eventId = :eventId")
    suspend fun getMaxQueueNumber(eventId: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(participants: List<ParticipantEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(participant: ParticipantEntity)

    @Update
    suspend fun update(participant: ParticipantEntity)

    @Query("DELETE FROM participants WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM participants WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)

    @Query("UPDATE participants SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING_SYNC'")
    suspend fun markAllSynced()
}

@Dao
interface EventDao {
    @Query("SELECT * FROM events ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<EventEntity>>

    @Query("SELECT * FROM events")
    suspend fun getAll(): List<EventEntity>

    @Query("SELECT * FROM events WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): EventEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<EventEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: EventEntity)

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface AttendanceDao {
    @Query("SELECT * FROM attendance WHERE eventId = :eventId ORDER BY checkedInAt DESC")
    fun observeByEvent(eventId: String): Flow<List<AttendanceEntity>>

    @Query("SELECT * FROM attendance")
    suspend fun getAll(): List<AttendanceEntity>

    @Query("SELECT * FROM attendance WHERE eventId = :eventId AND participantId = :participantId AND status = 'HADIR' LIMIT 1")
    suspend fun findActiveAttendance(eventId: String, participantId: String): AttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<AttendanceEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: AttendanceEntity)

    @Query("UPDATE attendance SET syncStatus = 'SYNCED' WHERE syncStatus = 'PENDING_SYNC'")
    suspend fun markAllSynced()

    @Query("DELETE FROM attendance WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)
}

@Dao
interface PaymentDao {
    @Query("SELECT * FROM payments WHERE eventId = :eventId ORDER BY createdAt DESC")
    fun observeByEvent(eventId: String): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments")
    suspend fun getAll(): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(payments: List<PaymentEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(payment: PaymentEntity)

    @Query("DELETE FROM payments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM payments WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications")
    suspend fun getAll(): List<NotificationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<NotificationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: NotificationEntity)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: String)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories WHERE eventId = :eventId ORDER BY feeAmount ASC")
    fun observeByEvent(eventId: String): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories")
    suspend fun getAll(): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(category: CategoryEntity)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM categories WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY createdAt DESC LIMIT 200")
    fun observeRecent(): Flow<List<ActivityLogEntity>>

    @Query("SELECT * FROM activity_logs")
    suspend fun getAll(): List<ActivityLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(logs: List<ActivityLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ActivityLogEntity)
}

@Dao
interface ScheduleDao {
    @Query("SELECT * FROM event_schedules WHERE eventId = :eventId ORDER BY orderIndex ASC, timeSlot ASC")
    fun observeByEvent(eventId: String): Flow<List<EventScheduleEntity>>

    @Query("SELECT * FROM event_schedules")
    suspend fun getAll(): List<EventScheduleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(schedules: List<EventScheduleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(schedule: EventScheduleEntity)

    @Query("DELETE FROM event_schedules WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM event_schedules WHERE eventId = :eventId")
    suspend fun deleteByEventId(eventId: String)
}

@Dao
interface AppSettingsDao {
    @Query("SELECT * FROM app_settings WHERE id = 'default' LIMIT 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 'default' LIMIT 1")
    suspend fun getSettings(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: AppSettingsEntity)
}
