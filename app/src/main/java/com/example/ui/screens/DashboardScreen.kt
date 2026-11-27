package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.Formatters
import com.example.data.local.AttendanceEntity
import com.example.data.local.EventEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.AttendanceMethod
import com.example.data.model.AttendanceRecordStatus
import com.example.data.model.AttendanceStatus
import com.example.ui.components.*
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.DashboardStats

@Composable
fun DashboardScreen(
    activeEvent: EventEntity?,
    events: List<EventEntity>,
    stats: DashboardStats,
    participants: List<ParticipantEntity>,
    attendanceRecords: List<AttendanceEntity>,
    isOfflineMode: Boolean,
    canManageEvents: Boolean,
    onSwitchEvent: (String) -> Unit,
    onSaveNewEvent: (EventEntity, Boolean) -> Unit,
    onSyncOffline: () -> Unit,
    onOpenBigDisplay: () -> Unit,
    onNavigate: (AppDestination) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var showEventMenu by remember { mutableStateOf(false) }
    var showCreateEventDialog by remember { mutableStateOf(false) }

    val batchChartEntries = remember(participants) {
        participants.groupBy { it.batch }
            .toSortedMap()
            .entries
            .take(6)
            .map { (batch, list) ->
                BarChartEntry(
                    label = batch,
                    total = list.size,
                    highlighted = list.count { it.attendanceStatus == AttendanceStatus.HADIR.name }
                )
            }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Banner & Live Attendance Counter
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = NavyDeep,
                border = BorderStroke(1.5.dp, reunionColors.gold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_reunion_banner),
                        contentDescription = "Banner Acara Reuni",
                        contentScale = ContentScale.Crop,
                        alpha = 0.35f,
                        modifier = Modifier.matchParentSize()
                    )
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = reunionColors.gold.copy(alpha = 0.2f),
                                    border = BorderStroke(1.dp, reunionColors.gold),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { showEventMenu = true }
                                        .testTag("dashboard_event_switcher")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Event,
                                            contentDescription = null,
                                            tint = reunionColors.gold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Ganti Acara (${events.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = reunionColors.gold
                                        )
                                        Icon(
                                            Icons.Filled.ArrowDropDown,
                                            contentDescription = null,
                                            tint = reunionColors.gold
                                        )
                                    }
                                }
                                DropdownMenu(
                                    expanded = showEventMenu,
                                    onDismissRequest = { showEventMenu = false }
                                ) {
                                    events.forEach { ev ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text(ev.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text(
                                                        text = ev.dateText,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                showEventMenu = false
                                                onSwitchEvent(ev.id)
                                            },
                                            leadingIcon = {
                                                if (ev.id == activeEvent?.id) {
                                                    Icon(Icons.Filled.Check, contentDescription = null)
                                                } else {
                                                    Icon(Icons.Filled.EventNote, contentDescription = null)
                                                }
                                            }
                                        )
                                    }
                                    if (canManageEvents) {
                                        HorizontalDivider()
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    "Buat & Simpan Acara Baru",
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            },
                                            onClick = {
                                                showEventMenu = false
                                                showCreateEventDialog = true
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.AddCircleOutline,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        )
                                    }
                                }
                            }

                            if (showCreateEventDialog) {
                                EventFormDialog(
                                    existing = null,
                                    onDismiss = { showCreateEventDialog = false },
                                    onSave = { ev, setActive, _ ->
                                        showCreateEventDialog = false
                                        onSaveNewEvent(ev, setActive)
                                    }
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0xFF168055).copy(alpha = 0.28f),
                                border = BorderStroke(1.dp, Color(0xFF4ADE80))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF4ADE80))
                                    )
                                    Text(
                                        text = "LIVE COUNTER: ${stats.totalPresent}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = WhitePure
                                    )
                                }
                            }
                        }

                        Text(
                            text = activeEvent?.name ?: "Reuni Akbar Alumni",
                            style = MaterialTheme.typography.headlineMedium,
                            color = WhitePure
                        )
                        Text(
                            text = "${activeEvent?.dateText ?: "-"} • ${activeEvent?.timeText ?: "-"} • ${activeEvent?.location ?: "-"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WhitePure.copy(alpha = 0.85f)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onNavigate(AppDestination.SCANNER) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = reunionColors.gold,
                                    contentColor = NavyDeep
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_quick_scan_button")
                            ) {
                                Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Scan QR Hadir")
                            }
                            OutlinedButton(
                                onClick = onOpenBigDisplay,
                                border = BorderStroke(1.dp, reunionColors.gold),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = WhitePure),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dashboard_big_display_button")
                            ) {
                                Icon(Icons.Filled.Tv, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Layar Besar")
                            }
                        }
                    }
                }
            }
        }

        // Offline Sync Banner
        if (isOfflineMode || stats.pendingSyncCount > 0) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = reunionColors.warningContainer,
                    border = BorderStroke(1.dp, reunionColors.warning),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CloudOff, contentDescription = null, tint = reunionColors.warning)
                            Column {
                                Text(
                                    text = if (isOfflineMode) "Mode Absensi Offline Aktif" else "Data Offline Siap Disinkronkan",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${stats.pendingSyncCount} catatan menunggu sinkronisasi",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        TextButton(onClick = onSyncOffline) {
                            Text("Sinkronkan")
                        }
                    }
                }
            }
        }

        // 8 Interactive Stat Cards in responsive 2-column grid
        item {
            SectionHeader(
                title = "Statistik Kehadiran Real-Time",
                subtitle = "Ketuk kartu untuk membuka modul terkait"
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        title = "Total Terdaftar",
                        value = stats.totalRegistered.toString(),
                        subtitle = "Kuota maks ${activeEvent?.maxQuota ?: 0}",
                        icon = Icons.Filled.Groups,
                        accentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        testTag = "stat_total_registered",
                        onClick = { onNavigate(AppDestination.PARTICIPANTS) }
                    )
                    StatMetricCard(
                        title = "Peserta Hadir",
                        value = stats.totalPresent.toString(),
                        subtitle = "${stats.attendancePercent.toInt()}% kehadiran",
                        icon = Icons.Filled.CheckCircle,
                        accentColor = reunionColors.success,
                        modifier = Modifier.weight(1f),
                        testTag = "stat_total_present",
                        onClick = { onNavigate(AppDestination.SCANNER) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        title = "Belum Hadir",
                        value = stats.totalAbsent.toString(),
                        subtitle = "Menunggu kedatangan",
                        icon = Icons.Filled.Schedule,
                        accentColor = reunionColors.warning,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PARTICIPANTS) }
                    )
                    StatMetricCard(
                        title = "Persentase Hadir",
                        value = "${String.format("%.1f", stats.attendancePercent)}%",
                        subtitle = "Real-time update",
                        icon = Icons.Filled.PieChart,
                        accentColor = reunionColors.gold,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.REPORTS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        title = "Peserta VIP",
                        value = stats.totalVip.toString(),
                        subtitle = "Kategori khusus",
                        icon = Icons.Filled.Star,
                        accentColor = reunionColors.gold,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PARTICIPANTS) }
                    )
                    StatMetricCard(
                        title = "Tamu Undangan",
                        value = stats.totalInvitedGuests.toString(),
                        subtitle = "Guru & kehormatan",
                        icon = Icons.Filled.WorkspacePremium,
                        accentColor = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.EVENTS) }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatMetricCard(
                        title = "Sudah Membayar",
                        value = stats.totalPaid.toString(),
                        subtitle = Formatters.rupiah(stats.totalRevenue),
                        icon = Icons.Filled.Payments,
                        accentColor = reunionColors.success,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PAYMENTS) }
                    )
                    StatMetricCard(
                        title = "Belum Lunas",
                        value = stats.totalUnpaid.toString(),
                        subtitle = "${stats.pendingVerificationCount} menunggu verifikasi",
                        icon = Icons.Filled.ReceiptLong,
                        accentColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigate(AppDestination.PAYMENTS) }
                    )
                }
            }
        }

        // Charts Section
        item {
            BoxWithConstraints {
                val isWide = maxWidth >= 680.dp
                if (isWide) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AttendanceChartCard(stats, Modifier.weight(1f))
                        BatchRegistrationChartCard(batchChartEntries, Modifier.weight(1.4f))
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        AttendanceChartCard(stats, Modifier.fillMaxWidth())
                        BatchRegistrationChartCard(batchChartEntries, Modifier.fillMaxWidth())
                    }
                }
            }
        }

        // Recent Attendance Feed
        item {
            SectionHeader(
                title = "Aktivitas Absensi Terbaru",
                subtitle = "Daftar peserta yang baru melakukan check-in",
                trailingContent = {
                    TextButton(onClick = { onNavigate(AppDestination.SCANNER) }) {
                        Text("Lihat Semua")
                    }
                }
            )
        }

        val activeRecent = attendanceRecords.filter { it.status == AttendanceRecordStatus.HADIR.name }.take(6)
        if (activeRecent.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.QrCode2,
                    title = "Belum ada absensi tercatat",
                    subtitle = "Mulai pindai QR Code peserta pada menu Absensi QR."
                )
            }
        } else {
            items(activeRecent, key = { it.id }) { record ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, reunionColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ParticipantAvatar(fullName = record.participantName, photoUri = null, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.participantName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${record.registrationNumber} • Angkatan ${record.batch} • ${record.categoryName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = Formatters.timeOnly(record.checkedInAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = reunionColors.success,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = runCatching { AttendanceMethod.valueOf(record.method).label }.getOrDefault(record.method),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceChartCard(stats: DashboardStats, modifier: Modifier = Modifier) {
    val reunionColors = LocalReunionColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, reunionColors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Grafik Statistik Kehadiran",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth()
            )
            AttendanceDonutChart(
                presentCount = stats.totalPresent,
                absentCount = stats.totalAbsent
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Text(
                    text = "● Hadir: ${stats.totalPresent}",
                    style = MaterialTheme.typography.labelMedium,
                    color = reunionColors.success
                )
                Text(
                    text = "● Belum: ${stats.totalAbsent}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BatchRegistrationChartCard(entries: List<BarChartEntry>, modifier: Modifier = Modifier) {
    val reunionColors = LocalReunionColors.current
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, reunionColors.cardBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Grafik Registrasi & Kehadiran per Angkatan",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Emas: Hadir • Navy Muda: Total Terdaftar",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            BatchBarChart(entries = entries)
        }
    }
}

@Composable
fun BigDisplayScreen(
    activeEvent: EventEntity?,
    stats: DashboardStats,
    recentAttendance: List<AttendanceEntity>,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val reunionColors = LocalReunionColors.current
    val latest = recentAttendance.firstOrNull { it.status == AttendanceRecordStatus.HADIR.name }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(NavyDeep, NavyPrimary, NavyDeep)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "LAYAR SAMBUTAN LANGSUNG",
                        style = MaterialTheme.typography.labelMedium,
                        color = reunionColors.gold
                    )
                    Text(
                        text = activeEvent?.name ?: "Reuni Akbar Alumni",
                        style = MaterialTheme.typography.headlineMedium,
                        color = WhitePure
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_big_display")) {
                    Icon(Icons.Filled.Close, contentDescription = "Tutup Layar Besar", tint = WhitePure)
                }
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = WhitePure.copy(alpha = 0.08f),
                border = BorderStroke(1.5.dp, reunionColors.gold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "SELAMAT DATANG DI REUNI KITA!",
                        style = MaterialTheme.typography.headlineLarge,
                        color = reunionColors.gold,
                        textAlign = TextAlign.Center
                    )
                    if (latest != null) {
                        Text(
                            text = latest.participantName,
                            style = MaterialTheme.typography.displaySmall,
                            color = WhitePure,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Angkatan ${latest.batch} • ${latest.categoryName} • Tiba pukul ${Formatters.timeOnly(latest.checkedInAt)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = WhitePure.copy(alpha = 0.85f),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = "Menunggu kedatangan peserta...",
                            style = MaterialTheme.typography.titleLarge,
                            color = WhitePure.copy(alpha = 0.8f)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Total Kehadiran Saat Ini: ${stats.totalPresent} / ${stats.totalRegistered} Peserta (${stats.attendancePercent.toInt()}%)",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFF4ADE80)
                    )
                }
            }

            Text(
                text = "Peserta Baru Hadir",
                style = MaterialTheme.typography.titleLarge,
                color = WhitePure
            )

            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(recentAttendance.filter { it.status == AttendanceRecordStatus.HADIR.name }.take(8), key = { it.id }) { item ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = WhitePure.copy(alpha = 0.09f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(item.participantName, style = MaterialTheme.typography.titleMedium, color = WhitePure)
                                Text("Angkatan ${item.batch} • ${item.registrationNumber}", style = MaterialTheme.typography.bodySmall, color = WhitePure.copy(alpha = 0.75f))
                            }
                            Text(
                                text = Formatters.timeOnly(item.checkedInAt),
                                style = MaterialTheme.typography.labelLarge,
                                color = reunionColors.gold
                            )
                        }
                    }
                }
            }
        }
    }
}
