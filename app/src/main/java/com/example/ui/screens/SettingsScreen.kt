package com.example.ui.screens

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.export.Formatters
import com.example.data.local.*
import com.example.data.model.ThemeMode
import com.example.data.model.UserRole
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import kotlinx.coroutines.launch
import java.util.UUID

@Composable
fun SettingsScreen(
    settings: AppSettingsEntity?,
    activeEvent: EventEntity?,
    categories: List<CategoryEntity>,
    users: List<UserEntity>,
    activityLogs: List<ActivityLogEntity>,
    currentUser: UserEntity,
    userRole: UserRole,
    onUpdateSettings: (AppSettingsEntity) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSaveCategory: (CategoryEntity) -> Unit,
    onDeleteCategory: (String) -> Unit,
    onSaveUser: (String?, String, String, String?, UserRole, Boolean) -> Unit,
    onDeleteUser: (String) -> Unit,
    onChangePassword: (String) -> Unit,
    onBuildBackupJson: suspend () -> String?,
    onRestoreBackupUri: (Uri) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val reunionColors = LocalReunionColors.current

    var selectedTab by remember { mutableIntStateOf(0) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showUserDialog by remember { mutableStateOf(false) }
    var editingUser by remember { mutableStateOf<UserEntity?>(null) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }

    val backupCreateLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = onBuildBackupJson() ?: return@launch
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                onShowMessage("Cadangan database JSON berhasil disimpan.")
            }
        }
    }

    val restoreOpenLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onRestoreBackupUri(uri)
    }

    val tabTitles = remember(userRole) {
        if (userRole.canManageUsers()) {
            listOf("Umum & Tema", "Kategori", "Pengguna", "Audit Log")
        } else {
            listOf("Umum & Tema", "Keamanan")
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabTitles.forEachIndexed { idx, title ->
                    FilterChip(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        label = { Text(title) }
                    )
                }
            }
        }

        when {
            selectedTab == 0 -> {
                var appNameInput by remember(settings) { mutableStateOf(settings?.appName ?: "Reunion Attend") }
                var qrPrefixInput by remember(settings) { mutableStateOf(settings?.qrPrefix ?: "REU1") }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Pengaturan Aplikasi & Tema",
                            subtitle = "Konfigurasi tampilan, QR Code, keamanan & backup"
                        )
                    }

                    item {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, reunionColors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val currentThemeMode = remember(settings?.themeMode) {
                                    settings?.themeMode?.let {
                                        runCatching { ThemeMode.valueOf(it) }.getOrNull()
                                    } ?: ThemeMode.SYSTEM
                                }
                                Text("Mode Tema Aplikasi", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = when (currentThemeMode) {
                                        ThemeMode.SYSTEM -> "Otomatis mengikuti pengaturan Mode Gelap/Terang di HP Anda."
                                        ThemeMode.LIGHT -> "Selalu menggunakan tampilan Terang yang bersih."
                                        ThemeMode.DARK -> "Selalu menggunakan tampilan Navy Malam (Mode Gelap)."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                SingleChoiceSegmentedButtonRow(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_theme_mode_selector")
                                ) {
                                    ThemeMode.entries.forEachIndexed { idx, mode ->
                                        SegmentedButton(
                                            selected = currentThemeMode == mode,
                                            onClick = { onSetThemeMode(mode) },
                                            shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                            icon = {
                                                Icon(
                                                    imageVector = when (mode) {
                                                        ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                                        ThemeMode.LIGHT -> Icons.Filled.LightMode
                                                        ThemeMode.DARK -> Icons.Filled.DarkMode
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        ) {
                                            Text(mode.shortLabel, maxLines = 1)
                                        }
                                    }
                                }

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Warna Dinamis Tema HP", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                                "Sesuaikan palet warna aplikasi dengan wallpaper & tema perangkat Anda"
                                            } else {
                                                "Didukung pada Android 12+; menggunakan tema Navy & Emas standar"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = settings?.dynamicColorEnabled == true,
                                        onCheckedChange = onToggleDynamicColor,
                                        modifier = Modifier.testTag("settings_dynamic_color_switch")
                                    )
                                }

                                if (userRole.canManageSettings() && settings != null) {
                                    HorizontalDivider()
                                    OutlinedTextField(
                                        value = appNameInput,
                                        onValueChange = { appNameInput = it },
                                        label = { Text("Nama Aplikasi") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = qrPrefixInput,
                                        onValueChange = { qrPrefixInput = it },
                                        label = { Text("Prefiks Token QR Code") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Izinkan Registrasi Online", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = settings.allowSelfRegistration,
                                            onCheckedChange = {
                                                onUpdateSettings(settings.copy(allowSelfRegistration = it))
                                            }
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text("Wajib Lunas Sebelum Check-in QR", style = MaterialTheme.typography.bodyMedium)
                                        Switch(
                                            checked = settings.requirePaymentBeforeCheckIn,
                                            onCheckedChange = {
                                                onUpdateSettings(settings.copy(requirePaymentBeforeCheckIn = it))
                                            }
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onUpdateSettings(
                                                settings.copy(
                                                    appName = appNameInput.trim().ifBlank { "Reunion Attend" },
                                                    qrPrefix = qrPrefixInput.trim().ifBlank { "REU1" }
                                                )
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text("Simpan Pengaturan Umum")
                                    }
                                }
                            }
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
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text("Keamanan Akun", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Login sebagai: ${currentUser.fullName} (${userRole.label})",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { showChangePasswordDialog = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Key, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Ubah Kata Sandi Akun")
                                }
                            }
                        }
                    }

                    if (userRole.canManageSettings()) {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, reunionColors.cardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text("Backup & Restore Database", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = settings?.lastBackupAt?.let {
                                            "Backup terakhir: ${Formatters.dateTime(it)}"
                                        } ?: "Belum pernah membuat file cadangan eksternal",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                backupCreateLauncher.launch("reunion_backup_${System.currentTimeMillis()}.json")
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Backup JSON")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                restoreOpenLauncher.launch(arrayOf("application/json", "text/*"))
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Restore")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedTab == 1 && !userRole.canManageUsers() -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionHeader(title = "Keamanan Akun", subtitle = currentUser.email)
                    Button(onClick = { showChangePasswordDialog = true }) {
                        Text("Ubah Kata Sandi")
                    }
                }
            }

            selectedTab == 1 && userRole.canManageUsers() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Kategori & Biaya Registrasi",
                            subtitle = activeEvent?.name ?: "",
                            trailingContent = {
                                Button(onClick = {
                                    editingCategory = null
                                    showCategoryDialog = true
                                }) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Kategori")
                                }
                            }
                        )
                    }
                    items(categories, key = { it.id }) { cat ->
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
                                    Text(cat.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        cat.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (cat.feeAmount == 0L) "Gratis" else Formatters.rupiah(cat.feeAmount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = reunionColors.gold
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingCategory = cat
                                        showCategoryDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Kategori")
                                    }
                                    IconButton(onClick = { onDeleteCategory(cat.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus Kategori", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedTab == 2 && userRole.canManageUsers() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Manajemen Akun & Hak Akses",
                            subtitle = "Kelola Super Admin, Panitia, Petugas QR, dan Peserta",
                            trailingContent = {
                                Button(onClick = {
                                    editingUser = null
                                    showUserDialog = true
                                }) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Akun")
                                }
                            }
                        )
                    }
                    items(users, key = { it.id }) { u ->
                        val roleObj = runCatching { UserRole.valueOf(u.role) }.getOrDefault(UserRole.PESERTA)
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
                                    Text(u.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        u.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusPill(
                                        text = "${roleObj.label}${if (!u.isActive) " (Nonaktif)" else ""}",
                                        containerColor = NavyDeep,
                                        contentColor = reunionColors.gold
                                    )
                                }
                                Row {
                                    IconButton(onClick = {
                                        editingUser = u
                                        showUserDialog = true
                                    }) {
                                        Icon(Icons.Filled.Edit, contentDescription = "Edit Akun")
                                    }
                                    if (u.id != currentUser.id) {
                                        IconButton(onClick = { onDeleteUser(u.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Hapus Akun", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            selectedTab == 3 && userRole.canManageUsers() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        SectionHeader(
                            title = "Audit Log Aktivitas Admin",
                            subtitle = "Rekam jejak seluruh perubahan data & absensi"
                        )
                    }
                    items(activityLogs, key = { it.id }) { log ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, reunionColors.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(log.action, style = MaterialTheme.typography.labelLarge, color = reunionColors.gold)
                                    Text(Formatters.dateTime(log.createdAt), style = MaterialTheme.typography.bodySmall)
                                }
                                Text(log.details, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Oleh: ${log.userName} (${log.userRole})",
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

    if (showCategoryDialog && activeEvent != null) {
        CategoryFormDialog(
            eventId = activeEvent.id,
            existing = editingCategory,
            onDismiss = { showCategoryDialog = false },
            onSave = {
                showCategoryDialog = false
                onSaveCategory(it)
            }
        )
    }

    if (showUserDialog) {
        UserFormDialog(
            existing = editingUser,
            onDismiss = { showUserDialog = false },
            onSave = { id, name, email, pwd, role, active ->
                showUserDialog = false
                onSaveUser(id, name, email, pwd, role, active)
            }
        )
    }

    if (showChangePasswordDialog) {
        var newPwd by remember { mutableStateOf("") }
        var confirmPwd by remember { mutableStateOf("") }
        var showPwd by remember { mutableStateOf(false) }
        var errorMsg by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showChangePasswordDialog = false },
            title = { Text("Ubah Kata Sandi Akun") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan kata sandi baru sesuai keinginan Anda untuk akun ${currentUser.email}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!errorMsg.isNullOrBlank()) {
                        Text(
                            text = errorMsg!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    OutlinedTextField(
                        value = newPwd,
                        onValueChange = { newPwd = it; errorMsg = null },
                        label = { Text("Kata Sandi Baru") },
                        visualTransformation = if (showPwd) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("settings_new_password_input")
                    )
                    OutlinedTextField(
                        value = confirmPwd,
                        onValueChange = { confirmPwd = it; errorMsg = null },
                        label = { Text("Ulangi Kata Sandi Baru") },
                        visualTransformation = if (showPwd) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.testTag("settings_confirm_password_input")
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = showPwd, onCheckedChange = { showPwd = it })
                        Text("Tampilkan kata sandi", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        when {
                            newPwd.isBlank() -> errorMsg = "Kata sandi baru tidak boleh kosong."
                            newPwd != confirmPwd -> errorMsg = "Konfirmasi kata sandi tidak cocok."
                            else -> {
                                showChangePasswordDialog = false
                                onChangePassword(newPwd)
                            }
                        }
                    },
                    modifier = Modifier.testTag("settings_save_password_button")
                ) { Text("Simpan Sandi") }
            },
            dismissButton = {
                TextButton(onClick = { showChangePasswordDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun CategoryFormDialog(
    eventId: String,
    existing: CategoryEntity?,
    onDismiss: () -> Unit,
    onSave: (CategoryEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var fee by remember { mutableStateOf((existing?.feeAmount ?: 200_000L).toString()) }
    var desc by remember { mutableStateOf(existing?.description ?: "") }
    var isVip by remember { mutableStateOf(existing?.isVip ?: false) }
    var isGuest by remember { mutableStateOf(existing?.isInvitedGuest ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Kategori Peserta" else "Edit Kategori") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Kategori *") }, singleLine = true)
                OutlinedTextField(
                    value = fee,
                    onValueChange = { fee = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Biaya Registrasi (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Deskripsi") })
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Kategori VIP")
                    Switch(checked = isVip, onCheckedChange = { isVip = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Tamu Undangan")
                    Switch(checked = isGuest, onCheckedChange = { isGuest = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    onSave(
                        CategoryEntity(
                            id = existing?.id ?: "cat-${UUID.randomUUID().toString().take(8)}",
                            eventId = eventId,
                            name = name.trim(),
                            feeAmount = fee.toLongOrNull() ?: 0L,
                            description = desc.trim(),
                            isVip = isVip,
                            isInvitedGuest = isGuest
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

@Composable
private fun UserFormDialog(
    existing: UserEntity?,
    onDismiss: () -> Unit,
    onSave: (String?, String, String, String?, UserRole, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.fullName ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var password by remember { mutableStateOf("") }
    var role by remember {
        mutableStateOf(
            runCatching { UserRole.valueOf(existing?.role ?: UserRole.ADMIN_PANITIA.name) }
                .getOrDefault(UserRole.ADMIN_PANITIA)
        )
    }
    var isActive by remember { mutableStateOf(existing?.isActive ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Akun Pengguna" else "Edit Akun Pengguna") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap *") }, singleLine = true)
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email *") }, singleLine = true)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (existing == null) "Kata Sandi (default: reuni2026)" else "Kata Sandi Baru (opsional)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
                Text("Hak Akses (Role):", style = MaterialTheme.typography.labelLarge)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    UserRole.entries.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = role == r, onClick = { role = r })
                            Text(r.label)
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Akun Aktif")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && email.isNotBlank(),
                onClick = { onSave(existing?.id, name, email, password.ifBlank { null }, role, isActive) }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
