package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.*
import com.example.data.model.ThemeMode
import com.example.data.model.UserRole
import com.example.data.repository.CheckInValidationResult
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DashboardStats
import com.example.ui.viewmodel.ReunionViewModel
import kotlinx.coroutines.launch

private data class NavMenuItem(
    val destination: AppDestination,
    val label: String,
    val icon: ImageVector,
    val badgeCount: Int = 0
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReunionAppScaffold(
    viewModel: ReunionViewModel,
    currentUser: UserEntity,
    currentDestination: AppDestination,
    settings: AppSettingsEntity?,
    activeEvent: EventEntity?,
    events: List<EventEntity>,
    stats: DashboardStats,
    participants: List<ParticipantEntity>,
    attendanceRecords: List<AttendanceEntity>,
    payments: List<PaymentEntity>,
    categories: List<CategoryEntity>,
    schedules: List<EventScheduleEntity>,
    users: List<UserEntity>,
    notifications: List<NotificationEntity>,
    activityLogs: List<ActivityLogEntity>,
    selectedCardParticipant: ParticipantEntity?,
    unreadNotificationCount: Int,
    checkInValidation: CheckInValidationResult?,
    snackbarHostState: SnackbarHostState
) {
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val userRole = remember(currentUser.role) {
        runCatching { UserRole.valueOf(currentUser.role) }.getOrDefault(UserRole.PESERTA)
    }
    val homeDestination = remember(userRole) {
        when (userRole) {
            UserRole.PESERTA -> AppDestination.DIGITAL_CARD
            UserRole.PETUGAS_REGISTRASI -> AppDestination.SCANNER
            else -> AppDestination.DASHBOARD
        }
    }

    BackHandler(enabled = currentDestination != homeDestination) {
        viewModel.navigateTo(homeDestination)
    }

    val menuItems = remember(userRole, unreadNotificationCount) {
        buildList {
            if (userRole.canViewDashboard()) {
                add(NavMenuItem(AppDestination.DASHBOARD, "Dashboard", Icons.Filled.Dashboard))
            }
            if (userRole.canScanAttendance()) {
                add(NavMenuItem(AppDestination.SCANNER, "Absensi QR", Icons.Filled.QrCodeScanner))
            }
            if (userRole.canManageParticipants() || userRole == UserRole.PETUGAS_REGISTRASI) {
                add(NavMenuItem(AppDestination.PARTICIPANTS, "Data Peserta", Icons.Filled.Groups))
            }
            add(NavMenuItem(AppDestination.DIGITAL_CARD, "Kartu Digital", Icons.Filled.Badge))
            if (userRole.canVerifyPayments() || userRole == UserRole.PESERTA) {
                add(NavMenuItem(AppDestination.PAYMENTS, "Pembayaran", Icons.Filled.Payments))
            }
            add(NavMenuItem(AppDestination.EVENTS, "Acara & Jadwal", Icons.Filled.Event))
            add(NavMenuItem(AppDestination.NOTIFICATIONS, "Notifikasi", Icons.Filled.Notifications, unreadNotificationCount))
            if (userRole.canViewReports()) {
                add(NavMenuItem(AppDestination.REPORTS, "Laporan", Icons.Filled.Assessment))
            }
            add(NavMenuItem(AppDestination.SETTINGS, "Pengaturan", Icons.Filled.Settings))
        }
    }

    var showSidebarChangePassword by remember { mutableStateOf(false) }

    val bottomNavItems = remember(menuItems) { menuItems.take(4) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            ModalDrawerSheet(
                modifier = Modifier.width(292.dp)
            ) {
                SidebarDrawerContent(
                    appName = settings?.appName ?: "Reunion Attend",
                    currentUser = currentUser,
                    userRole = userRole,
                    menuItems = menuItems,
                    currentDestination = currentDestination,
                    onSelectDestination = { dest ->
                        viewModel.navigateTo(dest)
                        if (!isExpandedScreen) {
                            scope.launch { drawerState.close() }
                        }
                    },
                    onOpenChangePassword = {
                        if (!isExpandedScreen) {
                            scope.launch { drawerState.close() }
                        }
                        showSidebarChangePassword = true
                    },
                    onLogout = { viewModel.logout() }
                )
            }
        }

        val mainScaffold: @Composable () -> Unit = {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text(
                                    text = currentDestination.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeEvent?.name ?: (settings?.appName ?: "Reunion Attend"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        navigationIcon = {
                            if (!isExpandedScreen) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("sidebar_menu_button")
                                ) {
                                    Icon(Icons.Filled.Menu, contentDescription = "Buka Menu Sidebar")
                                }
                            }
                        },
                        actions = {
                            val currentThemeMode = remember(settings?.themeMode) {
                                settings?.themeMode?.let {
                                    runCatching { ThemeMode.valueOf(it) }.getOrNull()
                                } ?: ThemeMode.SYSTEM
                            }
                            IconButton(
                                onClick = { viewModel.cycleThemeMode() },
                                modifier = Modifier.testTag("topbar_theme_toggle")
                            ) {
                                Icon(
                                    imageVector = when (currentThemeMode) {
                                        ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                                        ThemeMode.DARK -> Icons.Filled.DarkMode
                                    },
                                    contentDescription = "Mode Tema: ${currentThemeMode.label}"
                                )
                            }
                            BadgedBox(
                                badge = {
                                    if (unreadNotificationCount > 0) {
                                        Badge { Text(unreadNotificationCount.toString()) }
                                    }
                                }
                            ) {
                                IconButton(
                                    onClick = { viewModel.navigateTo(AppDestination.NOTIFICATIONS) },
                                    modifier = Modifier.testTag("topbar_notifications_button")
                                ) {
                                    Icon(Icons.Filled.Notifications, contentDescription = "Notifikasi")
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isExpandedScreen) {
                        NavigationBar {
                            bottomNavItems.forEach { item ->
                                NavigationBarItem(
                                    selected = currentDestination == item.destination,
                                    onClick = { viewModel.navigateTo(item.destination) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("bottom_nav_${item.destination.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Crossfade(targetState = currentDestination, label = "screen_crossfade") { dest ->
                        when (dest) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                activeEvent = activeEvent,
                                events = events,
                                stats = stats,
                                participants = participants,
                                attendanceRecords = attendanceRecords,
                                isOfflineMode = settings?.offlineModeEnabled == true,
                                canManageEvents = userRole.canManageEvents(),
                                onSwitchEvent = { viewModel.switchActiveEvent(it) },
                                onSaveNewEvent = { ev, setActive -> viewModel.saveEvent(ev, setActive) },
                                onSyncOffline = { viewModel.syncOfflineData() },
                                onOpenBigDisplay = { viewModel.setBigDisplayOpen(true) },
                                onNavigate = { viewModel.navigateTo(it) }
                            )

                            AppDestination.SCANNER -> AttendanceScannerScreen(
                                participants = participants,
                                attendanceRecords = attendanceRecords,
                                userRole = userRole,
                                isOfflineMode = settings?.offlineModeEnabled == true,
                                validationResult = checkInValidation,
                                welcomeCelebration = viewModel.welcomeCelebration.collectAsState().value,
                                onToggleOfflineMode = { viewModel.toggleOfflineMode(it) },
                                onValidateQrToken = { viewModel.validateQrCode(it) },
                                onDecodeQrImageUri = { viewModel.decodeQrFromImageUri(it) },
                                onDismissValidation = { viewModel.dismissCheckInValidation() },
                                onConfirmCheckIn = { p, method -> viewModel.confirmParticipantCheckIn(p, method) },
                                onDismissCelebration = { viewModel.dismissWelcomeCelebration() },
                                onCancelAttendance = { rec, reason -> viewModel.cancelAttendance(rec, reason) }
                            )

                            AppDestination.PARTICIPANTS -> ParticipantsScreen(
                                participants = participants,
                                categories = categories,
                                userRole = userRole,
                                onAddParticipant = { name, batch, grad, major, wa, email, addr, job, cat, photo ->
                                    viewModel.submitOnlineRegistration(
                                        name, batch, grad, major, wa, email, addr, job, cat, true, photo
                                    )
                                },
                                onUpdateParticipant = { viewModel.saveParticipant(it) },
                                onDeleteParticipant = { viewModel.deleteParticipant(it) },
                                onOpenCard = { viewModel.openDigitalCardFor(it) },
                                onImportCsv = { viewModel.importCsvFromUri(it) },
                                onExportCsv = { viewModel.exportParticipantsCsv(it) },
                                onExportPdf = { list, print -> viewModel.exportParticipantsPdf(list, "Daftar Peserta Reuni", print) },
                                onBulkPrintCards = { list, print -> viewModel.exportBulkCardsPdf(list, print) }
                            )

                            AppDestination.DIGITAL_CARD -> DigitalCardScreen(
                                participant = selectedCardParticipant,
                                allParticipants = participants,
                                activeEvent = activeEvent,
                                userRole = userRole,
                                onSelectParticipant = { viewModel.openDigitalCardFor(it) },
                                onExportPng = { viewModel.exportAndShareCardPng(it, share = true) },
                                onExportPdf = { viewModel.exportAndShareCardPdf(it, printDirect = false) },
                                onPrintCard = { viewModel.exportAndShareCardPdf(it, printDirect = true) },
                                onSendWhatsApp = { viewModel.exportAndShareCardPng(it, share = false, viaWhatsApp = true) }
                            )

                            AppDestination.PAYMENTS -> PaymentsScreen(
                                payments = if (userRole == UserRole.PESERTA) {
                                    payments.filter { it.participantId == currentUser.linkedParticipantId }
                                } else payments,
                                participants = if (userRole == UserRole.PESERTA) {
                                    participants.filter { it.id == currentUser.linkedParticipantId }
                                } else participants,
                                categories = categories,
                                userRole = userRole,
                                onRecordPayment = { p, amt, method, proof, notes, approve ->
                                    viewModel.submitPayment(p, amt, method, proof, notes, approve)
                                },
                                onVerifyPayment = { pay, approved, notes ->
                                    viewModel.verifyPayment(pay, approved, notes)
                                },
                                onPrintReceipt = { pay, print -> viewModel.exportPaymentReceiptPdf(pay, print) },
                                onExportCsv = { viewModel.exportPaymentsCsv(it) },
                                onExportPdf = { viewModel.exportPaymentsPdf(it) }
                            )

                            AppDestination.EVENTS -> EventsAndScheduleScreen(
                                activeEvent = activeEvent,
                                events = events,
                                schedules = schedules,
                                participants = participants,
                                userRole = userRole,
                                onSwitchEvent = { viewModel.switchActiveEvent(it) },
                                onSaveEvent = { ev, active, copyFromId ->
                                    viewModel.saveEvent(ev, active, copyFromId)
                                },
                                onDeleteEvent = { viewModel.deleteEvent(it) },
                                onSaveSchedule = { viewModel.saveSchedule(it) },
                                onDeleteSchedule = { viewModel.deleteSchedule(it) },
                                onSendAnnouncement = { title, msg -> viewModel.sendAnnouncement(title, msg) }
                            )

                            AppDestination.NOTIFICATIONS -> NotificationsScreen(
                                notifications = notifications,
                                participants = participants,
                                activeEvent = activeEvent,
                                userRole = userRole,
                                onMarkRead = { viewModel.markNotificationRead(it) },
                                onMarkAllRead = { viewModel.markAllNotificationsRead() }
                            )

                            AppDestination.REPORTS -> ReportsScreen(
                                activeEvent = activeEvent,
                                stats = stats,
                                participants = participants,
                                attendanceRecords = attendanceRecords,
                                payments = payments,
                                onExportParticipantsCsv = { viewModel.exportParticipantsCsv(it) },
                                onExportParticipantsPdf = { list, title, print -> viewModel.exportParticipantsPdf(list, title, print) },
                                onExportPaymentsCsv = { viewModel.exportPaymentsCsv(it) },
                                onExportPaymentsPdf = { viewModel.exportPaymentsPdf(it) }
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                settings = settings,
                                activeEvent = activeEvent,
                                categories = categories,
                                users = users,
                                activityLogs = activityLogs,
                                currentUser = currentUser,
                                userRole = userRole,
                                onUpdateSettings = { viewModel.updateAppSettings(it) },
                                onSetThemeMode = { viewModel.setThemeMode(it) },
                                onToggleDynamicColor = { viewModel.toggleDynamicColor(it) },
                                onSaveCategory = { viewModel.saveCategory(it) },
                                onDeleteCategory = { viewModel.deleteCategory(it) },
                                onSaveUser = { id, name, email, pwd, role, active ->
                                    viewModel.saveUser(id, name, email, pwd, role, active)
                                },
                                onDeleteUser = { viewModel.deleteUser(it) },
                                onChangePassword = { newP -> viewModel.changePassword(newP) },
                                onBuildBackupJson = { viewModel.buildBackupJson() },
                                onRestoreBackupUri = { viewModel.restoreBackupFromUri(it) },
                                onShowMessage = { viewModel.showMessage(it) }
                            )
                        }
                    }
                }
            }
        }

        if (isExpandedScreen) {
            PermanentNavigationDrawer(
                drawerContent = drawerContent,
                content = mainScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = drawerContent,
                content = mainScaffold
            )
        }
    }

    if (showSidebarChangePassword) {
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var showPwd by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showSidebarChangePassword = false },
            title = { Text("Ubah Kata Sandi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Atur kata sandi baru sesuka Anda untuk akun ${currentUser.email}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it; errorMsg = null },
                        label = { Text("Kata Sandi Baru") },
                        visualTransformation = if (showPwd) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; errorMsg = null },
                        label = { Text("Ulangi Kata Sandi Baru") },
                        visualTransformation = if (showPwd) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = showPwd, onCheckedChange = { showPwd = it })
                        Text("Tampilkan kata sandi", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        newPwd.isBlank() -> errorMsg = "Kata sandi baru tidak boleh kosong."
                        newPwd != confirmPwd -> errorMsg = "Konfirmasi kata sandi tidak cocok."
                        else -> {
                            showSidebarChangePassword = false
                            viewModel.changePassword(newPwd)
                        }
                    }
                }) { Text("Simpan Sandi") }
            },
            dismissButton = {
                TextButton(onClick = { showSidebarChangePassword = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun SidebarDrawerContent(
    appName: String,
    currentUser: UserEntity,
    userRole: UserRole,
    menuItems: List<NavMenuItem>,
    currentDestination: AppDestination,
    onSelectDestination: (AppDestination) -> Unit,
    onOpenChangePassword: () -> Unit,
    onLogout: () -> Unit
) {
    val reunionColors = LocalReunionColors.current
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavyDeep)
                .statusBarsPadding()
                .padding(20.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_crest),
                        contentDescription = null,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                    )
                    Column {
                        Text(
                            text = appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = WhitePure
                        )
                        Text(
                            text = "Reunion Attendance System",
                            style = MaterialTheme.typography.bodySmall,
                            color = reunionColors.gold
                        )
                    }
                }
                HorizontalDivider(color = WhitePure.copy(alpha = 0.15f))
                Text(
                    text = currentUser.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    color = WhitePure,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                StatusPill(
                    text = userRole.badge,
                    containerColor = reunionColors.gold,
                    contentColor = NavyDeep
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        menuItems.forEach { item ->
            NavigationDrawerItem(
                label = {
                    Text(item.label, fontWeight = FontWeight.Medium)
                },
                selected = currentDestination == item.destination,
                onClick = { onSelectDestination(item.destination) },
                icon = { Icon(item.icon, contentDescription = null) },
                badge = {
                    if (item.badgeCount > 0) {
                        Badge { Text(item.badgeCount.toString()) }
                    }
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("sidebar_${item.destination.name.lowercase()}")
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(8.dp))

        NavigationDrawerItem(
            label = { Text("Ubah Kata Sandi") },
            selected = false,
            onClick = onOpenChangePassword,
            icon = { Icon(Icons.Filled.Key, contentDescription = "Ubah Kata Sandi") },
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("sidebar_change_password_button")
        )

        NavigationDrawerItem(
            label = { Text("Keluar Akun", color = MaterialTheme.colorScheme.error) },
            selected = false,
            onClick = onLogout,
            icon = {
                Icon(
                    Icons.AutoMirrored.Filled.Logout,
                    contentDescription = "Keluar",
                    tint = MaterialTheme.colorScheme.error
                )
            },
            modifier = Modifier
                .padding(NavigationDrawerItemDefaults.ItemPadding)
                .testTag("sidebar_logout_button")
        )
        Spacer(Modifier.height(16.dp))
    }
}
