package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.model.AttendanceMethod
import com.example.data.model.AttendanceRecordStatus
import com.example.data.model.AttendanceStatus
import com.example.data.model.NotificationType
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.SyncStatus
import com.example.data.model.ThemeMode
import com.example.data.model.UserRole
import com.example.data.security.PasswordHasher
import com.example.data.security.QrTokenManager

@Database(
    entities = [
        UserEntity::class,
        ParticipantEntity::class,
        EventEntity::class,
        AttendanceEntity::class,
        PaymentEntity::class,
        NotificationEntity::class,
        CategoryEntity::class,
        ActivityLogEntity::class,
        EventScheduleEntity::class,
        AppSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ReunionDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun participantDao(): ParticipantDao
    abstract fun eventDao(): EventDao
    abstract fun attendanceDao(): AttendanceDao
    abstract fun paymentDao(): PaymentDao
    abstract fun notificationDao(): NotificationDao
    abstract fun categoryDao(): CategoryDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun scheduleDao(): ScheduleDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: ReunionDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE app_settings ADD COLUMN themeMode TEXT NOT NULL DEFAULT 'SYSTEM'")
                db.execSQL("ALTER TABLE app_settings ADD COLUMN dynamicColorEnabled INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): ReunionDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ReunionDatabase::class.java,
                    "reunion_attendance_db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedDataManager {
    suspend fun ensureSeeded(db: ReunionDatabase, qrManager: QrTokenManager) {
        if (db.appSettingsDao().getSettings() != null && db.userDao().getAll().isNotEmpty()) {
            return
        }
        val now = System.currentTimeMillis()
        val event1Id = "evt-reuni-akbar-2026"
        val event2Id = "evt-temu-kangen-2027"

        val events = listOf(
            EventEntity(
                id = event1Id,
                name = "Reuni Akbar Lintas Angkatan 2026",
                theme = "Merajut Kenangan, Membangun Sinergi",
                dateText = "20 Desember 2026",
                timeText = "09:00 - 21:00 WIB",
                location = "Grand Ballroom Hotel Mulia, Jakarta",
                description = "Pertemuan akbar alumni lintas angkatan 2000–2022 dengan gala dinner, pameran karya alumni, dan penghargaan tokoh inspiratif.",
                registrationDeadline = "15 Desember 2026",
                maxQuota = 500,
                eventQrToken = qrManager.generateEventToken(event1Id),
                isActive = true,
                createdAt = now - 86400000L * 20
            ),
            EventEntity(
                id = event2Id,
                name = "Temu Kangen Angkatan 2010–2015",
                theme = "Satu Dekade Lebih Berkarya",
                dateText = "14 Februari 2027",
                timeText = "13:00 - 18:00 WIB",
                location = "Taman Budaya Sentul, Bogor",
                description = "Sesi ramah tamah santai, bincang karier, dan nostalgia khusus alumni angkatan 2010 hingga 2015.",
                registrationDeadline = "10 Februari 2027",
                maxQuota = 200,
                eventQrToken = qrManager.generateEventToken(event2Id),
                isActive = true,
                createdAt = now - 86400000L * 10
            )
        )
        db.eventDao().insertAll(events)

        val categories = listOf(
            CategoryEntity("cat-reg-1", event1Id, "Reguler", 250_000L, "Akses penuh acara utama, konsumsi & souvenir.", isVip = false, isInvitedGuest = false),
            CategoryEntity("cat-vip-1", event1Id, "VIP", 500_000L, "Kursi VIP depan panggung, gala lounge & merchandise eksklusif.", isVip = true, isInvitedGuest = false),
            CategoryEntity("cat-tamu-1", event1Id, "Tamu Undangan", 0L, "Guru purna tugas, kepala sekolah & mitra kehormatan.", isVip = false, isInvitedGuest = true),
            CategoryEntity("cat-pan-1", event1Id, "Panitia", 150_000L, "Kontribusi seragam & operasional panitia inti.", isVip = false, isInvitedGuest = false),
            CategoryEntity("cat-reg-2", event2Id, "Reguler", 175_000L, "Akses acara temu kangen & makan siang.", isVip = false, isInvitedGuest = false),
            CategoryEntity("cat-vip-2", event2Id, "VIP", 350_000L, "Akses lounge khusus & paket cendera mata.", isVip = true, isInvitedGuest = false)
        )
        db.categoryDao().insertAll(categories)

        data class RawSeedParticipant(
            val id: String,
            val regNo: String,
            val name: String,
            val nia: String,
            val batch: String,
            val gradYear: String,
            val major: String,
            val gender: String,
            val wa: String,
            val email: String,
            val address: String,
            val job: String,
            val catId: String,
            val catName: String,
            val payStatus: PaymentStatus,
            val attStatus: AttendanceStatus,
            val queue: Int,
            val minutesAgoCheckIn: Long? = null
        )

        val rawParticipants = listOf(
            RawSeedParticipant("p-01", "REU-2026-0001", "Rizky Pratama Putra", "NIA-2010-0142", "2010", "2013", "IPA 1", "Laki-laki", "6281234567801", "rizky.pratama@alumni.id", "Jl. Kemang Raya No. 18, Jakarta Selatan", "Product Director di Nusantara Tech", "cat-vip-1", "VIP", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 1, 145),
            RawSeedParticipant("p-02", "REU-2026-0002", "Siti Rahmawati", "NIA-2010-0089", "2010", "2013", "IPS 2", "Perempuan", "6281234567802", "siti.rahma@alumni.id", "Jl. Dago Pakar No. 4, Bandung", "Arsitek Utama Studio Ruang", "cat-reg-1", "Reguler", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 2, 110),
            RawSeedParticipant("p-03", "REU-2026-0003", "Dr. Hendra Wijaya", "NIA-2005-0011", "2005", "2008", "IPA 2", "Laki-laki", "6281234567803", "hendra.wijaya@alumni.id", "Jl. Menteng Dalam No. 7, Jakarta Pusat", "Dokter Spesialis RS Harapan", "cat-vip-1", "VIP", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 3, 95),
            RawSeedParticipant("p-04", "REU-2026-0004", "Prof. H. Ahmad Fauzi", "TAMU-001", "1995", "1998", "Dewan Guru", "Laki-laki", "6281234567804", "ahmad.fauzi@sekolah.id", "Jl. Pajajaran No. 32, Bogor", "Guru Besar & Pembina Alumni", "cat-tamu-1", "Tamu Undangan", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 4, 80),
            RawSeedParticipant("p-05", "REU-2026-0005", "Dewi Lestari Anggraini", "NIA-2012-0210", "2012", "2015", "IPA 3", "Perempuan", "6281234567805", "dewi.lestari@alumni.id", "Jl. Raya Darmo No. 55, Surabaya", "Senior Financial Analyst", "cat-reg-1", "Reguler", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 5, 42),
            RawSeedParticipant("p-06", "REU-2026-0006", "Bagus Santoso", "NIA-2015-0301", "2015", "2018", "Bahasa", "Laki-laki", "6281234567806", "bagus.santoso@alumni.id", "Jl. Kaliurang KM 7, Yogyakarta", "Creative Director Visual Karya", "cat-pan-1", "Panitia", PaymentStatus.LUNAS, AttendanceStatus.HADIR, 6, 25),
            RawSeedParticipant("p-07", "REU-2026-0007", "Nadia Kusuma Wardani", "NIA-2018-0415", "2018", "2021", "IPA 1", "Perempuan", "6281234567807", "nadia.kusuma@alumni.id", "Jl. Bintaro Jaya Sektor 9, Tangerang", "Data Scientist", "cat-reg-1", "Reguler", PaymentStatus.MENUNGGU_VERIFIKASI, AttendanceStatus.BELUM_HADIR, 7),
            RawSeedParticipant("p-08", "REU-2026-0008", "Fajar Nugroho", "NIA-2008-0054", "2008", "2011", "IPS 1", "Laki-laki", "6281234567808", "fajar.nugroho@alumni.id", "Jl. Pandanaran No. 12, Semarang", "CEO Kopi Nusantara", "cat-vip-1", "VIP", PaymentStatus.LUNAS, AttendanceStatus.BELUM_HADIR, 8),
            RawSeedParticipant("p-09", "REU-2026-0009", "Aulia Putri Maharani", "NIA-2015-0338", "2015", "2018", "IPS 3", "Perempuan", "6281234567809", "aulia.putri@alumni.id", "Jl. Tebet Timur No. 29, Jakarta Selatan", "Corporate Legal Counsel", "cat-reg-1", "Reguler", PaymentStatus.BELUM_BAYAR, AttendanceStatus.BELUM_HADIR, 9),
            RawSeedParticipant("p-10", "REU-2026-0010", "Ibu Hj. Kartini", "TAMU-002", "1990", "1993", "Kepala Sekolah", "Perempuan", "6281234567810", "kartini@sekolah.id", "Jl. Veteran No. 10, Depok", "Kepala Sekolah Periode 2008–2016", "cat-tamu-1", "Tamu Undangan", PaymentStatus.LUNAS, AttendanceStatus.BELUM_HADIR, 10),
            RawSeedParticipant("p-11", "REU-2026-0011", "Dimas Aditya", "NIA-2020-0509", "2020", "2023", "IPA 4", "Laki-laki", "6281234567811", "dimas.aditya@alumni.id", "Jl. Margonda Raya No. 88, Depok", "Software Engineer", "cat-reg-1", "Reguler", PaymentStatus.MENUNGGU_VERIFIKASI, AttendanceStatus.BELUM_HADIR, 11),
            RawSeedParticipant("p-12", "REU-2026-0012", "Rina Oktaviani", "NIA-2012-0197", "2012", "2015", "IPA 2", "Perempuan", "6281234567812", "rina.oktaviani@alumni.id", "Jl. Sudirman No. 101, Bekasi", "Manajer Operasional Logistik", "cat-reg-1", "Reguler", PaymentStatus.DITOLAK, AttendanceStatus.BELUM_HADIR, 12)
        )

        val participantEntities = rawParticipants.mapIndexed { idx, p ->
            ParticipantEntity(
                id = p.id,
                eventId = event1Id,
                registrationNumber = p.regNo,
                fullName = p.name,
                alumniIdNumber = p.nia,
                batch = p.batch,
                graduationYear = p.gradYear,
                classOrMajor = p.major,
                gender = p.gender,
                birthPlaceDate = "Jakarta, 14 Mei ${p.batch.toIntOrNull()?.minus(18) ?: 1992}",
                whatsappNumber = p.wa,
                email = p.email,
                address = p.address,
                organizationOrJob = p.job,
                photoUri = null,
                categoryId = p.catId,
                categoryName = p.catName,
                paymentStatus = p.payStatus.name,
                attendanceStatus = p.attStatus.name,
                qrToken = qrManager.generateParticipantToken("REU1", event1Id, p.id),
                queueNumber = p.queue,
                isConfirmedAttending = true,
                registeredAt = now - 86400000L * (15 - idx),
                updatedAt = now - 3600000L * (12 - idx),
                syncStatus = SyncStatus.SYNCED.name
            )
        } + listOf(
            ParticipantEntity(
                id = "p-evt2-01",
                eventId = event2Id,
                registrationNumber = "TK-2027-0001",
                fullName = "Andi Firmansyah",
                alumniIdNumber = "NIA-2013-0277",
                batch = "2013",
                graduationYear = "2016",
                classOrMajor = "IPA 2",
                gender = "Laki-laki",
                whatsappNumber = "6281299988801",
                email = "andi.firmansyah@alumni.id",
                address = "Bogor Baru Blok B3",
                organizationOrJob = "Konsultan IT",
                categoryId = "cat-reg-2",
                categoryName = "Reguler",
                paymentStatus = PaymentStatus.LUNAS.name,
                attendanceStatus = AttendanceStatus.BELUM_HADIR.name,
                qrToken = qrManager.generateParticipantToken("REU1", event2Id, "p-evt2-01"),
                queueNumber = 1,
                registeredAt = now - 86400000L * 4,
                updatedAt = now - 86400000L * 4
            )
        )
        db.participantDao().insertAll(participantEntities)

        val defaultPwdHash = PasswordHasher.hashPassword("reuni2026")
        val users = listOf(
            UserEntity(
                id = "usr-super",
                fullName = "Budi Hartono (Ketua Umum)",
                email = "superadmin@reuni.id",
                passwordHash = defaultPwdHash,
                role = UserRole.SUPER_ADMIN.name,
                isActive = true,
                createdAt = now - 86400000L * 30
            ),
            UserEntity(
                id = "usr-admin",
                fullName = "Sarah Amelia (Sekretaris Panitia)",
                email = "panitia@reuni.id",
                passwordHash = defaultPwdHash,
                role = UserRole.ADMIN_PANITIA.name,
                isActive = true,
                createdAt = now - 86400000L * 25
            ),
            UserEntity(
                id = "usr-petugas",
                fullName = "Andi Wijaya (Petugas Meja QR)",
                email = "petugas@reuni.id",
                passwordHash = defaultPwdHash,
                role = UserRole.PETUGAS_REGISTRASI.name,
                isActive = true,
                createdAt = now - 86400000L * 20
            ),
            UserEntity(
                id = "usr-peserta",
                fullName = "Rizky Pratama Putra",
                email = "rizky.pratama@alumni.id",
                passwordHash = defaultPwdHash,
                role = UserRole.PESERTA.name,
                linkedParticipantId = "p-01",
                isActive = true,
                createdAt = now - 86400000L * 15
            )
        )
        db.userDao().insertAll(users)

        val attendanceSeed = rawParticipants.filter { it.attStatus == AttendanceStatus.HADIR }.mapIndexed { idx, p ->
            AttendanceEntity(
                id = "att-${p.id}",
                eventId = event1Id,
                participantId = p.id,
                participantName = p.name,
                registrationNumber = p.regNo,
                batch = p.batch,
                categoryName = p.catName,
                checkedInAt = now - (p.minutesAgoCheckIn ?: 10L) * 60_000L,
                checkedInByUserId = if (idx % 2 == 0) "usr-petugas" else "usr-admin",
                checkedInByName = if (idx % 2 == 0) "Andi Wijaya (Petugas Meja QR)" else "Sarah Amelia (Sekretaris Panitia)",
                method = if (idx == 4) AttendanceMethod.MANUAL_ADMIN.name else AttendanceMethod.QR_SCAN.name,
                status = AttendanceRecordStatus.HADIR.name,
                syncStatus = SyncStatus.SYNCED.name
            )
        }
        db.attendanceDao().insertAll(attendanceSeed)

        val paymentSeed = rawParticipants.filter { it.catId != "cat-tamu-1" && it.payStatus != PaymentStatus.BELUM_BAYAR }.mapIndexed { idx, p ->
            val fee = when (p.catName) {
                "VIP" -> 500_000L
                "Panitia" -> 150_000L
                else -> 250_000L
            }
            PaymentEntity(
                id = "pay-${p.id}",
                eventId = event1Id,
                participantId = p.id,
                participantName = p.name,
                registrationNumber = p.regNo,
                categoryName = p.catName,
                amount = fee,
                method = if (idx % 3 == 0) PaymentMethod.TUNAI.name else PaymentMethod.TRANSFER.name,
                status = p.payStatus.name,
                verifiedByUserId = if (p.payStatus == PaymentStatus.LUNAS || p.payStatus == PaymentStatus.DITOLAK) "usr-admin" else null,
                verifiedByName = if (p.payStatus == PaymentStatus.LUNAS || p.payStatus == PaymentStatus.DITOLAK) "Sarah Amelia (Sekretaris Panitia)" else null,
                notes = when (p.payStatus) {
                    PaymentStatus.LUNAS -> "Terverifikasi mutasi rekening panitia"
                    PaymentStatus.MENUNGGU_VERIFIKASI -> "Menunggu pengecekan bukti transfer BCA"
                    PaymentStatus.DITOLAK -> "Bukti transfer buram, mohon unggah ulang"
                    else -> ""
                },
                createdAt = now - 86400000L * (10 - idx.coerceAtMost(9)),
                verifiedAt = if (p.payStatus == PaymentStatus.LUNAS || p.payStatus == PaymentStatus.DITOLAK) now - 86400000L * 2 else null
            )
        }
        db.paymentDao().insertAll(paymentSeed)

        val schedules = listOf(
            EventScheduleEntity("sch-1", event1Id, "08:30 - 09:30", "Registrasi Ulang & Pemindaian QR", "Tim Registrasi", "Foyer Utama Ballroom", "Pembagian lanyard, suvenir, dan foto di photobooth.", 1),
            EventScheduleEntity("sch-2", event1Id, "09:30 - 10:15", "Pembukaan & Sambutan Ketua Panitia", "Budi Hartono & Kepala Sekolah", "Panggung Utama", "Menyanyikan Indonesia Raya, doa bersama, dan sambutan kehormatan.", 2),
            EventScheduleEntity("sch-3", event1Id, "10:15 - 12:00", "Talkshow Sinergi Lintas Angkatan", "Dr. Hendra & Rizky Pratama", "Panggung Utama", "Berbagi pengalaman karier, kolaborasi bisnis, dan beasiswa alumni.", 3),
            EventScheduleEntity("sch-4", event1Id, "12:00 - 13:30", "Ramah Tamah & Makan Siang", "Seluruh Peserta", "Dining Hall", "Sesi foto per angkatan dan akustik musik nostalgia.", 4),
            EventScheduleEntity("sch-5", event1Id, "18:30 - 21:00", "Gala Dinner & Malam Puncak", "Panitia & Bintang Tamu", "Grand Ballroom", "Penyerahan plakat guru purna tugas dan doorprize utama.", 5),
            EventScheduleEntity("sch-6", event2Id, "13:00 - 14:00", "Registrasi & Kumpul Angkatan", "Panitia 2010-2015", "Pendopo Utama", "Registrasi QR dan pembagian konsumsi.", 1)
        )
        db.scheduleDao().insertAll(schedules)

        val notifications = listOf(
            NotificationEntity("notif-1", event1Id, "Pendaftaran Baru Diterima", "Dimas Aditya (Angkatan 2020) telah mendaftar sebagai peserta Reguler.", NotificationType.PENDAFTARAN.name, "ADMIN", false, now - 3600_000L * 3),
            NotificationEntity("notif-2", event1Id, "Pembayaran Menunggu Verifikasi", "Nadia Kusuma Wardani mengunggah bukti transfer Rp 250.000.", NotificationType.PEMBAYARAN.name, "ADMIN", false, now - 3600_000L * 2),
            NotificationEntity("notif-3", event1Id, "Pengingat Acara Reuni Akbar", "Jangan lupa membawa Kartu Peserta Digital / QR Code saat registrasi ulang di Grand Ballroom.", NotificationType.PENGINGAT.name, "ALL", false, now - 3600_000L),
            NotificationEntity("notif-4", event1Id, "Konfirmasi Kehadiran Tercatat", "Bagus Santoso (2015) baru saja check-in melalui QR Code.", NotificationType.ABSENSI.name, "ADMIN", true, now - 1500_000L)
        )
        db.notificationDao().insertAll(notifications)

        val logs = listOf(
            ActivityLogEntity("log-1", "usr-super", "Budi Hartono (Ketua Umum)", UserRole.SUPER_ADMIN.label, "INISIALISASI_ACARA", "Event", "Membuat acara Reuni Akbar Lintas Angkatan 2026", now - 86400000L * 10),
            ActivityLogEntity("log-2", "usr-admin", "Sarah Amelia (Sekretaris Panitia)", UserRole.ADMIN_PANITIA.label, "VERIFIKASI_PEMBAYARAN", "Pembayaran", "Memverifikasi pelunasan kategori VIP atas nama Rizky Pratama Putra", now - 86400000L * 2),
            ActivityLogEntity("log-3", "usr-petugas", "Andi Wijaya (Petugas Meja QR)", UserRole.PETUGAS_REGISTRASI.label, "SCAN_ABSENSI", "Absensi", "Mencatat kehadiran Bagus Santoso (REU-2026-0006)", now - 1500_000L)
        )
        db.activityLogDao().insertAll(logs)

        db.appSettingsDao().upsert(
            AppSettingsEntity(
                id = "default",
                appName = "Reunion Attend",
                activeEventId = event1Id,
                qrPrefix = "REU1",
                darkModeEnabled = false,
                themeMode = ThemeMode.SYSTEM.name,
                dynamicColorEnabled = false,
                offlineModeEnabled = false,
                allowSelfRegistration = true,
                requirePaymentBeforeCheckIn = false,
                lastSyncAt = now,
                lastBackupAt = null
            )
        )
    }
}
