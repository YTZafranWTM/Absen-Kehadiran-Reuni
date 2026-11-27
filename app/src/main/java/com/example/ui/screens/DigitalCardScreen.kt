package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.EventEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.UserRole
import com.example.ui.components.*
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhitePure

@Composable
fun DigitalCardScreen(
    participant: ParticipantEntity?,
    allParticipants: List<ParticipantEntity>,
    activeEvent: EventEntity?,
    userRole: UserRole,
    onSelectParticipant: (ParticipantEntity) -> Unit,
    onExportPng: (ParticipantEntity) -> Unit,
    onExportPdf: (ParticipantEntity) -> Unit,
    onPrintCard: (ParticipantEntity) -> Unit,
    onSendWhatsApp: (ParticipantEntity) -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var showSelector by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (userRole != UserRole.PESERTA && allParticipants.isNotEmpty()) {
            Box(modifier = Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
                OutlinedButton(
                    onClick = { showSelector = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Filled.Badge, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pilih Peserta: ${participant?.fullName ?: "-"}")
                    Spacer(Modifier.weight(1f))
                    Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(
                    expanded = showSelector,
                    onDismissRequest = { showSelector = false }
                ) {
                    allParticipants.forEach { item ->
                        DropdownMenuItem(
                            text = { Text("${item.fullName} (${item.registrationNumber})") },
                            onClick = {
                                showSelector = false
                                onSelectParticipant(item)
                            }
                        )
                    }
                }
            }
        }

        if (participant == null) {
            EmptyStateCard(
                icon = Icons.Filled.Badge,
                title = "Kartu Peserta Belum Tersedia",
                subtitle = "Belum ada data peserta yang terhubung."
            )
            return@Column
        }

        // Digital ID Card Canvas UI
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(2.dp, reunionColors.gold),
            tonalElevation = 4.dp,
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxWidth()
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Navy Header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(NavyDeep, NavyPrimary)))
                        .padding(horizontal = 20.dp, vertical = 22.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "KARTU PESERTA DIGITAL REUNI",
                            style = MaterialTheme.typography.labelMedium,
                            color = reunionColors.gold,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = activeEvent?.name ?: "Reuni Akbar Alumni",
                            style = MaterialTheme.typography.titleLarge,
                            color = WhitePure,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${activeEvent?.dateText ?: "-"} • ${activeEvent?.location ?: "-"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = WhitePure.copy(alpha = 0.8f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(reunionColors.gold)
                )

                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ParticipantAvatar(
                        fullName = participant.fullName,
                        photoUri = participant.photoUri,
                        size = 86.dp
                    )

                    Text(
                        text = participant.fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = participant.registrationNumber,
                        style = MaterialTheme.typography.labelLarge,
                        color = reunionColors.gold
                    )

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NavyDeep
                    ) {
                        Text(
                            text = "${participant.categoryName.uppercase()} • ANGKATAN ${participant.batch}",
                            style = MaterialTheme.typography.labelMedium,
                            color = reunionColors.gold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PaymentStatusPill(participant.paymentStatus)
                        AttendanceStatusPill(participant.attendanceStatus)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = Color.White,
                        border = BorderStroke(1.5.dp, reunionColors.gold)
                    ) {
                        QrCodeImage(
                            token = participant.qrToken,
                            size = 200.dp,
                            modifier = Modifier.padding(8.dp)
                        )
                    }

                    Text(
                        text = "Antrean #${participant.queueNumber} • Token QR Terenkripsi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "Tunjukkan QR Code ini di meja registrasi saat kedatangan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Export & Share Actions
        Column(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onExportPng(participant) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("card_download_png_button")
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Unduh PNG")
                }
                Button(
                    onClick = { onExportPdf(participant) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("card_download_pdf_button")
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Unduh PDF")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { onPrintCard(participant) },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("card_print_button")
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Cetak Kartu")
                }
                Button(
                    onClick = { onSendWhatsApp(participant) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = reunionColors.success,
                        contentColor = WhitePure
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("card_whatsapp_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Kirim WA")
                }
            }
        }
    }
}
