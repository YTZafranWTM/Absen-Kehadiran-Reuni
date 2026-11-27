package com.example.data.model

enum class UserRole(val label: String, val badge: String) {
    SUPER_ADMIN("Super Admin", "SUPER ADMIN"),
    ADMIN_PANITIA("Admin / Panitia", "PANITIA"),
    PETUGAS_REGISTRASI("Petugas Registrasi", "PETUGAS QR"),
    PESERTA("Peserta Reuni", "PESERTA");

    fun canManageUsers(): Boolean = this == SUPER_ADMIN
    fun canManageSettings(): Boolean = this == SUPER_ADMIN
    fun canManageEvents(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA
    fun canManageParticipants(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA
    fun canVerifyPayments(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA
    fun canScanAttendance(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA || this == PETUGAS_REGISTRASI
    fun canCorrectAttendance(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA
    fun canViewReports(): Boolean = this == SUPER_ADMIN || this == ADMIN_PANITIA
    fun canViewDashboard(): Boolean = this != PESERTA
}

enum class PaymentStatus(val label: String) {
    BELUM_BAYAR("Belum Bayar"),
    MENUNGGU_VERIFIKASI("Menunggu Verifikasi"),
    LUNAS("Lunas"),
    DITOLAK("Ditolak")
}

enum class PaymentMethod(val label: String) {
    TUNAI("Tunai"),
    TRANSFER("Transfer Bank")
}

enum class AttendanceStatus(val label: String) {
    BELUM_HADIR("Belum Hadir"),
    HADIR("Hadir")
}

enum class AttendanceMethod(val label: String) {
    QR_SCAN("Scan QR Code"),
    MANUAL_ADMIN("Input Manual"),
    OFFLINE_SCAN("Scan Offline")
}

enum class AttendanceRecordStatus(val label: String) {
    HADIR("Tercatat Hadir"),
    DIBATALKAN("Dibatalkan / Koreksi")
}

enum class NotificationType(val label: String) {
    PENDAFTARAN("Pendaftaran"),
    PEMBAYARAN("Pembayaran"),
    ABSENSI("Absensi"),
    PENGINGAT("Pengingat Acara"),
    JADWAL("Perubahan Jadwal"),
    PENGUMUMAN("Pengumuman")
}

enum class SyncStatus(val label: String) {
    SYNCED("Tersinkron"),
    PENDING_SYNC("Menunggu Sinkronisasi")
}

enum class ThemeMode(val label: String, val shortLabel: String) {
    SYSTEM("Ikuti Pengaturan HP", "Sistem HP"),
    LIGHT("Mode Terang", "Terang"),
    DARK("Mode Gelap", "Gelap");

    fun next(): ThemeMode = when (this) {
        SYSTEM -> LIGHT
        LIGHT -> DARK
        DARK -> SYSTEM
    }
}
