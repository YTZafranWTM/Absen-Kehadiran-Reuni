package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.export.DigitalCardRenderer
import com.example.data.export.QrImageDecoder
import com.example.data.export.ReportExporter
import com.example.data.local.*
import com.example.data.model.*
import com.example.data.repository.CheckInValidationResult
import com.example.data.repository.ReunionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

enum class AppDestination(val title: String) {
    DASHBOARD("Dashboard"),
    SCANNER("Absensi QR"),
    PARTICIPANTS("Data Peserta"),
    DIGITAL_CARD("Kartu Digital"),
    PAYMENTS("Pembayaran"),
    EVENTS("Acara & Jadwal"),
    NOTIFICATIONS("Notifikasi"),
    REPORTS("Laporan & Analisis"),
    SETTINGS("Pengaturan")
}

data class DashboardStats(
    val totalRegistered: Int = 0,
    val totalPresent: Int = 0,
    val totalAbsent: Int = 0,
    val totalVip: Int = 0,
    val totalInvitedGuests: Int = 0,
    val totalPaid: Int = 0,
    val totalUnpaid: Int = 0,
    val attendancePercent: Float = 0f,
    val totalRevenue: Long = 0L,
    val pendingVerificationCount: Int = 0,
    val pendingSyncCount: Int = 0
)

data class WelcomeCelebration(
    val participant: ParticipantEntity,
    val checkedInAtMillis: Long,
    val methodLabel: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class ReunionViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext
    val repository = ReunionRepository(appContext)

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    private val _currentDestination = MutableStateFlow(AppDestination.DASHBOARD)
    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _showOnlineRegistration = MutableStateFlow(false)
    val showOnlineRegistration: StateFlow<Boolean> = _showOnlineRegistration.asStateFlow()

    private val _showBigDisplay = MutableStateFlow(false)
    val showBigDisplay: StateFlow<Boolean> = _showBigDisplay.asStateFlow()

    private val _selectedCardParticipantId = MutableStateFlow<String?>(null)

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _authError = MutableStateFlow<String?>(null)
    val authError: StateFlow<String?> = _authError.asStateFlow()

    private val _registeredSuccessParticipant = MutableStateFlow<ParticipantEntity?>(null)
    val registeredSuccessParticipant: StateFlow<ParticipantEntity?> = _registeredSuccessParticipant.asStateFlow()

    private val _checkInValidation = MutableStateFlow<CheckInValidationResult?>(null)
    val checkInValidation: StateFlow<CheckInValidationResult?> = _checkInValidation.asStateFlow()

    private val _welcomeCelebration = MutableStateFlow<WelcomeCelebration?>(null)
    val welcomeCelebration: StateFlow<WelcomeCelebration?> = _welcomeCelebration.asStateFlow()

    val settings: StateFlow<AppSettingsEntity?> = repository.observeSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val events: StateFlow<List<EventEntity>> = repository.observeEvents()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeEvent: StateFlow<EventEntity?> = combine(settings, events) { s, list ->
        list.firstOrNull { it.id == s?.activeEventId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val activeEventIdFlow: Flow<String> = activeEvent.map { it?.id ?: "" }.distinctUntilChanged()

    val participants: StateFlow<List<ParticipantEntity>> = activeEventIdFlow
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repository.observeParticipants(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceEntity>> = activeEventIdFlow
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repository.observeAttendance(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val payments: StateFlow<List<PaymentEntity>> = activeEventIdFlow
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repository.observePayments(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = activeEventIdFlow
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repository.observeCategories(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val schedules: StateFlow<List<EventScheduleEntity>> = activeEventIdFlow
        .flatMapLatest { id -> if (id.isBlank()) flowOf(emptyList()) else repository.observeSchedules(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val users: StateFlow<List<UserEntity>> = repository.observeUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notifications: StateFlow<List<NotificationEntity>> = repository.observeNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.observeActivityLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardStats: StateFlow<DashboardStats> = combine(
        participants,
        categories,
        payments,
        attendanceRecords
    ) { pList, catList, payList, attList ->
        val vipCatIds = catList.filter { it.isVip }.map { it.id }.toSet()
        val guestCatIds = catList.filter { it.isInvitedGuest }.map { it.id }.toSet()
        val totalReg = pList.size
        val present = pList.count { it.attendanceStatus == AttendanceStatus.HADIR.name }
        val absent = (totalReg - present).coerceAtLeast(0)
        val vip = pList.count { it.categoryId in vipCatIds || it.categoryName.contains("VIP", ignoreCase = true) }
        val guests = pList.count { it.categoryId in guestCatIds || it.categoryName.contains("Tamu", ignoreCase = true) }
        val paid = pList.count { it.paymentStatus == PaymentStatus.LUNAS.name }
        val unpaid = pList.count { it.paymentStatus != PaymentStatus.LUNAS.name }
        val percent = if (totalReg > 0) (present * 100f) / totalReg else 0f
        val revenue = payList.filter { it.status == PaymentStatus.LUNAS.name }.sumOf { it.amount }
        val pendingVerify = payList.count { it.status == PaymentStatus.MENUNGGU_VERIFIKASI.name }
        val pendingSync = pList.count { it.syncStatus == SyncStatus.PENDING_SYNC.name } +
            attList.count { it.syncStatus == SyncStatus.PENDING_SYNC.name }
        DashboardStats(
            totalRegistered = totalReg,
            totalPresent = present,
            totalAbsent = absent,
            totalVip = vip,
            totalInvitedGuests = guests,
            totalPaid = paid,
            totalUnpaid = unpaid,
            attendancePercent = percent,
            totalRevenue = revenue,
            pendingVerificationCount = pendingVerify,
            pendingSyncCount = pendingSync
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    val selectedCardParticipant: StateFlow<ParticipantEntity?> = combine(
        participants,
        _selectedCardParticipantId,
        currentUser
    ) { list, selectedId, user ->
        val targetId = selectedId ?: user?.linkedParticipantId
        list.firstOrNull { it.id == targetId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val unreadNotificationCount: StateFlow<Int> = combine(notifications, currentUser) { list, user ->
        val isPeserta = user?.role == UserRole.PESERTA.name
        list.count { !it.isRead && (!isPeserta || it.targetRole == "ALL" || it.targetRole == "PESERTA") }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    init {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.initializeDatabase()
            }
            _isInitialized.value = true
        }
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    fun showMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun clearAuthError() {
        _authError.value = null
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _authError.value = null
            val res = withContext(Dispatchers.IO) {
                repository.authenticate(email, password)
            }
            res.onSuccess { user ->
                _currentUser.value = user
                _showOnlineRegistration.value = false
                val role = runCatching { UserRole.valueOf(user.role) }.getOrDefault(UserRole.PESERTA)
                _currentDestination.value = when (role) {
                    UserRole.PESERTA -> AppDestination.DIGITAL_CARD
                    UserRole.PETUGAS_REGISTRASI -> AppDestination.SCANNER
                    else -> AppDestination.DASHBOARD
                }
                if (user.linkedParticipantId != null) {
                    _selectedCardParticipantId.value = user.linkedParticipantId
                }
            }.onFailure { err ->
                _authError.value = err.message ?: "Gagal login."
            }
        }
    }

    fun logout() {
        _currentUser.value = null
        _showBigDisplay.value = false
        _checkInValidation.value = null
        _welcomeCelebration.value = null
    }

    fun navigateTo(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun openDigitalCardFor(participant: ParticipantEntity) {
        _selectedCardParticipantId.value = participant.id
        _currentDestination.value = AppDestination.DIGITAL_CARD
    }

    fun setOnlineRegistrationOpen(open: Boolean) {
        _registeredSuccessParticipant.value = null
        _showOnlineRegistration.value = open
    }

    fun setBigDisplayOpen(open: Boolean) {
        _showBigDisplay.value = open
    }

    fun submitOnlineRegistration(
        fullName: String,
        batch: String,
        graduationYear: String,
        classOrMajor: String,
        whatsapp: String,
        email: String,
        address: String,
        job: String,
        category: CategoryEntity,
        isConfirmed: Boolean,
        photoUri: String?,
        customPassword: String? = null
    ) {
        val eventId = activeEvent.value?.id ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.registerParticipantOnline(
                    eventId = eventId,
                    fullName = fullName,
                    batch = batch,
                    graduationYear = graduationYear,
                    classOrMajor = classOrMajor,
                    whatsappNumber = whatsapp,
                    email = email,
                    address = address,
                    organizationOrJob = job,
                    category = category,
                    isConfirmedAttending = isConfirmed,
                    photoUri = photoUri,
                    actorUser = _currentUser.value,
                    customPassword = customPassword
                )
            }
            res.onSuccess { p ->
                _registeredSuccessParticipant.value = p
                _selectedCardParticipantId.value = p.id
                _snackbarMessage.value = "Pendaftaran berhasil! No. Registrasi: ${p.registrationNumber}"
            }.onFailure { e ->
                _snackbarMessage.value = e.message ?: "Gagal mendaftar."
            }
        }
    }

    fun saveParticipant(participant: ParticipantEntity) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.upsertParticipant(participant, actor)
                .onSuccess { _snackbarMessage.value = "Data ${participant.fullName} berhasil disimpan." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal menyimpan data." }
        }
    }

    fun deleteParticipant(participant: ParticipantEntity) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteParticipant(participant, actor)
                .onSuccess { _snackbarMessage.value = "Peserta ${participant.fullName} dihapus." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal menghapus peserta." }
        }
    }

    fun validateQrCode(rawToken: String) {
        val eventId = activeEvent.value?.id ?: return
        viewModelScope.launch {
            val result = repository.validateQrForCheckIn(rawToken, eventId)
            _checkInValidation.value = result
        }
    }

    fun decodeQrFromImageUri(uri: Uri) {
        viewModelScope.launch {
            val decoded = withContext(Dispatchers.IO) {
                QrImageDecoder.decodeFromUri(appContext, uri)
            }
            if (decoded != null) {
                validateQrCode(decoded)
            } else {
                _checkInValidation.value = CheckInValidationResult.Invalid("Tidak ditemukan QR Code yang terbaca pada gambar tersebut.")
            }
        }
    }

    fun dismissCheckInValidation() {
        _checkInValidation.value = null
    }

    fun confirmParticipantCheckIn(
        participant: ParticipantEntity,
        method: AttendanceMethod
    ) {
        val actor = _currentUser.value ?: return
        val offline = settings.value?.offlineModeEnabled == true
        viewModelScope.launch {
            repository.confirmCheckIn(participant, actor, method, offline)
                .onSuccess { record ->
                    _checkInValidation.value = null
                    _welcomeCelebration.value = WelcomeCelebration(
                        participant = participant,
                        checkedInAtMillis = record.checkedInAt,
                        methodLabel = AttendanceMethod.valueOf(record.method).label
                    )
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.message ?: "Gagal mencatat kehadiran."
                }
        }
    }

    fun dismissWelcomeCelebration() {
        _welcomeCelebration.value = null
    }

    fun cancelAttendance(record: AttendanceEntity, reason: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.cancelOrCorrectAttendance(record, reason, actor)
                .onSuccess { _snackbarMessage.value = "Absensi ${record.participantName} dibatalkan & dicatat ke riwayat." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal membatalkan absensi." }
        }
    }

    fun toggleDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleDarkMode(enabled)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
            _snackbarMessage.value = "Tema aplikasi: ${mode.label}."
        }
    }

    fun cycleThemeMode() {
        val current = settings.value?.themeMode?.let {
            runCatching { ThemeMode.valueOf(it) }.getOrNull()
        } ?: ThemeMode.SYSTEM
        setThemeMode(current.next())
    }

    fun toggleDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleDynamicColor(enabled)
            _snackbarMessage.value = if (enabled) {
                "Warna dinamis mengikuti tema HP diaktifkan."
            } else {
                "Warna khas Navy & Gold Reunion diaktifkan."
            }
        }
    }

    fun toggleOfflineMode(enabled: Boolean) {
        val actor = _currentUser.value
        val current = settings.value ?: return
        viewModelScope.launch {
            repository.updateSettings(current.copy(offlineModeEnabled = enabled), actor)
            _snackbarMessage.value = if (enabled) "Mode Absensi Offline diaktifkan." else "Mode Online aktif."
        }
    }

    fun syncOfflineData() {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            val count = repository.syncOfflineRecords(actor)
            _snackbarMessage.value = if (count > 0) {
                "Berhasil menyinkronkan $count data offline."
            } else {
                "Semua data sudah tersinkronisasi."
            }
        }
    }

    fun submitPayment(
        participant: ParticipantEntity,
        amount: Long,
        method: PaymentMethod,
        proofUri: String?,
        notes: String,
        autoApprove: Boolean
    ) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.recordPayment(participant, amount, method, proofUri, notes, autoApprove, actor)
                .onSuccess { _snackbarMessage.value = "Pembayaran ${participant.fullName} berhasil dicatat." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal mencatat pembayaran." }
        }
    }

    fun verifyPayment(payment: PaymentEntity, approved: Boolean, notes: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.verifyPayment(payment, approved, notes, actor)
                .onSuccess {
                    _snackbarMessage.value = if (approved) "Pembayaran diverifikasi LUNAS." else "Pembayaran ditolak."
                }
        }
    }

    fun saveEvent(event: EventEntity, setActive: Boolean, copyFromEventId: String? = null) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.upsertEvent(event, setActive, actor, copyFromEventId)
                .onSuccess {
                    _snackbarMessage.value = if (setActive) {
                        "Acara '${event.name}' berhasil disimpan & diaktifkan."
                    } else {
                        "Acara '${event.name}' berhasil disimpan untuk waktu berikutnya."
                    }
                }
                .onFailure {
                    _snackbarMessage.value = it.message ?: "Gagal menyimpan acara."
                }
        }
    }

    fun deleteEvent(eventId: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteEvent(eventId, actor)
                .onSuccess { _snackbarMessage.value = "Acara tersimpan berhasil dihapus." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal menghapus acara." }
        }
    }

    fun switchActiveEvent(eventId: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.setActiveEvent(eventId, actor)
            _snackbarMessage.value = "Acara aktif diperbarui."
        }
    }

    fun saveSchedule(schedule: EventScheduleEntity) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.upsertSchedule(schedule, actor)
            _snackbarMessage.value = "Rundown kegiatan disimpan."
        }
    }

    fun deleteSchedule(id: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteSchedule(id, actor)
            _snackbarMessage.value = "Item jadwal dihapus."
        }
    }

    fun sendAnnouncement(title: String, message: String) {
        val actor = _currentUser.value ?: return
        val eventId = activeEvent.value?.id ?: return
        if (title.isBlank() || message.isBlank()) {
            _snackbarMessage.value = "Judul dan isi pengumuman wajib diisi."
            return
        }
        viewModelScope.launch {
            repository.broadcastAnnouncement(eventId, title, message, actor)
            _snackbarMessage.value = "Pengumuman dikirim ke seluruh peserta."
        }
    }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { repository.markNotificationRead(id) }
    }

    fun markAllNotificationsRead() {
        viewModelScope.launch { repository.markAllNotificationsRead() }
    }

    fun saveCategory(category: CategoryEntity) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.upsertCategory(category, actor)
            _snackbarMessage.value = "Kategori ${category.name} disimpan."
        }
    }

    fun deleteCategory(id: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteCategory(id, actor)
            _snackbarMessage.value = "Kategori dihapus."
        }
    }

    fun saveUser(
        existingId: String?,
        fullName: String,
        email: String,
        rawPassword: String?,
        role: UserRole,
        isActive: Boolean
    ) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.upsertUser(existingId, fullName, email, rawPassword, role, isActive, actor)
                .onSuccess { _snackbarMessage.value = "Akun pengguna $fullName disimpan." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal menyimpan akun." }
        }
    }

    fun deleteUser(id: String) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            repository.deleteUser(id, actor)
                .onSuccess { _snackbarMessage.value = "Akun dihapus." }
                .onFailure { _snackbarMessage.value = it.message ?: "Gagal menghapus akun." }
        }
    }

    fun changePassword(newPass: String, oldPass: String? = null) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.changePassword(user.id, newPass, oldPass)
            }
            res.onSuccess { updated ->
                _currentUser.value = updated
                _snackbarMessage.value = "Kata sandi berhasil diganti."
            }.onFailure {
                _snackbarMessage.value = it.message ?: "Gagal mengubah kata sandi."
            }
        }
    }

    fun changePasswordByEmail(
        email: String,
        oldPass: String,
        newPass: String,
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                repository.changePasswordByEmail(email, oldPass, newPass)
            }
            res.onSuccess {
                onResult(true, "Kata sandi berhasil diganti! Silakan masuk dengan sandi baru.")
            }.onFailure {
                onResult(false, it.message ?: "Gagal mengganti kata sandi.")
            }
        }
    }

    fun updateAppSettings(newSettings: AppSettingsEntity) {
        val actor = _currentUser.value
        viewModelScope.launch {
            repository.updateSettings(newSettings, actor)
            _snackbarMessage.value = "Pengaturan aplikasi disimpan."
        }
    }

    fun importCsvFromUri(uri: Uri) {
        val actor = _currentUser.value ?: return
        val eventId = activeEvent.value?.id ?: return
        val cats = categories.value
        viewModelScope.launch {
            val lines = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.readLines() ?: emptyList()
            }
            val count = repository.importParticipantsCsv(eventId, lines, cats, actor)
            _snackbarMessage.value = if (count > 0) {
                "Berhasil mengimpor $count peserta baru dari file."
            } else {
                "Tidak ada peserta baru yang valid untuk diimpor."
            }
        }
    }

    suspend fun buildBackupJson(): String? {
        val actor = _currentUser.value ?: return null
        return repository.exportBackupJson(actor)
    }

    fun restoreBackupFromUri(uri: Uri) {
        val actor = _currentUser.value ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            }
            repository.restoreBackupJson(text, actor)
                .onSuccess { count -> _snackbarMessage.value = "Berhasil memulihkan $count data dari cadangan." }
                .onFailure { _snackbarMessage.value = "Format file cadangan tidak valid." }
        }
    }

    fun exportAndShareCardPng(participant: ParticipantEntity, share: Boolean, viaWhatsApp: Boolean = false) {
        val event = activeEvent.value
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.saveCardPngToCache(appContext, participant, event)
            }
            if (viaWhatsApp) {
                ReportExporter.openWhatsAppWithCard(appContext, participant, event, file)
            } else if (share) {
                ReportExporter.shareFile(appContext, file, "image/png", "Unduh / Bagikan Kartu PNG")
            }
        }
    }

    fun exportAndShareCardPdf(participant: ParticipantEntity, printDirect: Boolean = false) {
        val event = activeEvent.value
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportSingleCardPdf(appContext, participant, event)
            }
            if (printDirect) {
                ReportExporter.printPdfFile(appContext, file, "Kartu_${participant.registrationNumber}")
            } else {
                ReportExporter.shareFile(appContext, file, "application/pdf", "Unduh / Bagikan Kartu PDF")
            }
        }
    }

    fun exportBulkCardsPdf(list: List<ParticipantEntity>, printDirect: Boolean = false) {
        if (list.isEmpty()) {
            _snackbarMessage.value = "Tidak ada peserta untuk dicetak."
            return
        }
        val event = activeEvent.value
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportBulkCardsPdf(appContext, list, event)
            }
            if (printDirect) {
                ReportExporter.printPdfFile(appContext, file, "Cetak_Massal_Kartu_Reuni")
            } else {
                ReportExporter.shareFile(appContext, file, "application/pdf", "Ekspor Kartu Massal PDF")
            }
        }
    }

    fun exportParticipantsCsv(list: List<ParticipantEntity>) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportParticipantsCsv(appContext, list)
            }
            ReportExporter.shareFile(appContext, file, "text/csv", "Ekspor Data Excel / CSV")
        }
    }

    fun exportParticipantsPdf(list: List<ParticipantEntity>, title: String, printDirect: Boolean = false) {
        val eventName = activeEvent.value?.name ?: "Reuni Alumni"
        viewModelScope.launch {
            val rows = list.map { p ->
                listOf(
                    p.registrationNumber,
                    p.fullName,
                    p.batch,
                    p.categoryName,
                    runCatching { PaymentStatus.valueOf(p.paymentStatus).label }.getOrDefault(p.paymentStatus),
                    runCatching { AttendanceStatus.valueOf(p.attendanceStatus).label }.getOrDefault(p.attendanceStatus)
                )
            }
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportTablePdf(
                    context = appContext,
                    title = title,
                    subtitle = eventName,
                    headers = listOf("No. Reg", "Nama", "Angkatan", "Kategori", "Bayar", "Hadir"),
                    rows = rows,
                    fileName = "Laporan_Peserta_${System.currentTimeMillis()}.pdf"
                )
            }
            if (printDirect) {
                ReportExporter.printPdfFile(appContext, file, title)
            } else {
                ReportExporter.shareFile(appContext, file, "application/pdf", "Ekspor Laporan PDF")
            }
        }
    }

    fun exportPaymentReceiptPdf(payment: PaymentEntity, printDirect: Boolean = false) {
        val event = activeEvent.value
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportPaymentReceiptPdf(appContext, payment, event)
            }
            if (printDirect) {
                ReportExporter.printPdfFile(appContext, file, "Kwitansi_${payment.registrationNumber}")
            } else {
                ReportExporter.shareFile(appContext, file, "application/pdf", "Bukti Pembayaran PDF")
            }
        }
    }

    fun exportPaymentsCsv(list: List<PaymentEntity>) {
        viewModelScope.launch {
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportPaymentsCsv(appContext, list)
            }
            ReportExporter.shareFile(appContext, file, "text/csv", "Ekspor Laporan Pembayaran CSV")
        }
    }

    fun exportPaymentsPdf(list: List<PaymentEntity>) {
        val eventName = activeEvent.value?.name ?: "Reuni Alumni"
        viewModelScope.launch {
            val rows = list.map { p ->
                listOf(
                    p.registrationNumber,
                    p.participantName,
                    p.categoryName,
                    "Rp ${p.amount}",
                    runCatching { PaymentMethod.valueOf(p.method).label }.getOrDefault(p.method),
                    runCatching { PaymentStatus.valueOf(p.status).label }.getOrDefault(p.status)
                )
            }
            val file = withContext(Dispatchers.IO) {
                ReportExporter.exportTablePdf(
                    context = appContext,
                    title = "Laporan Pembayaran Reuni",
                    subtitle = eventName,
                    headers = listOf("No. Reg", "Nama", "Kategori", "Nominal", "Metode", "Status"),
                    rows = rows,
                    fileName = "Laporan_Pembayaran_${System.currentTimeMillis()}.pdf"
                )
            }
            ReportExporter.shareFile(appContext, file, "application/pdf", "Ekspor Laporan Pembayaran PDF")
        }
    }

    fun shareFileDirectly(file: File, mime: String, title: String) {
        ReportExporter.shareFile(appContext, file, mime, title)
    }
}
