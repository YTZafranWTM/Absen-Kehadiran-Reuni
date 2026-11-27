package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.export.Formatters
import com.example.data.export.QrImageDecoder
import com.example.data.local.AttendanceEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.AttendanceMethod
import com.example.data.model.AttendanceRecordStatus
import com.example.data.model.AttendanceStatus
import com.example.data.model.UserRole
import com.example.data.repository.CheckInValidationResult
import com.example.ui.components.*
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhitePure
import com.example.ui.viewmodel.WelcomeCelebration
import java.util.concurrent.Executors

@Composable
fun AttendanceScannerScreen(
    participants: List<ParticipantEntity>,
    attendanceRecords: List<AttendanceEntity>,
    userRole: UserRole,
    isOfflineMode: Boolean,
    validationResult: CheckInValidationResult?,
    welcomeCelebration: WelcomeCelebration?,
    onToggleOfflineMode: (Boolean) -> Unit,
    onValidateQrToken: (String) -> Unit,
    onDecodeQrImageUri: (android.net.Uri) -> Unit,
    onDismissValidation: () -> Unit,
    onConfirmCheckIn: (ParticipantEntity, AttendanceMethod) -> Unit,
    onDismissCelebration: () -> Unit,
    onCancelAttendance: (AttendanceEntity, String) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var manualTokenInput by remember { mutableStateOf("") }
    var recordToCancel by remember { mutableStateOf<AttendanceEntity?>(null) }

    val galleryQrPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onDecodeQrImageUri(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Offline switch & mode tabs
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Absensi Kehadiran Digital",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isOfflineMode) "Mode Offline aktif — tersimpan lokal & siap sinkron" else "Validasi kriptografi QR aktif",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Offline", style = MaterialTheme.typography.labelMedium)
                        Spacer(Modifier.width(6.dp))
                        Switch(
                            checked = isOfflineMode,
                            onCheckedChange = onToggleOfflineMode,
                            modifier = Modifier.testTag("scanner_offline_switch")
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Scan QR", "Cari Manual", "Riwayat").forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedTab == index,
                            onClick = { selectedTab = index },
                            shape = SegmentedButtonDefaults.itemShape(index = index, count = 3)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }
        }

        when (selectedTab) {
            0 -> QrCameraScannerTab(
                manualTokenInput = manualTokenInput,
                onManualTokenChange = { manualTokenInput = it },
                participants = participants,
                onTokenDetected = onValidateQrToken,
                onPickQrFromGallery = {
                    galleryQrPicker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            )

            1 -> ManualSearchTab(
                participants = participants,
                searchQuery = searchQuery,
                onSearchChange = { searchQuery = it },
                onCheckInManual = { participant ->
                    onConfirmCheckIn(participant, AttendanceMethod.MANUAL_ADMIN)
                }
            )

            2 -> AttendanceHistoryTab(
                records = attendanceRecords,
                canCorrect = userRole.canCorrectAttendance(),
                onRequestCancel = { recordToCancel = it }
            )
        }
    }

    // Confirmation / Duplicate / Error Dialog
    when (val res = validationResult) {
        is CheckInValidationResult.ReadyToConfirm -> {
            AlertDialog(
                onDismissRequest = onDismissValidation,
                icon = {
                    ParticipantAvatar(
                        fullName = res.participant.fullName,
                        photoUri = res.participant.photoUri,
                        size = 64.dp
                    )
                },
                title = { Text("Konfirmasi Kehadiran Peserta") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = res.participant.fullName,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text("No. Registrasi: ${res.participant.registrationNumber}")
                        Text("Angkatan: ${res.participant.batch} (${res.participant.classOrMajor.ifBlank { "-" }})")
                        Text("Kategori: ${res.participant.categoryName}")
                        PaymentStatusPill(res.participant.paymentStatus)
                        if (res.paymentWarning != null) {
                            Surface(
                                color = reunionColors.warningContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = res.paymentWarning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = reunionColors.warning,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onConfirmCheckIn(res.participant, AttendanceMethod.QR_SCAN) },
                        modifier = Modifier.testTag("confirm_checkin_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Konfirmasi Hadir")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismissValidation) {
                        Text("Batal")
                    }
                }
            )
        }

        is CheckInValidationResult.AlreadyCheckedIn -> {
            AlertDialog(
                onDismissRequest = onDismissValidation,
                icon = {
                    Icon(
                        Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = reunionColors.warning,
                        modifier = Modifier.size(40.dp)
                    )
                },
                title = { Text("Absensi Ganda Dicegah") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("${res.participant.fullName} (${res.participant.registrationNumber}) sudah tercatat HADIR sebelumnya.")
                        Text(
                            text = "Waktu kedatangan: ${Formatters.dateTime(res.previousRecord.checkedInAt)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = reunionColors.gold
                        )
                        Text("Petugas: ${res.previousRecord.checkedInByName}")
                    }
                },
                confirmButton = {
                    Button(onClick = onDismissValidation) { Text("Mengerti") }
                }
            )
        }

        is CheckInValidationResult.Invalid -> {
            AlertDialog(
                onDismissRequest = onDismissValidation,
                icon = {
                    Icon(
                        Icons.Filled.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(40.dp)
                    )
                },
                title = { Text("QR Code Tidak Valid") },
                text = { Text(res.reason) },
                confirmButton = {
                    Button(onClick = onDismissValidation) { Text("Tutup") }
                }
            )
        }

        null -> Unit
    }

    // Celebratory Welcome Dialog
    if (welcomeCelebration != null) {
        Dialog(onDismissRequest = onDismissCelebration) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = NavyDeep,
                border = BorderStroke(2.dp, reunionColors.gold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.verticalGradient(listOf(NavyDeep, NavyPrimary)))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_welcome_crest),
                        contentDescription = "Lambang Reuni",
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                    )
                    Text(
                        text = "SELAMAT DATANG DI REUNI KITA!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = reunionColors.gold,
                        textAlign = TextAlign.Center
                    )
                    ParticipantAvatar(
                        fullName = welcomeCelebration.participant.fullName,
                        photoUri = welcomeCelebration.participant.photoUri,
                        size = 84.dp
                    )
                    Text(
                        text = welcomeCelebration.participant.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = WhitePure,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Angkatan ${welcomeCelebration.participant.batch} • ${welcomeCelebration.participant.categoryName}",
                        style = MaterialTheme.typography.titleMedium,
                        color = WhitePure.copy(alpha = 0.85f)
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = WhitePure.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = "Tiba pada ${Formatters.dateTime(welcomeCelebration.checkedInAtMillis)} (${welcomeCelebration.methodLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = reunionColors.gold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Button(
                        onClick = onDismissCelebration,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = reunionColors.gold,
                            contentColor = NavyDeep
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dismiss_welcome_dialog")
                    ) {
                        Text("Lanjutkan Scan Berikutnya", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Cancel/Correction Reason Dialog
    if (recordToCancel != null) {
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { recordToCancel = null },
            title = { Text("Koreksi / Pembatalan Absensi") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Batalkan kehadiran ${recordToCancel?.participantName}? Perubahan ini akan dicatat di Log Audit.")
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Alasan pembatalan *") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        recordToCancel?.let { onCancelAttendance(it, reason) }
                        recordToCancel = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Batalkan Kehadiran")
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToCancel = null }) { Text("Tutup") }
            }
        )
    }
}

@Composable
private fun QrCameraScannerTab(
    manualTokenInput: String,
    onManualTokenChange: (String) -> Unit,
    participants: List<ParticipantEntity>,
    onTokenDetected: (String) -> Unit,
    onPickQrFromGallery: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reunionColors = LocalReunionColors.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var lastScannedToken by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = NavyDeep,
                border = BorderStroke(1.5.dp, reunionColors.gold),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            ) {
                if (hasCameraPermission) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        val analysisExecutor = remember { Executors.newSingleThreadExecutor() }
                        DisposableEffect(Unit) {
                            onDispose { analysisExecutor.shutdown() }
                        }

                        AndroidView(
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    try {
                                        val cameraProvider = cameraProviderFuture.get()
                                        val preview = Preview.Builder().build().also {
                                            it.surfaceProvider = previewView.surfaceProvider
                                        }
                                        val analysis = ImageAnalysis.Builder()
                                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                            .build()
                                        analysis.setAnalyzer(analysisExecutor) { imageProxy ->
                                            try {
                                                val plane = imageProxy.planes[0]
                                                val buffer = plane.buffer
                                                val bytes = ByteArray(buffer.remaining())
                                                buffer.get(bytes)
                                                val decoded = QrImageDecoder.decodeYuvBytes(
                                                    bytes,
                                                    imageProxy.width,
                                                    imageProxy.height
                                                )
                                                if (!decoded.isNullOrBlank()) {
                                                    val now = System.currentTimeMillis()
                                                    if (decoded != lastScannedToken || now - lastScanTime > 3000L) {
                                                        lastScannedToken = decoded
                                                        lastScanTime = now
                                                        ContextCompat.getMainExecutor(ctx).execute {
                                                            onTokenDetected(decoded)
                                                        }
                                                    }
                                                }
                                            } finally {
                                                imageProxy.close()
                                            }
                                        }
                                        cameraProvider.unbindAll()
                                        boundCamera = cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    } catch (_: Exception) {
                                        // Emulator/no camera gracefully handled
                                    }
                                }, ContextCompat.getMainExecutor(ctx))
                                previewView
                            },
                            modifier = Modifier.fillMaxSize()
                        )

                        // Viewfinder overlay
                        Box(
                            modifier = Modifier
                                .size(190.dp)
                                .align(Alignment.Center)
                                .border(2.dp, reunionColors.gold, RoundedCornerShape(18.dp))
                        )

                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(NavyDeep.copy(alpha = 0.72f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Arahkan QR Code peserta ke kotak emas",
                                style = MaterialTheme.typography.bodySmall,
                                color = WhitePure
                            )
                            IconButton(
                                onClick = {
                                    torchEnabled = !torchEnabled
                                    boundCamera?.cameraControl?.enableTorch(torchEnabled)
                                }
                            ) {
                                Icon(
                                    imageVector = if (torchEnabled) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                                    contentDescription = "Senter Kamera",
                                    tint = reunionColors.gold
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Filled.QrCodeScanner,
                            contentDescription = null,
                            tint = reunionColors.gold,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Izin Kamera Diperlukan untuk Scan QR",
                            style = MaterialTheme.typography.titleMedium,
                            color = WhitePure,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Anda juga dapat memindai gambar QR dari galeri atau memasukkan token di bawah.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WhitePure.copy(alpha = 0.75f),
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = reunionColors.gold,
                                contentColor = NavyDeep
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("request_camera_permission_button")
                        ) {
                            Icon(Icons.Filled.CameraAlt, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Aktifkan Kamera")
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onPickQrFromGallery,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Filled.ImageSearch, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Pindai QR dari Gambar / Galeri")
            }
        }

        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, reunionColors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Verifikasi Token QR Langsung",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = manualTokenInput,
                            onValueChange = onManualTokenChange,
                            label = { Text("Token QR (REU1|...)") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("manual_qr_token_input")
                        )
                        Button(
                            onClick = { onTokenDetected(manualTokenInput) },
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("verify_qr_token_button")
                        ) {
                            Text("Cek")
                        }
                    }
                    val sampleNotCheckedIn = participants.firstOrNull {
                        it.attendanceStatus == AttendanceStatus.BELUM_HADIR.name
                    }
                    if (sampleNotCheckedIn != null) {
                        TextButton(
                            onClick = {
                                onManualTokenChange(sampleNotCheckedIn.qrToken)
                                onTokenDetected(sampleNotCheckedIn.qrToken)
                            }
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Uji Scan Demo: ${sampleNotCheckedIn.fullName}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ManualSearchTab(
    participants: List<ParticipantEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onCheckInManual: (ParticipantEntity) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    val filtered = remember(participants, searchQuery) {
        if (searchQuery.isBlank()) participants
        else {
            val q = searchQuery.trim().lowercase()
            participants.filter {
                it.fullName.lowercase().contains(q) ||
                    it.registrationNumber.lowercase().contains(q) ||
                    it.alumniIdNumber.lowercase().contains(q) ||
                    it.batch.contains(q)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            label = { Text("Cari super cepat: Nama, No. Registrasi, atau Angkatan") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("manual_search_input")
        )

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(filtered, key = { it.id }) { p ->
                val isPresent = p.attendanceStatus == AttendanceStatus.HADIR.name
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, reunionColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ParticipantAvatar(fullName = p.fullName, photoUri = p.photoUri, size = 44.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.fullName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${p.registrationNumber} • Angkatan ${p.batch} • ${p.categoryName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(4.dp))
                            AttendanceStatusPill(p.attendanceStatus)
                        }
                        if (!isPresent) {
                            Button(
                                onClick = { onCheckInManual(p) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Hadir")
                            }
                        } else {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = "Sudah Hadir",
                                tint = reunionColors.success
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AttendanceHistoryTab(
    records: List<AttendanceEntity>,
    canCorrect: Boolean,
    onRequestCancel: (AttendanceEntity) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (records.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.History,
                    title = "Belum ada riwayat absensi",
                    subtitle = "Riwayat kedatangan dan koreksi akan muncul di sini."
                )
            }
        } else {
            items(records, key = { it.id }) { rec ->
                val isCancelled = rec.status == AttendanceRecordStatus.DIBATALKAN.name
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rec.participantName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${rec.registrationNumber} • Angkatan ${rec.batch}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = runCatching { AttendanceRecordStatus.valueOf(rec.status).label }.getOrDefault(rec.status),
                                containerColor = if (isCancelled) MaterialTheme.colorScheme.errorContainer else reunionColors.successContainer,
                                contentColor = if (isCancelled) MaterialTheme.colorScheme.error else reunionColors.success
                            )
                        }
                        Text(
                            text = "Waktu: ${Formatters.dateTime(rec.checkedInAt)} • Petugas: ${rec.checkedInByName} (${runCatching { AttendanceMethod.valueOf(rec.method).label }.getOrDefault(rec.method)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (rec.correctionNote.isNotBlank()) {
                            Text(
                                text = "Catatan Koreksi: ${rec.correctionNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (canCorrect && !isCancelled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = { onRequestCancel(rec) }) {
                                    Icon(Icons.Filled.Undo, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text("Batalkan / Koreksi")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
