package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.export.Formatters
import com.example.data.export.ReportExporter
import com.example.data.local.*
import com.example.data.model.*
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.DashboardStats

@Composable
fun NotificationsScreen(
    notifications: List<NotificationEntity>,
    participants: List<ParticipantEntity>,
    activeEvent: EventEntity?,
    userRole: UserRole,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: () -> Unit
) {
    val context = LocalContext.current
    val reunionColors = LocalReunionColors.current
    val visibleNotifications = remember(notifications, userRole) {
        if (userRole == UserRole.PESERTA) {
            notifications.filter { it.targetRole == "ALL" || it.targetRole == "PESERTA" }
        } else {
            notifications
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            SectionHeader(
                title = "Pusat Notifikasi",
                subtitle = "${visibleNotifications.count { !it.isRead }} belum dibaca",
                trailingContent = {
                    TextButton(onClick = onMarkAllRead) {
                        Text("Tandai Semua Dibaca")
                    }
                }
            )
        }

        if (userRole.canManageParticipants() && participants.isNotEmpty()) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = reunionColors.goldContainer,
                    border = BorderStroke(1.dp, reunionColors.gold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Kirim Pengingat Acara via WhatsApp / Email",
                            style = MaterialTheme.typography.titleSmall,
                            color = reunionColors.onGoldContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val sampleTarget = participants.firstOrNull { it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name }
                                ?: participants.first()
                            OutlinedButton(
                                onClick = {
                                    ReportExporter.openWhatsAppWithCard(context, sampleTarget, activeEvent, null)
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pengingat WA")
                            }
                            Button(
                                onClick = {
                                    ReportExporter.sendEmailIntent(
                                        context = context,
                                        email = sampleTarget.email,
                                        subject = "Pengingat ${activeEvent?.name ?: "Reuni Alumni"}",
                                        body = "Halo ${sampleTarget.fullName}, jangan lupa hadir pada ${activeEvent?.dateText} di ${activeEvent?.location}. Nomor registrasi Anda: ${sampleTarget.registrationNumber}."
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kirim Email")
                            }
                        }
                    }
                }
            }
        }

        if (visibleNotifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.NotificationsNone,
                    title = "Belum ada notifikasi",
                    subtitle = "Informasi pendaftaran, pembayaran, dan pengingat acara akan tampil di sini."
                )
            }
        } else {
            items(visibleNotifications, key = { it.id }) { notif ->
                val typeLabel = runCatching { NotificationType.valueOf(notif.type).label }.getOrDefault(notif.type)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (notif.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, if (notif.isRead) reunionColors.cardBorder else reunionColors.gold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onMarkRead(notif.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = typeLabel,
                                containerColor = NavyDeep,
                                contentColor = reunionColors.gold
                            )
                            Text(
                                text = Formatters.dateTime(notif.createdAt),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = notif.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (notif.isRead) FontWeight.Medium else FontWeight.Bold
                        )
                        Text(
                            text = notif.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

enum class ReportType(val label: String) {
    ALL_PARTICIPANTS("Seluruh Peserta"),
    PRESENT("Peserta Hadir"),
    ABSENT("Peserta Tidak Hadir"),
    BY_BATCH("Per Angkatan"),
    BY_CATEGORY("Per Kategori"),
    PAYMENTS("Laporan Pembayaran"),
    ARRIVAL_TIMES("Waktu Kedatangan"),
    ATTENDANCE_STATS("Persentase Kehadiran")
}

@Composable
fun ReportsScreen(
    activeEvent: EventEntity?,
    stats: DashboardStats,
    participants: List<ParticipantEntity>,
    attendanceRecords: List<AttendanceEntity>,
    payments: List<PaymentEntity>,
    onExportParticipantsCsv: (List<ParticipantEntity>) -> Unit,
    onExportParticipantsPdf: (List<ParticipantEntity>, String, Boolean) -> Unit,
    onExportPaymentsCsv: (List<PaymentEntity>) -> Unit,
    onExportPaymentsPdf: (List<PaymentEntity>) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var selectedType by remember { mutableStateOf(ReportType.ALL_PARTICIPANTS) }
    var batchFilter by remember { mutableStateOf("Semua") }

    val batches = remember(participants) {
        listOf("Semua") + participants.map { it.batch }.distinct().sorted()
    }

    val scopedParticipants = remember(participants, batchFilter) {
        if (batchFilter == "Semua") participants else participants.filter { it.batch == batchFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Laporan & Analisis Reuni",
                subtitle = activeEvent?.name ?: ""
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ReportType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter Angkatan:", style = MaterialTheme.typography.labelMedium)
                batches.forEach { b ->
                    FilterChip(
                        selected = batchFilter == b,
                        onClick = { batchFilter = b },
                        label = { Text(b) }
                    )
                }
            }
        }

        // Export action buttons
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = NavyDeep,
                border = BorderStroke(1.dp, reunionColors.gold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Ekspor ${selectedType.label}",
                        style = MaterialTheme.typography.titleMedium,
                        color = WhitePure
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                when (selectedType) {
                                    ReportType.PAYMENTS -> onExportPaymentsCsv(payments)
                                    ReportType.PRESENT -> onExportParticipantsCsv(scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.HADIR.name })
                                    ReportType.ABSENT -> onExportParticipantsCsv(scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name })
                                    else -> onExportParticipantsCsv(scopedParticipants)
                                }
                            },
                            border = BorderStroke(1.dp, reunionColors.gold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WhitePure),
                            modifier = Modifier.weight(1f).testTag("report_export_csv_button")
                        ) {
                            Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Excel / CSV")
                        }
                        Button(
                            onClick = {
                                when (selectedType) {
                                    ReportType.PAYMENTS -> onExportPaymentsPdf(payments)
                                    ReportType.PRESENT -> onExportParticipantsPdf(scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.HADIR.name }, "Laporan Peserta Hadir", false)
                                    ReportType.ABSENT -> onExportParticipantsPdf(scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name }, "Laporan Peserta Tidak Hadir", false)
                                    else -> onExportParticipantsPdf(scopedParticipants, "Laporan ${selectedType.label}", false)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = reunionColors.gold, contentColor = NavyDeep),
                            modifier = Modifier.weight(1f).testTag("report_export_pdf_button")
                        ) {
                            Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val target = when (selectedType) {
                                    ReportType.PRESENT -> scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.HADIR.name }
                                    ReportType.ABSENT -> scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name }
                                    else -> scopedParticipants
                                }
                                onExportParticipantsPdf(target, "Cetak ${selectedType.label}", true)
                            },
                            border = BorderStroke(1.dp, reunionColors.gold),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = WhitePure),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Cetak")
                        }
                    }
                }
            }
        }

        // Report preview rows
        when (selectedType) {
            ReportType.ALL_PARTICIPANTS, ReportType.PRESENT, ReportType.ABSENT -> {
                val list = when (selectedType) {
                    ReportType.PRESENT -> scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.HADIR.name }
                    ReportType.ABSENT -> scopedParticipants.filter { it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name }
                    else -> scopedParticipants
                }
                items(list, key = { it.id }) { p ->
                    ReportRowCard(
                        title = "${p.fullName} (${p.registrationNumber})",
                        subtitle = "Angkatan ${p.batch} • ${p.categoryName}",
                        trailing = AttendanceStatus.valueOf(p.attendanceStatus).label
                    )
                }
            }

            ReportType.BY_BATCH -> {
                val grouped = scopedParticipants.groupBy { it.batch }.toSortedMap().entries.toList()
                items(grouped, key = { it.key }) { (batch, list) ->
                    val hadir = list.count { it.attendanceStatus == AttendanceStatus.HADIR.name }
                    val pct = if (list.isNotEmpty()) (hadir * 100) / list.size else 0
                    ReportRowCard(
                        title = "Angkatan $batch",
                        subtitle = "$hadir hadir dari ${list.size} terdaftar",
                        trailing = "$pct%"
                    )
                }
            }

            ReportType.BY_CATEGORY -> {
                val grouped = scopedParticipants.groupBy { it.categoryName }.entries.toList()
                items(grouped, key = { it.key }) { (cat, list) ->
                    val hadir = list.count { it.attendanceStatus == AttendanceStatus.HADIR.name }
                    ReportRowCard(
                        title = "Kategori $cat",
                        subtitle = "$hadir hadir dari ${list.size} peserta",
                        trailing = "${list.count { it.paymentStatus == PaymentStatus.LUNAS.name }} Lunas"
                    )
                }
            }

            ReportType.PAYMENTS -> {
                items(payments, key = { it.id }) { pay ->
                    val st = runCatching { PaymentStatus.valueOf(pay.status).label }.getOrDefault(pay.status)
                    ReportRowCard(
                        title = "${pay.participantName} (${pay.registrationNumber})",
                        subtitle = "${pay.categoryName} • ${Formatters.dateTime(pay.createdAt)}",
                        trailing = "${Formatters.rupiah(pay.amount)} ($st)"
                    )
                }
            }

            ReportType.ARRIVAL_TIMES -> {
                val activeAtt = attendanceRecords.filter { it.status == AttendanceRecordStatus.HADIR.name }
                items(activeAtt, key = { it.id }) { att ->
                    ReportRowCard(
                        title = att.participantName,
                        subtitle = "Angkatan ${att.batch} • Petugas: ${att.checkedInByName}",
                        trailing = Formatters.timeOnly(att.checkedInAt)
                    )
                }
            }

            ReportType.ATTENDANCE_STATS -> {
                item {
                    ReportRowCard(
                        title = "Total Kehadiran Keseluruhan",
                        subtitle = "${stats.totalPresent} Hadir • ${stats.totalAbsent} Belum Hadir • ${stats.totalRegistered} Terdaftar",
                        trailing = "${String.format("%.1f", stats.attendancePercent)}%"
                    )
                }
                item {
                    ReportRowCard(
                        title = "Total Pemasukan Terverifikasi",
                        subtitle = "${stats.totalPaid} peserta lunas • ${stats.totalUnpaid} belum lunas",
                        trailing = Formatters.rupiah(stats.totalRevenue)
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportRowCard(
    title: String,
    subtitle: String,
    trailing: String
) {
    val reunionColors = LocalReunionColors.current
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, reunionColors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = reunionColors.gold)
        }
    }
}
