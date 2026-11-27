package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.export.QrBitmapGenerator
import com.example.data.model.AttendanceStatus
import com.example.data.model.PaymentStatus
import com.example.ui.theme.LocalReunionColors

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailingContent != null) {
            Spacer(Modifier.width(8.dp))
            trailingContent()
        }
    }
}

@Composable
fun StatMetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
    testTag: String = "",
    onClick: (() -> Unit)? = null
) {
    val reunionColors = LocalReunionColors.current
    Surface(
        modifier = modifier
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clip(MaterialTheme.shapes.medium)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, reunionColors.cardBorder),
        tonalElevation = 1.dp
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
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatusPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun AttendanceStatusPill(statusName: String) {
    val reunionColors = LocalReunionColors.current
    val status = runCatching { AttendanceStatus.valueOf(statusName) }.getOrDefault(AttendanceStatus.BELUM_HADIR)
    if (status == AttendanceStatus.HADIR) {
        StatusPill(
            text = status.label,
            containerColor = reunionColors.successContainer,
            contentColor = reunionColors.success
        )
    } else {
        StatusPill(
            text = status.label,
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun PaymentStatusPill(statusName: String) {
    val reunionColors = LocalReunionColors.current
    val status = runCatching { PaymentStatus.valueOf(statusName) }.getOrDefault(PaymentStatus.BELUM_BAYAR)
    val (bg, fg) = when (status) {
        PaymentStatus.LUNAS -> reunionColors.successContainer to reunionColors.success
        PaymentStatus.MENUNGGU_VERIFIKASI -> reunionColors.warningContainer to reunionColors.warning
        PaymentStatus.DITOLAK -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
        PaymentStatus.BELUM_BAYAR -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    StatusPill(text = status.label, containerColor = bg, contentColor = fg)
}

@Composable
fun ParticipantAvatar(
    fullName: String,
    photoUri: String?,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val reunionColors = LocalReunionColors.current
    val initials = remember(fullName) {
        fullName.split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "AL" }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(reunionColors.navyHero, MaterialTheme.colorScheme.tertiary)
                )
            )
            .border(1.5.dp, reunionColors.gold, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!photoUri.isNullOrBlank()) {
            AsyncImage(
                model = photoUri,
                contentDescription = "Foto $fullName",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                color = reunionColors.gold,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun QrCodeImage(
    token: String,
    size: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val bitmap: Bitmap = remember(token) {
        QrBitmapGenerator.generate(token.ifBlank { "REU-EMPTY" }, 512)
    }
    Image(
        bitmap = bitmap.asImageBitmap(),
        contentDescription = "QR Code Absensi",
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White)
            .padding(6.dp)
    )
}

@Composable
fun AttendanceDonutChart(
    presentCount: Int,
    absentCount: Int,
    modifier: Modifier = Modifier
) {
    val reunionColors = LocalReunionColors.current
    val total = (presentCount + absentCount).coerceAtLeast(1)
    val presentSweep = (presentCount.toFloat() / total.toFloat()) * 360f
    val percent = ((presentCount.toFloat() / total.toFloat()) * 100f).toInt()
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = reunionColors.success
    val goldColor = reunionColors.gold

    Box(
        modifier = modifier.size(140.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val stroke = 20.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (presentCount > 0) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(activeColor, goldColor, activeColor)),
                    startAngle = -90f,
                    sweepAngle = presentSweep,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Hadir",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

data class BarChartEntry(
    val label: String,
    val total: Int,
    val highlighted: Int
)

@Composable
fun BatchBarChart(
    entries: List<BarChartEntry>,
    modifier: Modifier = Modifier
) {
    val reunionColors = LocalReunionColors.current
    val primaryBarColor = MaterialTheme.colorScheme.primary
    val highlightBarColor = reunionColors.gold
    val maxTotal = (entries.maxOfOrNull { it.total } ?: 1).coerceAtLeast(1)

    Column(modifier = modifier.fillMaxWidth()) {
        if (entries.isEmpty()) {
            EmptyStateCard(
                icon = null,
                title = "Belum ada data grafik",
                subtitle = "Data peserta akan otomatis divisualisasikan."
            )
        } else {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                val barGroupWidth = size.width / entries.size
                val barWidth = (barGroupWidth * 0.42f).coerceAtMost(28.dp.toPx())
                val chartHeight = size.height - 8.dp.toPx()

                entries.forEachIndexed { idx, item ->
                    val centerX = barGroupWidth * idx + barGroupWidth / 2f
                    val totalHeight = (item.total.toFloat() / maxTotal) * chartHeight
                    val highHeight = (item.highlighted.toFloat() / maxTotal) * chartHeight

                    drawRoundRect(
                        color = primaryBarColor.copy(alpha = 0.22f),
                        topLeft = Offset(centerX - barWidth / 2f, size.height - totalHeight),
                        size = Size(barWidth, totalHeight),
                        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                    )
                    if (item.highlighted > 0) {
                        drawRoundRect(
                            color = highlightBarColor,
                            topLeft = Offset(centerX - barWidth / 2f, size.height - highHeight),
                            size = Size(barWidth, highHeight),
                            cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                entries.forEach { item ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = item.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${item.highlighted}/${item.total}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val reunionColors = LocalReunionColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, reunionColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = reunionColors.gold,
                    modifier = Modifier.size(36.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
