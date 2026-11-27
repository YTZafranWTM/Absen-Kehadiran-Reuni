package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CategoryEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.AttendanceStatus
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.LocalReunionColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParticipantsScreen(
    participants: List<ParticipantEntity>,
    categories: List<CategoryEntity>,
    userRole: UserRole,
    onAddParticipant: (
        fullName: String,
        batch: String,
        gradYear: String,
        major: String,
        wa: String,
        email: String,
        address: String,
        job: String,
        category: CategoryEntity,
        photoUri: String?
    ) -> Unit,
    onUpdateParticipant: (ParticipantEntity) -> Unit,
    onDeleteParticipant: (ParticipantEntity) -> Unit,
    onOpenCard: (ParticipantEntity) -> Unit,
    onImportCsv: (Uri) -> Unit,
    onExportCsv: (List<ParticipantEntity>) -> Unit,
    onExportPdf: (List<ParticipantEntity>, Boolean) -> Unit,
    onBulkPrintCards: (List<ParticipantEntity>, Boolean) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var searchQuery by remember { mutableStateOf("") }
    var filterBatch by remember { mutableStateOf("Semua") }
    var filterGradYear by remember { mutableStateOf("Semua") }
    var filterCategory by remember { mutableStateOf("Semua") }
    var filterAttendance by remember { mutableStateOf("Semua") }

    var showFormDialog by remember { mutableStateOf(false) }
    var editingParticipant by remember { mutableStateOf<ParticipantEntity?>(null) }
    var detailParticipant by remember { mutableStateOf<ParticipantEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<ParticipantEntity?>(null) }
    var showExportMenu by remember { mutableStateOf(false) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCsv(uri)
    }

    val batchOptions = remember(participants) {
        listOf("Semua") + participants.map { it.batch }.distinct().sorted()
    }
    val gradYearOptions = remember(participants) {
        listOf("Semua") + participants.map { it.graduationYear }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val categoryOptions = remember(participants) {
        listOf("Semua") + participants.map { it.categoryName }.distinct().sorted()
    }

    val filtered = remember(
        participants, searchQuery, filterBatch, filterGradYear, filterCategory, filterAttendance
    ) {
        participants.filter { p ->
            val q = searchQuery.trim().lowercase()
            val matchQuery = q.isBlank() ||
                p.fullName.lowercase().contains(q) ||
                p.registrationNumber.lowercase().contains(q) ||
                p.alumniIdNumber.lowercase().contains(q)
            val matchBatch = filterBatch == "Semua" || p.batch == filterBatch
            val matchGrad = filterGradYear == "Semua" || p.graduationYear == filterGradYear
            val matchCat = filterCategory == "Semua" || p.categoryName == filterCategory
            val matchAtt = when (filterAttendance) {
                "Hadir" -> p.attendanceStatus == AttendanceStatus.HADIR.name
                "Belum Hadir" -> p.attendanceStatus == AttendanceStatus.BELUM_HADIR.name
                else -> true
            }
            matchQuery && matchBatch && matchGrad && matchCat && matchAtt
        }
    }

    Scaffold(
        floatingActionButton = {
            if (userRole.canManageParticipants()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingParticipant = null
                        showFormDialog = true
                    },
                    icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                    text = { Text("Tambah Peserta") },
                    modifier = Modifier.testTag("add_participant_fab")
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Cari nama, no. reg, atau NIA") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("participants_search_input")
                )
                Box {
                    FilledTonalIconButton(
                        onClick = { showExportMenu = true },
                        modifier = Modifier
                            .size(52.dp)
                            .testTag("participants_export_menu_button")
                    ) {
                        Icon(Icons.Filled.FileDownload, contentDescription = "Impor / Ekspor")
                    }
                    DropdownMenu(
                        expanded = showExportMenu,
                        onDismissRequest = { showExportMenu = false }
                    ) {
                        if (userRole.canManageParticipants()) {
                            DropdownMenuItem(
                                text = { Text("Impor Data CSV / Excel") },
                                leadingIcon = { Icon(Icons.Filled.FileUpload, contentDescription = null) },
                                onClick = {
                                    showExportMenu = false
                                    csvImportLauncher.launch(arrayOf("text/*", "application/csv"))
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Ekspor ke Excel (CSV)") },
                            leadingIcon = { Icon(Icons.Filled.TableChart, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onExportCsv(filtered)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Ekspor Daftar PDF") },
                            leadingIcon = { Icon(Icons.Filled.PictureAsPdf, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onExportPdf(filtered, false)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Cetak Daftar Peserta") },
                            leadingIcon = { Icon(Icons.Filled.Print, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onExportPdf(filtered, true)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Cetak ID Card Massal (PDF)") },
                            leadingIcon = { Icon(Icons.Filled.Badge, contentDescription = null) },
                            onClick = {
                                showExportMenu = false
                                onBulkPrintCards(filtered, true)
                            }
                        )
                    }
                }
            }

            // Filter Chips Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterDropdownChip(
                    label = "Angkatan: $filterBatch",
                    options = batchOptions,
                    onSelect = { filterBatch = it }
                )
                FilterDropdownChip(
                    label = "Lulus: $filterGradYear",
                    options = gradYearOptions,
                    onSelect = { filterGradYear = it }
                )
                FilterDropdownChip(
                    label = "Kategori: $filterCategory",
                    options = categoryOptions,
                    onSelect = { filterCategory = it }
                )
                FilterDropdownChip(
                    label = "Hadir: $filterAttendance",
                    options = listOf("Semua", "Hadir", "Belum Hadir"),
                    onSelect = { filterAttendance = it }
                )
            }

            Text(
                text = "Menampilkan ${filtered.size} dari ${participants.size} peserta",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Filled.PersonSearch,
                            title = "Peserta tidak ditemukan",
                            subtitle = "Ubah kata kunci pencarian atau filter angkatan/kategori."
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { p ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, reunionColors.cardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .clickable { detailParticipant = p }
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ParticipantAvatar(
                                        fullName = p.fullName,
                                        photoUri = p.photoUri,
                                        size = 48.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = p.fullName,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${p.registrationNumber} • Angkatan ${p.batch} (${p.categoryName})",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "Antrean #${p.queueNumber} • ${p.organizationOrJob.ifBlank { p.whatsappNumber }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onOpenCard(p) }) {
                                        Icon(
                                            Icons.Filled.QrCode2,
                                            contentDescription = "Lihat Kartu Digital",
                                            tint = reunionColors.gold
                                        )
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AttendanceStatusPill(p.attendanceStatus)
                                    PaymentStatusPill(p.paymentStatus)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Detail Sheet / Dialog
    if (detailParticipant != null) {
        val p = detailParticipant!!
        AlertDialog(
            onDismissRequest = { detailParticipant = null },
            title = { Text(p.fullName) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("No. Registrasi: ${p.registrationNumber}")
                    Text("NIA: ${p.alumniIdNumber.ifBlank { "-" }}")
                    Text("Angkatan / Lulus: ${p.batch} / ${p.graduationYear}")
                    Text("Kelas / Jurusan: ${p.classOrMajor.ifBlank { "-" }}")
                    Text("Jenis Kelamin: ${p.gender}")
                    Text("TTL: ${p.birthPlaceDate.ifBlank { "-" }}")
                    Text("WhatsApp: ${p.whatsappNumber}")
                    Text("Email: ${p.email}")
                    Text("Alamat: ${p.address.ifBlank { "-" }}")
                    Text("Instansi / Pekerjaan: ${p.organizationOrJob.ifBlank { "-" }}")
                    Text("Kategori: ${p.categoryName}")
                }
            },
            confirmButton = {
                Button(onClick = {
                    detailParticipant = null
                    onOpenCard(p)
                }) {
                    Text("Kartu Digital")
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (userRole.canManageParticipants()) {
                        TextButton(onClick = {
                            detailParticipant = null
                            editingParticipant = p
                            showFormDialog = true
                        }) {
                            Text("Edit")
                        }
                        TextButton(onClick = {
                            detailParticipant = null
                            deleteCandidate = p
                        }) {
                            Text("Hapus", color = MaterialTheme.colorScheme.error)
                        }
                    } else {
                        TextButton(onClick = { detailParticipant = null }) { Text("Tutup") }
                    }
                }
            }
        )
    }

    if (deleteCandidate != null) {
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Hapus Peserta?") },
            text = { Text("Yakin ingin menghapus data ${deleteCandidate?.fullName}?") },
            confirmButton = {
                Button(
                    onClick = {
                        deleteCandidate?.let(onDeleteParticipant)
                        deleteCandidate = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Hapus") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Batal") }
            }
        )
    }

    if (showFormDialog) {
        ParticipantFormDialog(
            existing = editingParticipant,
            categories = categories,
            onDismiss = { showFormDialog = false },
            onSaveNew = { name, batch, grad, major, wa, email, addr, job, cat, photo ->
                showFormDialog = false
                onAddParticipant(name, batch, grad, major, wa, email, addr, job, cat, photo)
            },
            onSaveEdit = { updated ->
                showFormDialog = false
                onUpdateParticipant(updated)
            }
        )
    }
}

@Composable
private fun FilterDropdownChip(
    label: String,
    options: List<String>,
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = !label.endsWith(": Semua"),
            onClick = { expanded = true },
            label = { Text(label) },
            trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        expanded = false
                        onSelect(opt)
                    }
                )
            }
        }
    }
}

@Composable
private fun ParticipantFormDialog(
    existing: ParticipantEntity?,
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveNew: (
        name: String, batch: String, grad: String, major: String,
        wa: String, email: String, addr: String, job: String,
        cat: CategoryEntity, photoUri: String?
    ) -> Unit,
    onSaveEdit: (ParticipantEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var nia by remember { mutableStateOf(existing?.alumniIdNumber ?: "") }
    var batch by remember { mutableStateOf(existing?.batch ?: "2015") }
    var gradYear by remember { mutableStateOf(existing?.graduationYear ?: "2018") }
    var major by remember { mutableStateOf(existing?.classOrMajor ?: "") }
    var gender by remember { mutableStateOf(existing?.gender ?: "Laki-laki") }
    var ttl by remember { mutableStateOf(existing?.birthPlaceDate ?: "") }
    var wa by remember { mutableStateOf(existing?.whatsappNumber ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var address by remember { mutableStateOf(existing?.address ?: "") }
    var job by remember { mutableStateOf(existing?.organizationOrJob ?: "") }
    var photoUri by remember { mutableStateOf(existing?.photoUri) }
    var selectedCategory by remember {
        mutableStateOf(
            categories.firstOrNull { it.id == existing?.categoryId } ?: categories.firstOrNull()
        )
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Peserta Baru" else "Edit Data Peserta") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ParticipantAvatar(fullName = name.ifBlank { "Peserta" }, photoUri = photoUri, size = 48.dp)
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Text("Pilih Foto")
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap *") }, singleLine = true)
                if (existing != null) {
                    OutlinedTextField(value = nia, onValueChange = { nia = it }, label = { Text("No. Induk Alumni") }, singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = batch, onValueChange = { batch = it },
                        label = { Text("Angkatan *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = gradYear, onValueChange = { gradYear = it },
                        label = { Text("Tahun Lulus") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true, modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(value = major, onValueChange = { major = it }, label = { Text("Kelas / Jurusan") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Laki-laki", "Perempuan").forEach { g ->
                        FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g) })
                    }
                }
                OutlinedTextField(value = ttl, onValueChange = { ttl = it }, label = { Text("Tempat & Tanggal Lahir") }, singleLine = true)
                OutlinedTextField(value = wa, onValueChange = { wa = it }, label = { Text("No. WhatsApp *") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true)
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat") })
                OutlinedTextField(value = job, onValueChange = { job = it }, label = { Text("Instansi / Pekerjaan") }, singleLine = true)
                Text("Kategori:", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory?.id == cat.id,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.name) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cat = selectedCategory ?: return@Button
                    if (existing == null) {
                        onSaveNew(name, batch, gradYear, major, wa, email, address, job, cat, photoUri)
                    } else {
                        onSaveEdit(
                            existing.copy(
                                fullName = name.trim(),
                                alumniIdNumber = nia.trim(),
                                batch = batch.trim(),
                                graduationYear = gradYear.trim(),
                                classOrMajor = major.trim(),
                                gender = gender,
                                birthPlaceDate = ttl.trim(),
                                whatsappNumber = wa.trim(),
                                email = email.trim(),
                                address = address.trim(),
                                organizationOrJob = job.trim(),
                                photoUri = photoUri,
                                categoryId = cat.id,
                                categoryName = cat.name
                            )
                        )
                    }
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
