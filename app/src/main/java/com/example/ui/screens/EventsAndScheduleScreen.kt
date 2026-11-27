package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.Formatters
import com.example.data.local.EventEntity
import com.example.data.local.EventScheduleEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.UserRole
import com.example.ui.components.AttendanceStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QrCodeImage
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.WhitePure
import java.util.UUID

@Composable
fun EventsAndScheduleScreen(
    activeEvent: EventEntity?,
    events: List<EventEntity>,
    schedules: List<EventScheduleEntity>,
    participants: List<ParticipantEntity>,
    userRole: UserRole,
    onSwitchEvent: (String) -> Unit,
    onSaveEvent: (EventEntity, Boolean, String?) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveSchedule: (EventScheduleEntity) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onSendAnnouncement: (String, String) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var editingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var copySourceEvent by remember { mutableStateOf<EventEntity?>(null) }
    var showNewEventDialog by remember { mutableStateOf(false) }
    var deletingEvent by remember { mutableStateOf<EventEntity?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<EventScheduleEntity?>(null) }
    var showAnnouncementDialog by remember { mutableStateOf(false) }

    val invitedGuests = remember(participants) {
        participants.filter { it.categoryName.contains("Tamu", ignoreCase = true) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Column(modifier = Modifier.padding(16.dp, 10.dp)) {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Info Acara", "Rundown", "Tamu Undangan").forEachIndexed { idx, title ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3)
                        ) {
                            Text(title, maxLines = 1)
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (activeEvent != null) {
                    item {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = NavyDeep,
                            border = BorderStroke(1.5.dp, reunionColors.gold),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Image(
                                    painter = painterResource(id = R.drawable.img_reunion_banner),
                                    contentDescription = "Banner Acara",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                )
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "ACARA AKTIF",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = reunionColors.gold
                                    )
                                    Text(
                                        text = activeEvent.name,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = WhitePure
                                    )
                                    Text(
                                        text = "Tema: \"${activeEvent.theme}\"",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = reunionColors.gold
                                    )
                                    Text(
                                        text = "📅 ${activeEvent.dateText} • ⏰ ${activeEvent.timeText}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WhitePure
                                    )
                                    Text(
                                        text = "📍 ${activeEvent.location}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WhitePure
                                    )
                                    Text(
                                        text = "Batas Daftar: ${activeEvent.registrationDeadline} • Kuota: ${participants.size}/${activeEvent.maxQuota}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WhitePure.copy(alpha = 0.85f)
                                    )
                                    Text(
                                        text = activeEvent.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WhitePure.copy(alpha = 0.8f)
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        QrCodeImage(token = activeEvent.eventQrToken, size = 86.dp)
                                        Column(
                                            modifier = Modifier.weight(1f).padding(start = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                "QR Identitas Acara",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = WhitePure
                                            )
                                            if (userRole.canManageEvents()) {
                                                Button(
                                                    onClick = { editingEvent = activeEvent },
                                                    colors = ButtonDefaults.buttonColors(
                                                        containerColor = reunionColors.gold,
                                                        contentColor = NavyDeep
                                                    ),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Edit Acara")
                                                }
                                                OutlinedButton(
                                                    onClick = { showAnnouncementDialog = true },
                                                    border = BorderStroke(1.dp, reunionColors.gold),
                                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = WhitePure),
                                                    modifier = Modifier.fillMaxWidth()
                                                ) {
                                                    Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Kirim Pengumuman")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Daftar Acara Tersimpan (${events.size})",
                        subtitle = "Buat, simpan untuk waktu berikutnya, atau aktifkan acara",
                        trailingContent = {
                            if (userRole.canManageEvents()) {
                                FilledTonalButton(
                                    onClick = {
                                        copySourceEvent = null
                                        editingEvent = null
                                        showNewEventDialog = true
                                    },
                                    modifier = Modifier.testTag("create_new_event_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Acara Baru")
                                }
                            }
                        }
                    )
                }

                items(events, key = { it.id }) { ev ->
                    val isSelected = ev.id == activeEvent?.id
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            if (isSelected) 2.dp else 1.dp,
                            if (isSelected) reunionColors.gold else reunionColors.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                StatusPill(
                                    text = if (isSelected) "SEDANG AKTIF" else "TERSIMPAN (BERIKUTNYA)",
                                    containerColor = if (isSelected) reunionColors.goldContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = if (isSelected) reunionColors.onGoldContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (userRole.canManageEvents()) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                        IconButton(onClick = {
                                            copySourceEvent = null
                                            editingEvent = ev
                                        }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit Acara")
                                        }
                                        IconButton(onClick = {
                                            editingEvent = null
                                            copySourceEvent = ev
                                            showNewEventDialog = true
                                        }) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = "Salin untuk Acara Berikutnya")
                                        }
                                        if (!isSelected) {
                                            IconButton(onClick = { deletingEvent = ev }) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Hapus Acara",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Text(ev.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "📅 ${ev.dateText} • ⏰ ${ev.timeText}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "📍 ${ev.location.ifBlank { "-" }} • Kuota ${ev.maxQuota} peserta",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!isSelected) {
                                OutlinedButton(
                                    onClick = { onSwitchEvent(ev.id) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Aktifkan Acara Ini")
                                }
                            }
                        }
                    }
                }
            }

            1 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Rundown Kegiatan",
                        subtitle = activeEvent?.name ?: "",
                        trailingContent = {
                            if (userRole.canManageEvents()) {
                                Button(
                                    onClick = {
                                        editingSchedule = null
                                        showScheduleDialog = true
                                    },
                                    modifier = Modifier.testTag("add_schedule_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Tambah")
                                }
                            }
                        }
                    )
                }

                if (schedules.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.Schedule,
                            title = "Rundown belum tersedia",
                            subtitle = "Tambahkan susunan acara agar peserta dapat melihat jadwal kegiatan."
                        )
                    }
                } else {
                    items(schedules, key = { it.id }) { sch ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, reunionColors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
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
                                    Text(
                                        text = sch.timeSlot,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = reunionColors.gold
                                    )
                                    if (userRole.canManageEvents()) {
                                        Row {
                                            IconButton(onClick = {
                                                editingSchedule = sch
                                                showScheduleDialog = true
                                            }) {
                                                Icon(Icons.Filled.Edit, contentDescription = "Edit Jadwal")
                                            }
                                            IconButton(onClick = { onDeleteSchedule(sch.id) }) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Hapus Jadwal",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                                Text(sch.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "PJ/Pengisi: ${sch.speakerOrPic} • Lokasi: ${sch.locationDetail}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (sch.description.isNotBlank()) {
                                    Text(sch.description, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }

            2 -> LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        title = "Daftar Tamu Undangan",
                        subtitle = "${invitedGuests.size} tamu kehormatan & guru terdaftar"
                    )
                }
                if (invitedGuests.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.WorkspacePremium,
                            title = "Belum ada tamu undangan",
                            subtitle = "Peserta dengan kategori Tamu Undangan akan muncul di sini."
                        )
                    }
                } else {
                    items(invitedGuests, key = { it.id }) { guest ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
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
                                    Text(guest.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${guest.organizationOrJob.ifBlank { guest.classOrMajor }} • ${guest.registrationNumber}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AttendanceStatusPill(guest.attendanceStatus)
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingEvent != null || showNewEventDialog) {
        EventFormDialog(
            existing = editingEvent,
            copyFromEvent = copySourceEvent,
            onDismiss = {
                editingEvent = null
                copySourceEvent = null
                showNewEventDialog = false
            },
            onSave = { ev, setActive, copyFromId ->
                editingEvent = null
                copySourceEvent = null
                showNewEventDialog = false
                onSaveEvent(ev, setActive, copyFromId)
            }
        )
    }

    deletingEvent?.let { evToDelete ->
        AlertDialog(
            onDismissRequest = { deletingEvent = null },
            title = { Text("Hapus Acara Tersimpan?") },
            text = {
                Text("Acara '${evToDelete.name}' beserta jadwal & data terkait di dalamnya akan dihapus permanen.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        deletingEvent = null
                        onDeleteEvent(evToDelete.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deletingEvent = null }) { Text("Batal") }
            }
        )
    }

    if (showScheduleDialog && activeEvent != null) {
        ScheduleFormDialog(
            eventId = activeEvent.id,
            existing = editingSchedule,
            nextOrder = schedules.size + 1,
            onDismiss = { showScheduleDialog = false },
            onSave = {
                showScheduleDialog = false
                onSaveSchedule(it)
            }
        )
    }

    if (showAnnouncementDialog) {
        var title by remember { mutableStateOf("") }
        var message by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAnnouncementDialog = false },
            title = { Text("Kirim Pengumuman Acara") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Judul Pengumuman") }, singleLine = true)
                    OutlinedTextField(value = message, onValueChange = { message = it }, label = { Text("Isi Pengumuman") }, minLines = 3)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showAnnouncementDialog = false
                    onSendAnnouncement(title, message)
                }) { Text("Kirim") }
            },
            dismissButton = {
                TextButton(onClick = { showAnnouncementDialog = false }) { Text("Batal") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EventFormDialog(
    existing: EventEntity?,
    copyFromEvent: EventEntity? = null,
    onDismiss: () -> Unit,
    onSave: (EventEntity, Boolean, String?) -> Unit
) {
    var name by remember {
        mutableStateOf(
            existing?.name ?: copyFromEvent?.let { "${it.name} (Edisi Berikutnya)" } ?: ""
        )
    }
    var theme by remember { mutableStateOf(existing?.theme ?: copyFromEvent?.theme ?: "") }
    var date by remember { mutableStateOf(existing?.dateText ?: copyFromEvent?.dateText ?: "20 Desember 2027") }
    var time by remember { mutableStateOf(existing?.timeText ?: copyFromEvent?.timeText ?: "09:00 - 17:00 WIB") }
    var location by remember { mutableStateOf(existing?.location ?: copyFromEvent?.location ?: "") }
    var deadline by remember { mutableStateOf(existing?.registrationDeadline ?: copyFromEvent?.registrationDeadline ?: "15 Desember 2027") }
    var quota by remember { mutableStateOf((existing?.maxQuota ?: copyFromEvent?.maxQuota ?: 300).toString()) }
    var desc by remember { mutableStateOf(existing?.description ?: copyFromEvent?.description ?: "") }
    var setActive by remember { mutableStateOf(false) }
    var copyCategoriesAndSchedules by remember { mutableStateOf(copyFromEvent != null) }

    var showEventDatePicker by remember { mutableStateOf(false) }
    var showDeadlineDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when {
                    existing != null -> "Edit Detail Acara"
                    copyFromEvent != null -> "Salin untuk Acara Berikutnya"
                    else -> "Buat & Simpan Acara Baru"
                }
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Acara *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("event_name_input")
                )
                OutlinedTextField(
                    value = theme,
                    onValueChange = { theme = it },
                    label = { Text("Tema Reuni") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { date = it },
                    label = { Text("Tanggal Acara") },
                    trailingIcon = {
                        IconButton(onClick = { showEventDatePicker = true }) {
                            Icon(Icons.Filled.CalendarMonth, contentDescription = "Pilih Tanggal Acara")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Waktu Acara") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi Acara") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = deadline,
                    onValueChange = { deadline = it },
                    label = { Text("Batas Pendaftaran") },
                    trailingIcon = {
                        IconButton(onClick = { showDeadlineDatePicker = true }) {
                            Icon(Icons.Filled.EventAvailable, contentDescription = "Pilih Batas Pendaftaran")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quota,
                    onValueChange = { quota = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Kuota Maksimal") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Deskripsi Acara") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (copyFromEvent != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Salin Kategori & Rundown", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Ikut menyalin tarif tiket & susunan jadwal",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = copyCategoriesAndSchedules,
                            onCheckedChange = { copyCategoriesAndSchedules = it }
                        )
                    }
                }
                if (existing == null) {
                    Text("Mode Penyimpanan Acara:", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !setActive,
                            onClick = { setActive = false },
                            shape = SegmentedButtonDefaults.itemShape(0, 2)
                        ) { Text("Simpan Nanti", maxLines = 1) }
                        SegmentedButton(
                            selected = setActive,
                            onClick = { setActive = true },
                            shape = SegmentedButtonDefaults.itemShape(1, 2)
                        ) { Text("Aktifkan", maxLines = 1) }
                    }
                    Text(
                        text = if (setActive) {
                            "Acara langsung dijadikan acara aktif saat ini."
                        } else {
                            "Acara disimpan untuk waktu berikutnya tanpa mengganggu acara yang sedang berjalan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val entity = EventEntity(
                        id = existing?.id ?: "evt-${UUID.randomUUID().toString().take(8)}",
                        name = name.trim(),
                        theme = theme.trim(),
                        dateText = date.trim(),
                        timeText = time.trim(),
                        location = location.trim(),
                        description = desc.trim(),
                        registrationDeadline = deadline.trim(),
                        maxQuota = quota.toIntOrNull() ?: 300,
                        eventQrToken = existing?.eventQrToken ?: "",
                        isActive = true,
                        createdAt = existing?.createdAt ?: System.currentTimeMillis()
                    )
                    onSave(
                        entity,
                        setActive,
                        if (copyCategoriesAndSchedules) copyFromEvent?.id else null
                    )
                },
                modifier = Modifier.testTag("save_event_button")
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )

    if (showEventDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showEventDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            date = Formatters.fullDateUtc(millis)
                        }
                        showEventDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showEventDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeadlineDatePicker) {
        val deadlinePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDeadlineDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        deadlinePickerState.selectedDateMillis?.let { millis ->
                            deadline = Formatters.fullDateUtc(millis)
                        }
                        showDeadlineDatePicker = false
                    }
                ) { Text("Pilih") }
            },
            dismissButton = {
                TextButton(onClick = { showDeadlineDatePicker = false }) { Text("Batal") }
            }
        ) {
            DatePicker(state = deadlinePickerState)
        }
    }
}

@Composable
private fun ScheduleFormDialog(
    eventId: String,
    existing: EventScheduleEntity?,
    nextOrder: Int,
    onDismiss: () -> Unit,
    onSave: (EventScheduleEntity) -> Unit
) {
    var timeSlot by remember { mutableStateOf(existing?.timeSlot ?: "10:00 - 11:00") }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var pic by remember { mutableStateOf(existing?.speakerOrPic ?: "") }
    var location by remember { mutableStateOf(existing?.locationDetail ?: "") }
    var desc by remember { mutableStateOf(existing?.description ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Rundown Acara" else "Edit Rundown") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = timeSlot, onValueChange = { timeSlot = it }, label = { Text("Jam / Sesi") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nama Kegiatan *") }, singleLine = true)
                OutlinedTextField(value = pic, onValueChange = { pic = it }, label = { Text("Pengisi / PIC") }, singleLine = true)
                OutlinedTextField(value = location, onValueChange = { location = it }, label = { Text("Ruang / Lokasi") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Keterangan") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    onSave(
                        EventScheduleEntity(
                            id = existing?.id ?: "sch-${UUID.randomUUID().toString().take(8)}",
                            eventId = eventId,
                            timeSlot = timeSlot.trim(),
                            title = title.trim(),
                            speakerOrPic = pic.trim(),
                            locationDetail = location.trim(),
                            description = desc.trim(),
                            orderIndex = existing?.orderIndex ?: nextOrder
                        )
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
