package com.example.data.repository

import android.content.Context
import androidx.room.withTransaction
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.security.PasswordHasher
import com.example.data.security.QrTokenManager
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

sealed class CheckInValidationResult {
    data class ReadyToConfirm(
        val participant: ParticipantEntity,
        val isTokenCryptographicallyValid: Boolean,
        val paymentWarning: String? = null
    ) : CheckInValidationResult()

    data class AlreadyCheckedIn(
        val participant: ParticipantEntity,
        val previousRecord: AttendanceEntity
    ) : CheckInValidationResult()

    data class Invalid(val reason: String) : CheckInValidationResult()
}

class ReunionRepository(
    context: Context
) {
    private val db = ReunionDatabase.getInstance(context)
    val qrTokenManager = QrTokenManager(context)

    private val userDao = db.userDao()
    private val participantDao = db.participantDao()
    private val eventDao = db.eventDao()
    private val attendanceDao = db.attendanceDao()
    private val paymentDao = db.paymentDao()
    private val notificationDao = db.notificationDao()
    private val categoryDao = db.categoryDao()
    private val activityLogDao = db.activityLogDao()
    private val scheduleDao = db.scheduleDao()
    private val settingsDao = db.appSettingsDao()

    suspend fun initializeDatabase() {
        SeedDataManager.ensureSeeded(db, qrTokenManager)
    }

    fun observeSettings(): Flow<AppSettingsEntity?> = settingsDao.observeSettings()
    fun observeEvents(): Flow<List<EventEntity>> = eventDao.observeAll()
    fun observeUsers(): Flow<List<UserEntity>> = userDao.observeAll()
    fun observeNotifications(): Flow<List<NotificationEntity>> = notificationDao.observeAll()
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>> = activityLogDao.observeRecent()

    fun observeParticipants(eventId: String): Flow<List<ParticipantEntity>> =
        participantDao.observeByEvent(eventId)

    fun observeAttendance(eventId: String): Flow<List<AttendanceEntity>> =
        attendanceDao.observeByEvent(eventId)

    fun observePayments(eventId: String): Flow<List<PaymentEntity>> =
        paymentDao.observeByEvent(eventId)

    fun observeCategories(eventId: String): Flow<List<CategoryEntity>> =
        categoryDao.observeByEvent(eventId)

    fun observeSchedules(eventId: String): Flow<List<EventScheduleEntity>> =
        scheduleDao.observeByEvent(eventId)

    suspend fun authenticate(email: String, password: String): Result<UserEntity> {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Email dan kata sandi wajib diisi."))
        }
        val user = userDao.findByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Akun tidak ditemukan."))
        if (!user.isActive) {
            return Result.failure(IllegalStateException("Akun dinonaktifkan. Hubungi Super Admin."))
        }
        if (!PasswordHasher.verifyPassword(password, user.passwordHash)) {
            return Result.failure(IllegalArgumentException("Kata sandi tidak sesuai."))
        }
        logActivity(user, "LOGIN", "User", "Login berhasil sebagai ${user.role}")
        return Result.success(user)
    }

    suspend fun findUserById(userId: String): UserEntity? = userDao.findById(userId)

    suspend fun findParticipantById(participantId: String): ParticipantEntity? =
        participantDao.findById(participantId)

    suspend fun registerParticipantOnline(
        eventId: String,
        fullName: String,
        batch: String,
        graduationYear: String,
        classOrMajor: String,
        whatsappNumber: String,
        email: String,
        address: String,
        organizationOrJob: String,
        category: CategoryEntity,
        isConfirmedAttending: Boolean,
        photoUri: String?,
        actorUser: UserEntity? = null,
        customPassword: String? = null
    ): Result<ParticipantEntity> {
        val cleanName = fullName.trim()
        val cleanEmail = email.trim()
        val cleanWa = whatsappNumber.trim().replace("+", "").replace(" ", "").replace("-", "")
        if (cleanName.isBlank() || batch.isBlank() || cleanWa.isBlank() || cleanEmail.isBlank()) {
            return Result.failure(IllegalArgumentException("Nama lengkap, angkatan, WhatsApp, dan email wajib diisi."))
        }

        val event = eventDao.findById(eventId)
            ?: return Result.failure(IllegalStateException("Acara tidak ditemukan."))
        val existingParticipants = participantDao.getAll().filter { it.eventId == eventId }
        if (existingParticipants.size >= event.maxQuota) {
            return Result.failure(IllegalStateException("Kuota peserta untuk acara ini sudah penuh (${event.maxQuota})."))
        }

        val duplicate = participantDao.findDuplicate(eventId, cleanEmail, cleanWa)
        if (duplicate != null) {
            return Result.failure(
                IllegalStateException(
                    "Pendaftaran ganda terdeteksi! Email atau nomor WhatsApp sudah terdaftar atas nama ${duplicate.fullName} (${duplicate.registrationNumber})."
                )
            )
        }

        val settings = settingsDao.getSettings()
        val nextQueue = participantDao.getMaxQueueNumber(eventId) + 1
        val participantId = "p-${UUID.randomUUID().toString().take(8)}"
        val yearSuffix = event.dateText.takeLast(4).ifBlank { "2026" }
        val regNo = "REU-$yearSuffix-${nextQueue.toString().padStart(4, '0')}"
        val qrToken = qrTokenManager.generateParticipantToken(
            prefix = settings?.qrPrefix ?: "REU1",
            eventId = eventId,
            participantId = participantId
        )
        val initialPaymentStatus = if (category.feeAmount <= 0L) {
            PaymentStatus.LUNAS.name
        } else {
            PaymentStatus.BELUM_BAYAR.name
        }

        val participant = ParticipantEntity(
            id = participantId,
            eventId = eventId,
            registrationNumber = regNo,
            fullName = cleanName,
            alumniIdNumber = "NIA-$batch-${nextQueue.toString().padStart(4, '0')}",
            batch = batch.trim(),
            graduationYear = graduationYear.trim().ifBlank { ((batch.toIntOrNull() ?: 2010) + 3).toString() },
            classOrMajor = classOrMajor.trim(),
            whatsappNumber = cleanWa,
            email = cleanEmail,
            address = address.trim(),
            organizationOrJob = organizationOrJob.trim(),
            photoUri = photoUri,
            categoryId = category.id,
            categoryName = category.name,
            paymentStatus = initialPaymentStatus,
            attendanceStatus = AttendanceStatus.BELUM_HADIR.name,
            qrToken = qrToken,
            queueNumber = nextQueue,
            isConfirmedAttending = isConfirmedAttending,
            syncStatus = if (settings?.offlineModeEnabled == true) SyncStatus.PENDING_SYNC.name else SyncStatus.SYNCED.name
        )

        db.withTransaction {
            participantDao.upsert(participant)
            if (userDao.findByEmail(cleanEmail) == null) {
                val chosenPwd = customPassword?.takeIf { it.isNotBlank() } ?: "reuni2026"
                userDao.upsert(
                    UserEntity(
                        id = "usr-${UUID.randomUUID().toString().take(8)}",
                        fullName = cleanName,
                        email = cleanEmail,
                        passwordHash = PasswordHasher.hashPassword(chosenPwd),
                        role = UserRole.PESERTA.name,
                        linkedParticipantId = participant.id,
                        isActive = true
                    )
                )
            }
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = eventId,
                    title = "Pendaftaran Baru: $cleanName",
                    message = "$cleanName (Angkatan $batch - ${category.name}) terdaftar dengan nomor $regNo (Antrean #$nextQueue).",
                    type = NotificationType.PENDAFTARAN.name,
                    targetRole = "ADMIN"
                )
            )
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = eventId,
                    title = "Pendaftaran Berhasil",
                    message = "Selamat $cleanName! Nomor registrasi Anda $regNo. Kartu Peserta Digital sudah siap diunduh.",
                    type = NotificationType.PENDAFTARAN.name,
                    targetRole = "PESERTA"
                )
            )
            if (actorUser != null) {
                logActivity(actorUser, "TAMBAH_PESERTA", "Participant", "Mendaftarkan $cleanName ($regNo)")
            }
        }
        return Result.success(participant)
    }

    suspend fun upsertParticipant(
        participant: ParticipantEntity,
        actorUser: UserEntity
    ): Result<Unit> {
        return runCatching {
            val updated = participant.copy(updatedAt = System.currentTimeMillis())
            participantDao.upsert(updated)
            logActivity(actorUser, "UBAH_PESERTA", "Participant", "Memperbarui data ${updated.fullName} (${updated.registrationNumber})")
        }
    }

    suspend fun deleteParticipant(participant: ParticipantEntity, actorUser: UserEntity): Result<Unit> {
        return runCatching {
            participantDao.deleteById(participant.id)
            logActivity(actorUser, "HAPUS_PESERTA", "Participant", "Menghapus peserta ${participant.fullName} (${participant.registrationNumber})")
        }
    }

    suspend fun validateQrForCheckIn(
        rawQrContent: String,
        activeEventId: String
    ): CheckInValidationResult {
        val token = rawQrContent.trim()
        if (token.isBlank()) {
            return CheckInValidationResult.Invalid("Kode QR kosong atau tidak terbaca.")
        }
        val participant = participantDao.findByQrToken(token)
            ?: return CheckInValidationResult.Invalid("QR Code tidak terdaftar dalam sistem atau token tidak valid.")

        if (participant.eventId != activeEventId) {
            return CheckInValidationResult.Invalid("QR Code milik acara lain, bukan untuk acara yang sedang aktif.")
        }

        val signatureValid = qrTokenManager.verifyParticipantToken(
            token = token,
            expectedEventId = activeEventId,
            participantId = participant.id
        )
        if (!signatureValid) {
            return CheckInValidationResult.Invalid("Verifikasi keamanan token QR gagal (tanda tangan kriptografi tidak cocok).")
        }

        val previous = attendanceDao.findActiveAttendance(activeEventId, participant.id)
        if (previous != null || participant.attendanceStatus == AttendanceStatus.HADIR.name) {
            val record = previous ?: AttendanceEntity(
                id = "att-prev",
                eventId = activeEventId,
                participantId = participant.id,
                participantName = participant.fullName,
                registrationNumber = participant.registrationNumber,
                batch = participant.batch,
                categoryName = participant.categoryName,
                checkedInAt = participant.updatedAt,
                checkedInByUserId = "",
                checkedInByName = "Panitia",
                method = AttendanceMethod.QR_SCAN.name,
                status = AttendanceRecordStatus.HADIR.name
            )
            return CheckInValidationResult.AlreadyCheckedIn(participant, record)
        }

        val settings = settingsDao.getSettings()
        val paymentWarning = if (participant.paymentStatus != PaymentStatus.LUNAS.name) {
            if (settings?.requirePaymentBeforeCheckIn == true) {
                return CheckInValidationResult.Invalid("Status pembayaran ${participant.fullName} belum Lunas (${PaymentStatus.valueOf(participant.paymentStatus).label}).")
            }
            "Catatan: Status pembayaran masih ${PaymentStatus.valueOf(participant.paymentStatus).label}."
        } else null

        return CheckInValidationResult.ReadyToConfirm(
            participant = participant,
            isTokenCryptographicallyValid = true,
            paymentWarning = paymentWarning
        )
    }

    suspend fun confirmCheckIn(
        participant: ParticipantEntity,
        staffUser: UserEntity,
        method: AttendanceMethod,
        isOfflineMode: Boolean
    ): Result<AttendanceEntity> {
        val existing = attendanceDao.findActiveAttendance(participant.eventId, participant.id)
        if (existing != null) {
            return Result.failure(IllegalStateException("${participant.fullName} sudah tercatat hadir sebelumnya."))
        }
        val now = System.currentTimeMillis()
        val effectiveMethod = if (isOfflineMode) AttendanceMethod.OFFLINE_SCAN else method
        val syncState = if (isOfflineMode) SyncStatus.PENDING_SYNC.name else SyncStatus.SYNCED.name

        val record = AttendanceEntity(
            id = "att-${UUID.randomUUID().toString().take(8)}",
            eventId = participant.eventId,
            participantId = participant.id,
            participantName = participant.fullName,
            registrationNumber = participant.registrationNumber,
            batch = participant.batch,
            categoryName = participant.categoryName,
            checkedInAt = now,
            checkedInByUserId = staffUser.id,
            checkedInByName = staffUser.fullName,
            method = effectiveMethod.name,
            status = AttendanceRecordStatus.HADIR.name,
            syncStatus = syncState
        )

        db.withTransaction {
            attendanceDao.upsert(record)
            participantDao.update(
                participant.copy(
                    attendanceStatus = AttendanceStatus.HADIR.name,
                    updatedAt = now,
                    syncStatus = syncState
                )
            )
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = participant.eventId,
                    title = "Konfirmasi Kehadiran",
                    message = "${participant.fullName} (Angkatan ${participant.batch}) berhasil check-in via ${effectiveMethod.label}.",
                    type = NotificationType.ABSENSI.name,
                    targetRole = "ALL"
                )
            )
            logActivity(
                staffUser,
                "ABSENSI_HADIR",
                "Attendance",
                "Konfirmasi hadir ${participant.fullName} (${participant.registrationNumber}) via ${effectiveMethod.label}"
            )
        }
        return Result.success(record)
    }

    suspend fun cancelOrCorrectAttendance(
        record: AttendanceEntity,
        reason: String,
        adminUser: UserEntity
    ): Result<Unit> {
        if (reason.isBlank()) {
            return Result.failure(IllegalArgumentException("Alasan pembatalan/koreksi wajib diisi."))
        }
        db.withTransaction {
            attendanceDao.upsert(
                record.copy(
                    status = AttendanceRecordStatus.DIBATALKAN.name,
                    correctionNote = reason.trim()
                )
            )
            val participant = participantDao.findById(record.participantId)
            if (participant != null) {
                participantDao.update(
                    participant.copy(
                        attendanceStatus = AttendanceStatus.BELUM_HADIR.name,
                        updatedAt = System.currentTimeMillis()
                    )
                )
            }
            logActivity(
                adminUser,
                "KOREKSI_ABSENSI",
                "Attendance",
                "Membatalkan absensi ${record.participantName} (${record.registrationNumber}). Alasan: $reason"
            )
        }
        return Result.success(Unit)
    }

    suspend fun syncOfflineRecords(actorUser: UserEntity): Int {
        val pendingParticipants = participantDao.getAll().count { it.syncStatus == SyncStatus.PENDING_SYNC.name }
        val pendingAttendance = attendanceDao.getAll().count { it.syncStatus == SyncStatus.PENDING_SYNC.name }
        val total = pendingParticipants + pendingAttendance
        db.withTransaction {
            participantDao.markAllSynced()
            attendanceDao.markAllSynced()
            settingsDao.getSettings()?.let {
                settingsDao.upsert(it.copy(lastSyncAt = System.currentTimeMillis(), offlineModeEnabled = false))
            }
            if (total > 0) {
                logActivity(actorUser, "SINKRONISASI_OFFLINE", "Sync", "Menyinkronkan $total data offline ke penyimpanan utama.")
            }
        }
        return total
    }

    suspend fun recordPayment(
        participant: ParticipantEntity,
        amount: Long,
        method: PaymentMethod,
        proofUri: String?,
        notes: String,
        autoApprove: Boolean,
        actorUser: UserEntity
    ): Result<PaymentEntity> {
        if (amount < 0L) {
            return Result.failure(IllegalArgumentException("Nominal pembayaran tidak valid."))
        }
        val now = System.currentTimeMillis()
        val status = when {
            autoApprove && actorUser.role != UserRole.PESERTA.name -> PaymentStatus.LUNAS
            method == PaymentMethod.TUNAI && actorUser.role != UserRole.PESERTA.name -> PaymentStatus.LUNAS
            else -> PaymentStatus.MENUNGGU_VERIFIKASI
        }

        val payment = PaymentEntity(
            id = "pay-${UUID.randomUUID().toString().take(8)}",
            eventId = participant.eventId,
            participantId = participant.id,
            participantName = participant.fullName,
            registrationNumber = participant.registrationNumber,
            categoryName = participant.categoryName,
            amount = amount,
            method = method.name,
            proofUri = proofUri,
            status = status.name,
            verifiedByUserId = if (status == PaymentStatus.LUNAS) actorUser.id else null,
            verifiedByName = if (status == PaymentStatus.LUNAS) actorUser.fullName else null,
            notes = notes.trim(),
            createdAt = now,
            verifiedAt = if (status == PaymentStatus.LUNAS) now else null
        )

        db.withTransaction {
            paymentDao.upsert(payment)
            participantDao.update(
                participant.copy(
                    paymentStatus = status.name,
                    updatedAt = now
                )
            )
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = participant.eventId,
                    title = if (status == PaymentStatus.LUNAS) "Pembayaran Lunas" else "Pembayaran Menunggu Verifikasi",
                    message = "${participant.fullName} (${participant.registrationNumber}) - Rp $amount via ${method.label}.",
                    type = NotificationType.PEMBAYARAN.name,
                    targetRole = if (status == PaymentStatus.LUNAS) "PESERTA" else "ADMIN"
                )
            )
            logActivity(actorUser, "CATAT_PEMBAYARAN", "Payment", "Mencatat pembayaran ${participant.fullName} sebesar Rp $amount (${status.label})")
        }
        return Result.success(payment)
    }

    suspend fun verifyPayment(
        payment: PaymentEntity,
        approved: Boolean,
        notes: String,
        adminUser: UserEntity
    ): Result<Unit> {
        val now = System.currentTimeMillis()
        val newStatus = if (approved) PaymentStatus.LUNAS else PaymentStatus.DITOLAK
        db.withTransaction {
            paymentDao.upsert(
                payment.copy(
                    status = newStatus.name,
                    verifiedByUserId = adminUser.id,
                    verifiedByName = adminUser.fullName,
                    notes = notes.trim().ifBlank { if (approved) "Terverifikasi lunas" else "Ditolak oleh panitia" },
                    verifiedAt = now
                )
            )
            val participant = participantDao.findById(payment.participantId)
            if (participant != null) {
                participantDao.update(participant.copy(paymentStatus = newStatus.name, updatedAt = now))
            }
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = payment.eventId,
                    title = if (approved) "Pembayaran Terverifikasi Lunas" else "Pembayaran Ditolak",
                    message = "Pembayaran atas nama ${payment.participantName} (${payment.registrationNumber}) berstatus ${newStatus.label}.",
                    type = NotificationType.PEMBAYARAN.name,
                    targetRole = "PESERTA"
                )
            )
            logActivity(adminUser, "VERIFIKASI_PEMBAYARAN", "Payment", "Status pembayaran ${payment.participantName} diubah menjadi ${newStatus.label}")
        }
        return Result.success(Unit)
    }

    suspend fun upsertEvent(
        event: EventEntity,
        setActive: Boolean,
        actorUser: UserEntity,
        copyFromEventId: String? = null
    ): Result<Unit> {
        return runCatching {
            val finalEvent = if (event.eventQrToken.isBlank()) {
                event.copy(eventQrToken = qrTokenManager.generateEventToken(event.id))
            } else event
            db.withTransaction {
                eventDao.upsert(finalEvent)
                val hasCategories = categoryDao.getAll().any { it.eventId == finalEvent.id }
                if (!hasCategories) {
                    val sourceCategories = copyFromEventId?.let { srcId ->
                        categoryDao.getAll().filter { it.eventId == srcId }
                    }.orEmpty()
                    if (sourceCategories.isNotEmpty()) {
                        categoryDao.insertAll(
                            sourceCategories.map { src ->
                                src.copy(
                                    id = "cat-${UUID.randomUUID().toString().take(8)}",
                                    eventId = finalEvent.id
                                )
                            }
                        )
                    } else {
                        categoryDao.insertAll(
                            listOf(
                                CategoryEntity("cat-reg-${finalEvent.id.take(6)}", finalEvent.id, "Reguler", 200_000L, "Peserta umum alumni"),
                                CategoryEntity("cat-vip-${finalEvent.id.take(6)}", finalEvent.id, "VIP", 450_000L, "Peserta VIP", isVip = true),
                                CategoryEntity("cat-tamu-${finalEvent.id.take(6)}", finalEvent.id, "Tamu Undangan", 0L, "Tamu kehormatan", isInvitedGuest = true)
                            )
                        )
                    }
                }
                if (copyFromEventId != null && scheduleDao.getAll().none { it.eventId == finalEvent.id }) {
                    val sourceSchedules = scheduleDao.getAll().filter { it.eventId == copyFromEventId }
                    if (sourceSchedules.isNotEmpty()) {
                        scheduleDao.insertAll(
                            sourceSchedules.map { src ->
                                src.copy(
                                    id = "sch-${UUID.randomUUID().toString().take(8)}",
                                    eventId = finalEvent.id
                                )
                            }
                        )
                    }
                }
                if (setActive) {
                    settingsDao.getSettings()?.let {
                        settingsDao.upsert(it.copy(activeEventId = finalEvent.id))
                    }
                }
                val actionDetail = if (setActive) {
                    "Menyimpan dan mengaktifkan acara ${finalEvent.name}"
                } else {
                    "Menyimpan acara ${finalEvent.name} untuk waktu berikutnya"
                }
                logActivity(actorUser, "SIMPAN_ACARA", "Event", actionDetail)
            }
        }
    }

    suspend fun deleteEvent(eventId: String, actorUser: UserEntity): Result<Unit> {
        val currentSettings = settingsDao.getSettings()
        if (currentSettings?.activeEventId == eventId) {
            return Result.failure(IllegalStateException("Acara yang sedang aktif tidak dapat dihapus. Aktifkan acara lain terlebih dahulu."))
        }
        val target = eventDao.findById(eventId)
            ?: return Result.failure(IllegalArgumentException("Acara tidak ditemukan."))
        db.withTransaction {
            paymentDao.deleteByEventId(eventId)
            attendanceDao.deleteByEventId(eventId)
            participantDao.deleteByEventId(eventId)
            scheduleDao.deleteByEventId(eventId)
            categoryDao.deleteByEventId(eventId)
            eventDao.deleteById(eventId)
            logActivity(actorUser, "HAPUS_ACARA", "Event", "Menghapus acara tersimpan ${target.name}")
        }
        return Result.success(Unit)
    }

    suspend fun setActiveEvent(eventId: String, actorUser: UserEntity) {
        settingsDao.getSettings()?.let {
            settingsDao.upsert(it.copy(activeEventId = eventId))
            logActivity(actorUser, "PILIH_ACARA", "Settings", "Mengaktifkan acara ID $eventId")
        }
    }

    suspend fun upsertSchedule(schedule: EventScheduleEntity, actorUser: UserEntity) {
        db.withTransaction {
            scheduleDao.upsert(schedule)
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = schedule.eventId,
                    title = "Pembaruan Jadwal Acara",
                    message = "Agenda '${schedule.title}' (${schedule.timeSlot}) di ${schedule.locationDetail} telah diperbarui.",
                    type = NotificationType.JADWAL.name,
                    targetRole = "ALL"
                )
            )
            logActivity(actorUser, "UBAH_JADWAL", "Schedule", "Memperbarui jadwal ${schedule.title}")
        }
    }

    suspend fun deleteSchedule(id: String, actorUser: UserEntity) {
        scheduleDao.deleteById(id)
        logActivity(actorUser, "HAPUS_JADWAL", "Schedule", "Menghapus item rundown $id")
    }

    suspend fun broadcastAnnouncement(eventId: String, title: String, message: String, actorUser: UserEntity) {
        db.withTransaction {
            notificationDao.upsert(
                NotificationEntity(
                    id = "notif-${UUID.randomUUID().toString().take(8)}",
                    eventId = eventId,
                    title = title.trim(),
                    message = message.trim(),
                    type = NotificationType.PENGUMUMAN.name,
                    targetRole = "ALL"
                )
            )
            logActivity(actorUser, "PENGUMUMAN", "Notification", "Mengirim pengumuman: $title")
        }
    }

    suspend fun markNotificationRead(id: String) = notificationDao.markRead(id)
    suspend fun markAllNotificationsRead() = notificationDao.markAllRead()

    suspend fun upsertCategory(category: CategoryEntity, actorUser: UserEntity) {
        categoryDao.upsert(category)
        logActivity(actorUser, "SIMPAN_KATEGORI", "Category", "Mengatur kategori ${category.name} (Rp ${category.feeAmount})")
    }

    suspend fun deleteCategory(id: String, actorUser: UserEntity) {
        categoryDao.deleteById(id)
        logActivity(actorUser, "HAPUS_KATEGORI", "Category", "Menghapus kategori $id")
    }

    suspend fun upsertUser(
        existingId: String?,
        fullName: String,
        email: String,
        rawPassword: String?,
        role: UserRole,
        isActive: Boolean,
        actorUser: UserEntity
    ): Result<Unit> {
        return runCatching {
            val cleanEmail = email.trim()
            require(fullName.isNotBlank() && cleanEmail.isNotBlank()) { "Nama dan email wajib diisi." }
            val existing = existingId?.let { userDao.findById(it) }
            val pwdHash = when {
                !rawPassword.isNullOrBlank() -> PasswordHasher.hashPassword(rawPassword)
                existing != null -> existing.passwordHash
                else -> PasswordHasher.hashPassword("reuni2026")
            }
            val user = UserEntity(
                id = existing?.id ?: "usr-${UUID.randomUUID().toString().take(8)}",
                fullName = fullName.trim(),
                email = cleanEmail,
                passwordHash = pwdHash,
                role = role.name,
                linkedParticipantId = existing?.linkedParticipantId,
                isActive = isActive,
                createdAt = existing?.createdAt ?: System.currentTimeMillis()
            )
            userDao.upsert(user)
            logActivity(actorUser, "KELOLA_PENGGUNA", "User", "Menyimpan pengguna ${user.fullName} (${role.label})")
        }
    }

    suspend fun deleteUser(id: String, actorUser: UserEntity): Result<Unit> {
        if (id == actorUser.id) {
            return Result.failure(IllegalArgumentException("Tidak dapat menghapus akun yang sedang digunakan."))
        }
        userDao.deleteById(id)
        logActivity(actorUser, "HAPUS_PENGGUNA", "User", "Menghapus akun pengguna $id")
        return Result.success(Unit)
    }

    suspend fun changePassword(
        userId: String,
        newPassword: String,
        oldPassword: String? = null
    ): Result<UserEntity> {
        if (newPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Kata sandi baru tidak boleh kosong."))
        }
        val user = userDao.findById(userId)
            ?: return Result.failure(IllegalStateException("Pengguna tidak ditemukan."))
        if (oldPassword != null && !PasswordHasher.verifyPassword(oldPassword, user.passwordHash)) {
            return Result.failure(IllegalArgumentException("Kata sandi lama tidak sesuai."))
        }
        val updatedUser = user.copy(passwordHash = PasswordHasher.hashPassword(newPassword))
        userDao.upsert(updatedUser)
        logActivity(updatedUser, "UBAH_PASSWORD", "User", "Mengubah kata sandi akun")
        return Result.success(updatedUser)
    }

    suspend fun changePasswordByEmail(
        email: String,
        oldPassword: String,
        newPassword: String
    ): Result<UserEntity> {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || oldPassword.isBlank() || newPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Email, sandi lama, dan sandi baru wajib diisi."))
        }
        val user = userDao.findByEmail(cleanEmail)
            ?: return Result.failure(IllegalArgumentException("Akun dengan email tersebut tidak ditemukan."))
        return changePassword(user.id, newPassword, oldPassword)
    }

    suspend fun updateSettings(settings: AppSettingsEntity, actorUser: UserEntity?) {
        settingsDao.upsert(settings)
        if (actorUser != null) {
            logActivity(actorUser, "UBAH_PENGATURAN", "Settings", "Memperbarui konfigurasi aplikasi")
        }
    }

    suspend fun toggleDarkMode(enabled: Boolean) {
        setThemeMode(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        settingsDao.getSettings()?.let {
            settingsDao.upsert(
                it.copy(
                    themeMode = mode.name,
                    darkModeEnabled = (mode == ThemeMode.DARK)
                )
            )
        }
    }

    suspend fun toggleDynamicColor(enabled: Boolean) {
        settingsDao.getSettings()?.let {
            settingsDao.upsert(it.copy(dynamicColorEnabled = enabled))
        }
    }

    suspend fun importParticipantsCsv(
        eventId: String,
        csvLines: List<String>,
        categories: List<CategoryEntity>,
        actorUser: UserEntity
    ): Int {
        var importedCount = 0
        val defaultCat = categories.firstOrNull() ?: return 0
        csvLines.drop(1).forEach { line ->
            val cols = line.split(",", ";").map { it.trim().removeSurrounding("\"") }
            if (cols.size >= 4 && cols[0].isNotBlank()) {
                val name = cols[0]
                val batch = cols.getOrElse(1) { "2015" }.ifBlank { "2015" }
                val wa = cols.getOrElse(2) { "" }
                val email = cols.getOrElse(3) { "${name.lowercase().replace(" ", ".")}@alumni.id" }
                val catName = cols.getOrElse(4) { defaultCat.name }
                val cat = categories.firstOrNull { it.name.equals(catName, ignoreCase = true) } ?: defaultCat
                val job = cols.getOrElse(5) { "" }
                val res = registerParticipantOnline(
                    eventId = eventId,
                    fullName = name,
                    batch = batch,
                    graduationYear = ((batch.toIntOrNull() ?: 2015) + 3).toString(),
                    classOrMajor = cols.getOrElse(6) { "" },
                    whatsappNumber = wa.ifBlank { "62812${(1000000..9999999).random()}" },
                    email = email,
                    address = cols.getOrElse(7) { "" },
                    organizationOrJob = job,
                    category = cat,
                    isConfirmedAttending = true,
                    photoUri = null,
                    actorUser = actorUser
                )
                if (res.isSuccess) importedCount++
            }
        }
        return importedCount
    }

    suspend fun exportBackupJson(actorUser: UserEntity): String {
        val root = JSONObject()
        root.put("exportedAt", System.currentTimeMillis())
        root.put("events", JSONArray().apply {
            eventDao.getAll().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id); put("name", e.name); put("theme", e.theme)
                    put("dateText", e.dateText); put("timeText", e.timeText)
                    put("location", e.location); put("description", e.description)
                    put("registrationDeadline", e.registrationDeadline)
                    put("maxQuota", e.maxQuota); put("eventQrToken", e.eventQrToken)
                    put("isActive", e.isActive); put("createdAt", e.createdAt)
                })
            }
        })
        root.put("categories", JSONArray().apply {
            categoryDao.getAll().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id); put("eventId", c.eventId); put("name", c.name)
                    put("feeAmount", c.feeAmount); put("description", c.description)
                    put("isVip", c.isVip); put("isInvitedGuest", c.isInvitedGuest)
                })
            }
        })
        root.put("participants", JSONArray().apply {
            participantDao.getAll().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("eventId", p.eventId)
                    put("registrationNumber", p.registrationNumber)
                    put("fullName", p.fullName); put("alumniIdNumber", p.alumniIdNumber)
                    put("batch", p.batch); put("graduationYear", p.graduationYear)
                    put("classOrMajor", p.classOrMajor); put("gender", p.gender)
                    put("birthPlaceDate", p.birthPlaceDate)
                    put("whatsappNumber", p.whatsappNumber); put("email", p.email)
                    put("address", p.address); put("organizationOrJob", p.organizationOrJob)
                    put("categoryId", p.categoryId); put("categoryName", p.categoryName)
                    put("paymentStatus", p.paymentStatus); put("attendanceStatus", p.attendanceStatus)
                    put("qrToken", p.qrToken); put("queueNumber", p.queueNumber)
                    put("isConfirmedAttending", p.isConfirmedAttending)
                    put("registeredAt", p.registeredAt); put("updatedAt", p.updatedAt)
                })
            }
        })
        root.put("attendance", JSONArray().apply {
            attendanceDao.getAll().forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id); put("eventId", a.eventId); put("participantId", a.participantId)
                    put("participantName", a.participantName); put("registrationNumber", a.registrationNumber)
                    put("batch", a.batch); put("categoryName", a.categoryName)
                    put("checkedInAt", a.checkedInAt); put("checkedInByUserId", a.checkedInByUserId)
                    put("checkedInByName", a.checkedInByName); put("method", a.method)
                    put("status", a.status); put("correctionNote", a.correctionNote)
                })
            }
        })
        root.put("payments", JSONArray().apply {
            paymentDao.getAll().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id); put("eventId", p.eventId); put("participantId", p.participantId)
                    put("participantName", p.participantName); put("registrationNumber", p.registrationNumber)
                    put("categoryName", p.categoryName); put("amount", p.amount)
                    put("method", p.method); put("status", p.status); put("notes", p.notes)
                    put("createdAt", p.createdAt)
                })
            }
        })
        settingsDao.getSettings()?.let {
            settingsDao.upsert(it.copy(lastBackupAt = System.currentTimeMillis()))
        }
        logActivity(actorUser, "BACKUP_DATABASE", "Backup", "Mengekspor cadangan penuh database JSON")
        return root.toString(2)
    }

    suspend fun restoreBackupJson(jsonText: String, actorUser: UserEntity): Result<Int> {
        return runCatching {
            val root = JSONObject(jsonText)
            var count = 0
            val eventsArr = root.optJSONArray("events")
            val restoredEvents = mutableListOf<EventEntity>()
            if (eventsArr != null) {
                for (i in 0 until eventsArr.length()) {
                    val o = eventsArr.getJSONObject(i)
                    restoredEvents.add(
                        EventEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            theme = o.optString("theme"),
                            dateText = o.optString("dateText"),
                            timeText = o.optString("timeText"),
                            location = o.optString("location"),
                            description = o.optString("description"),
                            registrationDeadline = o.optString("registrationDeadline"),
                            maxQuota = o.optInt("maxQuota", 300),
                            eventQrToken = o.optString("eventQrToken"),
                            isActive = o.optBoolean("isActive", true),
                            createdAt = o.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                    count++
                }
            }
            val participantsArr = root.optJSONArray("participants")
            val restoredParticipants = mutableListOf<ParticipantEntity>()
            if (participantsArr != null) {
                for (i in 0 until participantsArr.length()) {
                    val o = participantsArr.getJSONObject(i)
                    restoredParticipants.add(
                        ParticipantEntity(
                            id = o.getString("id"),
                            eventId = o.getString("eventId"),
                            registrationNumber = o.getString("registrationNumber"),
                            fullName = o.getString("fullName"),
                            alumniIdNumber = o.optString("alumniIdNumber"),
                            batch = o.optString("batch"),
                            graduationYear = o.optString("graduationYear"),
                            classOrMajor = o.optString("classOrMajor"),
                            gender = o.optString("gender", "Laki-laki"),
                            birthPlaceDate = o.optString("birthPlaceDate"),
                            whatsappNumber = o.optString("whatsappNumber"),
                            email = o.optString("email"),
                            address = o.optString("address"),
                            organizationOrJob = o.optString("organizationOrJob"),
                            categoryId = o.getString("categoryId"),
                            categoryName = o.getString("categoryName"),
                            paymentStatus = o.optString("paymentStatus", PaymentStatus.BELUM_BAYAR.name),
                            attendanceStatus = o.optString("attendanceStatus", AttendanceStatus.BELUM_HADIR.name),
                            qrToken = o.getString("qrToken"),
                            queueNumber = o.optInt("queueNumber", 0),
                            isConfirmedAttending = o.optBoolean("isConfirmedAttending", true),
                            registeredAt = o.optLong("registeredAt", System.currentTimeMillis()),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    count++
                }
            }
            db.withTransaction {
                if (restoredEvents.isNotEmpty()) eventDao.insertAll(restoredEvents)
                if (restoredParticipants.isNotEmpty()) participantDao.insertAll(restoredParticipants)
                logActivity(actorUser, "RESTORE_DATABASE", "Backup", "Memulihkan $count entri dari cadangan JSON")
            }
            count
        }
    }

    private suspend fun logActivity(
        user: UserEntity,
        action: String,
        targetEntity: String,
        details: String
    ) {
        val roleLabel = runCatching { UserRole.valueOf(user.role).label }.getOrDefault(user.role)
        activityLogDao.insert(
            ActivityLogEntity(
                id = "log-${UUID.randomUUID().toString().take(8)}",
                userId = user.id,
                userName = user.fullName,
                userRole = roleLabel,
                action = action,
                targetEntity = targetEntity,
                details = details
            )
        )
    }
}
