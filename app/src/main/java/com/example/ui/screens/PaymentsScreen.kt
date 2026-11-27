package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.export.Formatters
import com.example.data.local.CategoryEntity
import com.example.data.local.ParticipantEntity
import com.example.data.local.PaymentEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.PaymentStatus
import com.example.data.model.UserRole
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PaymentStatusPill
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.WhitePure

@Composable
fun PaymentsScreen(
    payments: List<PaymentEntity>,
    participants: List<ParticipantEntity>,
    categories: List<CategoryEntity>,
    userRole: UserRole,
    onRecordPayment: (
        participant: ParticipantEntity,
        amount: Long,
        method: PaymentMethod,
        proofUri: String?,
        notes: String,
        autoApprove: Boolean
    ) -> Unit,
    onVerifyPayment: (PaymentEntity, Boolean, String) -> Unit,
    onPrintReceipt: (PaymentEntity, Boolean) -> Unit,
    onExportCsv: (List<PaymentEntity>) -> Unit,
    onExportPdf: (List<PaymentEntity>) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var statusFilter by remember { mutableStateOf("Semua") }
    var showAddPaymentDialog by remember { mutableStateOf(false) }
    var verifyTarget by remember { mutableStateOf<PaymentEntity?>(null) }

    val totalRevenue = remember(payments) {
        payments.filter { it.status == PaymentStatus.LUNAS.name }.sumOf { it.amount }
    }
    val pendingCount = remember(payments) {
        payments.count { it.status == PaymentStatus.MENUNGGU_VERIFIKASI.name }
    }

    val filtered = remember(payments, statusFilter) {
        when (statusFilter) {
            "Lunas" -> payments.filter { it.status == PaymentStatus.LUNAS.name }
            "Menunggu" -> payments.filter { it.status == PaymentStatus.MENUNGGU_VERIFIKASI.name }
            "Ditolak" -> payments.filter { it.status == PaymentStatus.DITOLAK.name }
            else -> payments
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddPaymentDialog = true },
                icon = { Icon(Icons.Filled.AddCard, contentDescription = null) },
                text = { Text("Catat Bayar") },
                modifier = Modifier.testTag("add_payment_fab")
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 84.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = NavyDeep,
                    border = BorderStroke(1.5.dp, reunionColors.gold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "REKAP PEMASUKAN REUNI",
                            style = MaterialTheme.typography.labelMedium,
                            color = reunionColors.gold
                        )
                        Text(
                            text = Formatters.rupiah(totalRevenue),
                            style = MaterialTheme.typography.displaySmall,
                            color = WhitePure
                        )
                        Text(
                            text = "${payments.count { it.status == PaymentStatus.LUNAS.name }} transaksi lunas • $pendingCount menunggu verifikasi",
                            style = MaterialTheme.typography.bodySmall,
                            color = WhitePure.copy(alpha = 0.8f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onExportCsv(filtered) },
                                border = BorderStroke(1.dp, reunionColors.gold),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = WhitePure),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Excel CSV")
                            }
                            Button(
                                onClick = { onExportPdf(filtered) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = reunionColors.gold,
                                    contentColor = NavyDeep
                                ),
                                modifier = Modifier.weight(1f).height(44.dp)
                            ) {
                                Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Laporan PDF")
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Semua", "Lunas", "Menunggu", "Ditolak").forEach { f ->
                        FilterChip(
                            selected = statusFilter == f,
                            onClick = { statusFilter = f },
                            label = { Text(f) }
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Riwayat Transaksi Pembayaran",
                    subtitle = "${filtered.size} transaksi ditampilkan"
                )
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.ReceiptLong,
                        title = "Belum ada transaksi",
                        subtitle = "Catat pembayaran peserta secara tunai atau transfer bank."
                    )
                }
            } else {
                items(filtered, key = { it.id }) { pay ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, reunionColors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pay.participantName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${pay.registrationNumber} • ${pay.categoryName}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PaymentStatusPill(pay.status)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = Formatters.rupiah(pay.amount),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = reunionColors.gold
                                )
                                Text(
                                    text = runCatching { PaymentMethod.valueOf(pay.method).label }.getOrDefault(pay.method),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            if (!pay.proofUri.isNullOrBlank()) {
                                AsyncImage(
                                    model = Uri.parse(pay.proofUri),
                                    contentDescription = "Bukti Transfer",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .clip(MaterialTheme.shapes.small)
                                )
                            }
                            if (pay.notes.isNotBlank()) {
                                Text(
                                    text = "Catatan: ${pay.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(onClick = { onPrintReceipt(pay, false) }) {
                                    Icon(Icons.Filled.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Kwitansi PDF")
                                }
                                if (userRole.canVerifyPayments() && pay.status == PaymentStatus.MENUNGGU_VERIFIKASI.name) {
                                    Spacer(Modifier.width(6.dp))
                                    Button(onClick = { verifyTarget = pay }) {
                                        Text("Verifikasi")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddPaymentDialog && participants.isNotEmpty()) {
        RecordPaymentDialog(
            participants = participants,
            categories = categories,
            isAdmin = userRole.canVerifyPayments(),
            onDismiss = { showAddPaymentDialog = false },
            onSubmit = { p, amount, method, proof, notes, approve ->
                showAddPaymentDialog = false
                onRecordPayment(p, amount, method, proof, notes, approve)
            }
        )
    }

    if (verifyTarget != null) {
        var note by remember { mutableStateOf("Mutasi rekening telah dikonfirmasi") }
        AlertDialog(
            onDismissRequest = { verifyTarget = null },
            title = { Text("Verifikasi Pembayaran") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${verifyTarget?.participantName} • ${Formatters.rupiah(verifyTarget?.amount ?: 0L)}")
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Catatan Verifikasi") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    verifyTarget?.let { onVerifyPayment(it, true, note) }
                    verifyTarget = null
                }) { Text("Setujui (Lunas)") }
            },
            dismissButton = {
                TextButton(onClick = {
                    verifyTarget?.let { onVerifyPayment(it, false, note) }
                    verifyTarget = null
                }) { Text("Tolak", color = MaterialTheme.colorScheme.error) }
            }
        )
    }
}

@Composable
private fun RecordPaymentDialog(
    participants: List<ParticipantEntity>,
    categories: List<CategoryEntity>,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (ParticipantEntity, Long, PaymentMethod, String?, String, Boolean) -> Unit
) {
    var selectedParticipant by remember {
        mutableStateOf(
            participants.firstOrNull { it.paymentStatus != PaymentStatus.LUNAS.name } ?: participants.first()
        )
    }
    var showParticipantDropdown by remember { mutableStateOf(false) }
    val defaultFee = remember(selectedParticipant, categories) {
        categories.firstOrNull { it.id == selectedParticipant.categoryId }?.feeAmount ?: 250_000L
    }
    var amountText by remember(selectedParticipant) { mutableStateOf(defaultFee.toString()) }
    var method by remember { mutableStateOf(PaymentMethod.TRANSFER) }
    var proofUri by remember { mutableStateOf<String?>(null) }
    var notes by remember { mutableStateOf("") }
    var autoApprove by remember { mutableStateOf(isAdmin) }

    val proofPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) proofUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Pembayaran Peserta") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box {
                    OutlinedButton(
                        onClick = { showParticipantDropdown = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("${selectedParticipant.fullName} (${selectedParticipant.categoryName})")
                    }
                    DropdownMenu(
                        expanded = showParticipantDropdown,
                        onDismissRequest = { showParticipantDropdown = false }
                    ) {
                        participants.forEach { p ->
                            DropdownMenuItem(
                                text = { Text("${p.fullName} - ${p.registrationNumber}") },
                                onClick = {
                                    selectedParticipant = p
                                    showParticipantDropdown = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Nominal (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = { method = m },
                            label = { Text(m.label) }
                        )
                    }
                }
                if (method == PaymentMethod.TRANSFER) {
                    OutlinedButton(
                        onClick = {
                            proofPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (proofUri == null) "Unggah Bukti Transfer" else "Bukti Terlampir")
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Catatan Transaksi") }
                )
                if (isAdmin) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Langsung Tandai Lunas")
                        Switch(checked = autoApprove, onCheckedChange = { autoApprove = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toLongOrNull() ?: 0L
                onSubmit(selectedParticipant, amt, method, proofUri, notes, autoApprove)
            }) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
