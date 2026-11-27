package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.export.Formatters
import com.example.data.local.CategoryEntity
import com.example.data.local.EventEntity
import com.example.data.local.ParticipantEntity
import com.example.data.model.ThemeMode
import com.example.ui.components.ParticipantAvatar
import com.example.ui.components.QrCodeImage
import com.example.ui.theme.LocalReunionColors
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.WhitePure

@Composable
fun LoginScreen(
    activeEvent: EventEntity?,
    authError: String?,
    themeMode: ThemeMode,
    onCycleThemeMode: () -> Unit,
    onLogin: (String, String) -> Unit,
    onOpenOnlineRegistration: () -> Unit,
    onChangePasswordByEmail: (String, String, String, (Boolean, String) -> Unit) -> Unit,
    onClearError: () -> Unit
) {
    val reunionColors = LocalReunionColors.current
    var email by remember { mutableStateOf("superadmin@reuni.id") }
    var password by remember { mutableStateOf("reuni2026") }
    var showPassword by remember { mutableStateOf(false) }
    var showChangePwdDialog by remember { mutableStateOf(false) }
    var changePwdFeedback by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = NavyDeep,
                    border = BorderStroke(1.5.dp, reunionColors.gold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.verticalGradient(listOf(NavyDeep, NavyPrimary))
                            )
                            .padding(16.dp)
                    ) {
                        IconButton(
                            onClick = onCycleThemeMode,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .testTag("login_theme_toggle")
                        ) {
                            Icon(
                                imageVector = when (themeMode) {
                                    ThemeMode.SYSTEM -> Icons.Filled.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Filled.LightMode
                                    ThemeMode.DARK -> Icons.Filled.DarkMode
                                },
                                contentDescription = "Mode Tema: ${themeMode.label}",
                                tint = reunionColors.gold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 36.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_welcome_crest),
                                contentDescription = "Lambang Reuni",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(62.dp)
                                    .clip(CircleShape)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "REUNION ATTENDANCE SYSTEM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = reunionColors.gold,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = activeEvent?.name ?: "Reuni Akbar Alumni 2026",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = WhitePure
                                )
                                Text(
                                    text = "${activeEvent?.dateText ?: "-"} • ${activeEvent?.location ?: "-"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WhitePure.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, reunionColors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Masuk ke Sistem",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (!authError.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.ErrorOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Text(
                                        text = authError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = email,
                            onValueChange = {
                                email = it
                                onClearError()
                            },
                            label = { Text("Email Pengguna") },
                            leadingIcon = { Icon(Icons.Filled.Email, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("email_input")
                        )

                        OutlinedTextField(
                            value = password,
                            onValueChange = {
                                password = it
                                onClearError()
                            },
                            label = { Text("Kata Sandi") },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            trailingIcon = {
                                IconButton(onClick = { showPassword = !showPassword }) {
                                    Icon(
                                        imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = "Tampilkan sandi"
                                    )
                                }
                            },
                            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("password_input")
                        )

                        Button(
                            onClick = { onLogin(email, password) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("login_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Filled.Login, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Masuk Sekarang")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = {
                                    changePwdFeedback = null
                                    showChangePwdDialog = true
                                },
                                modifier = Modifier.testTag("login_change_password_button")
                            ) {
                                Icon(Icons.Filled.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Ganti Kata Sandi Akun")
                            }
                        }

                        if (!changePwdFeedback.isNullOrBlank()) {
                            Surface(
                                color = reunionColors.successContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = changePwdFeedback!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = reunionColors.success,
                                    modifier = Modifier.fillMaxWidth().padding(10.dp)
                                )
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = "Akses Demo Cepat (4 Tingkatan Peran):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        val demoRoles = listOf(
                            "Super Admin" to "superadmin@reuni.id",
                            "Admin / Panitia" to "panitia@reuni.id",
                            "Petugas QR" to "petugas@reuni.id",
                            "Peserta" to "rizky.pratama@alumni.id"
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            demoRoles.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    pair.forEach { (label, demoEmail) ->
                                        OutlinedButton(
                                            onClick = {
                                                email = demoEmail
                                                password = "reuni2026"
                                                onLogin(demoEmail, "reuni2026")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("demo_role_${label.lowercase().replace(" ", "_")}"),
                                            shape = MaterialTheme.shapes.small
                                        ) {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = reunionColors.goldContainer,
                    border = BorderStroke(1.dp, reunionColors.gold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenOnlineRegistration() }
                        .testTag("open_online_registration_button")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(reunionColors.gold),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Filled.HowToReg,
                                contentDescription = "Registrasi Online",
                                tint = NavyDeep
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tautan Registrasi Peserta Online",
                                style = MaterialTheme.typography.titleMedium,
                                color = reunionColors.onGoldContainer
                            )
                            Text(
                                text = "Daftar mandiri & langsung dapatkan Nomor Registrasi + Kartu QR Digital",
                                style = MaterialTheme.typography.bodySmall,
                                color = reunionColors.onGoldContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            Icons.Filled.ChevronRight,
                            contentDescription = null,
                            tint = reunionColors.onGoldContainer
                        )
                    }
                }
            }
        }
    }

    if (showChangePwdDialog) {
        ChangeAccountPasswordDialog(
            initialEmail = email,
            onDismiss = { showChangePwdDialog = false },
            onSubmit = { targetEmail, oldPwd, newPwd, onError ->
                onChangePasswordByEmail(targetEmail, oldPwd, newPwd) { ok, msg ->
                    if (ok) {
                        email = targetEmail.trim()
                        password = newPwd
                        changePwdFeedback = msg
                        onClearError()
                        showChangePwdDialog = false
                    } else {
                        onError(msg)
                    }
                }
            }
        )
    }
}

@Composable
private fun ChangeAccountPasswordDialog(
    initialEmail: String,
    onDismiss: () -> Unit,
    onSubmit: (email: String, oldPassword: String, newPassword: String, onError: (String) -> Unit) -> Unit
) {
    var targetEmail by remember { mutableStateOf(initialEmail) }
    var oldPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPasswords by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Ganti Kata Sandi Akun") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan email akun, sandi saat ini, dan kata sandi baru pilihan Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!localError.isNullOrBlank()) {
                    Text(
                        text = localError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = targetEmail,
                    onValueChange = {
                        targetEmail = it
                        localError = null
                    },
                    label = { Text("Email Akun") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("chg_pwd_email_input")
                )
                OutlinedTextField(
                    value = oldPassword,
                    onValueChange = {
                        oldPassword = it
                        localError = null
                    },
                    label = { Text("Kata Sandi Saat Ini") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("chg_pwd_old_input")
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = {
                        newPassword = it
                        localError = null
                    },
                    label = { Text("Kata Sandi Baru (Bebas)") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("chg_pwd_new_input")
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        localError = null
                    },
                    label = { Text("Ulangi Kata Sandi Baru") },
                    visualTransformation = if (showPasswords) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("chg_pwd_confirm_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { showPasswords = !showPasswords }
                ) {
                    Checkbox(
                        checked = showPasswords,
                        onCheckedChange = { showPasswords = it }
                    )
                    Text(
                        text = "Tampilkan kata sandi",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting,
                onClick = {
                    when {
                        targetEmail.isBlank() -> localError = "Email akun wajib diisi."
                        oldPassword.isBlank() -> localError = "Kata sandi saat ini wajib diisi."
                        newPassword.isBlank() -> localError = "Kata sandi baru tidak boleh kosong."
                        newPassword != confirmPassword -> localError = "Konfirmasi kata sandi tidak cocok."
                        else -> {
                            isSubmitting = true
                            onSubmit(targetEmail, oldPassword, newPassword) { errMsg ->
                                isSubmitting = false
                                localError = errMsg
                            }
                        }
                    }
                },
                modifier = Modifier.testTag("chg_pwd_submit_button")
            ) {
                Text(if (isSubmitting) "Menyimpan..." else "Simpan Sandi")
            }
        },
        dismissButton = {
            TextButton(
                enabled = !isSubmitting,
                onClick = onDismiss,
                modifier = Modifier.testTag("chg_pwd_cancel_button")
            ) {
                Text("Batal")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnlineRegistrationScreen(
    activeEvent: EventEntity?,
    categories: List<CategoryEntity>,
    registeredParticipant: ParticipantEntity?,
    onBack: () -> Unit,
    onSubmit: (
        fullName: String,
        batch: String,
        graduationYear: String,
        classOrMajor: String,
        whatsapp: String,
        email: String,
        address: String,
        job: String,
        category: CategoryEntity,
        isConfirmed: Boolean,
        photoUri: String?,
        customPassword: String?
    ) -> Unit,
    onDownloadPng: (ParticipantEntity) -> Unit,
    onDownloadPdf: (ParticipantEntity) -> Unit,
    onSendWhatsApp: (ParticipantEntity) -> Unit
) {
    BackHandler(onBack = onBack)
    val reunionColors = LocalReunionColors.current

    var fullName by remember { mutableStateOf("") }
    var batch by remember { mutableStateOf("") }
    var graduationYear by remember { mutableStateOf("") }
    var classOrMajor by remember { mutableStateOf("") }
    var whatsapp by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var job by remember { mutableStateOf("") }
    var customPassword by remember { mutableStateOf("") }
    var showRegPassword by remember { mutableStateOf(false) }
    var selectedCategory by remember(categories) { mutableStateOf(categories.firstOrNull()) }
    var isConfirmed by remember { mutableStateOf(true) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) photoUri = uri
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Registrasi Peserta Online") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("reg_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (registeredParticipant != null) {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.5.dp, reunionColors.gold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Filled.Verified,
                                contentDescription = null,
                                tint = reunionColors.success,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Pendaftaran Berhasil!",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Nomor Registrasi: ${registeredParticipant.registrationNumber} • Antrean #${registeredParticipant.queueNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                color = reunionColors.gold
                            )
                            ParticipantAvatar(
                                fullName = registeredParticipant.fullName,
                                photoUri = registeredParticipant.photoUri,
                                size = 72.dp
                            )
                            Text(
                                text = registeredParticipant.fullName,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Angkatan ${registeredParticipant.batch} • ${registeredParticipant.categoryName}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            QrCodeImage(token = registeredParticipant.qrToken, size = 190.dp)
                            Text(
                                text = "Akun peserta otomatis aktif menggunakan email ${registeredParticipant.email} (gunakan sandi yang Anda buat, atau 'reuni2026' jika dikosongkan).",
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onDownloadPng(registeredParticipant) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.Image, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Kartu PNG")
                                }
                                Button(
                                    onClick = { onDownloadPdf(registeredParticipant) },
                                    modifier = Modifier.weight(1f).height(48.dp)
                                ) {
                                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unduh PDF")
                                }
                            }
                            OutlinedButton(
                                onClick = { onSendWhatsApp(registeredParticipant) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Bagikan Kartu ke WhatsApp")
                            }
                        }
                    }
                } else {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = NavyDeep,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = activeEvent?.name ?: "Reuni Akbar Alumni",
                                style = MaterialTheme.typography.titleLarge,
                                color = WhitePure
                            )
                            Text(
                                text = "Batas Pendaftaran: ${activeEvent?.registrationDeadline ?: "-"} • Lokasi: ${activeEvent?.location ?: "-"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = reunionColors.gold
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ParticipantAvatar(
                            fullName = fullName.ifBlank { "Peserta" },
                            photoUri = photoUri?.toString(),
                            size = 64.dp
                        )
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Unggah Foto Profil (Opsional)")
                        }
                    }

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Nama Lengkap *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_name_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = batch,
                            onValueChange = { batch = it },
                            label = { Text("Angkatan *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("reg_batch_input")
                        )
                        OutlinedTextField(
                            value = graduationYear,
                            onValueChange = { graduationYear = it },
                            label = { Text("Tahun Lulus") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = classOrMajor,
                        onValueChange = { classOrMajor = it },
                        label = { Text("Kelas / Jurusan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = whatsapp,
                        onValueChange = { whatsapp = it },
                        label = { Text("Nomor WhatsApp * (cth: 62812...)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_wa_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("reg_email_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Alamat Domisili") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = job,
                        onValueChange = { job = it },
                        label = { Text("Instansi / Pekerjaan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = customPassword,
                        onValueChange = { customPassword = it },
                        label = { Text("Buat Kata Sandi Akun (opsional, default: reuni2026)") },
                        trailingIcon = {
                            IconButton(onClick = { showRegPassword = !showRegPassword }) {
                                Icon(
                                    imageVector = if (showRegPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = "Tampilkan sandi"
                                )
                            }
                        },
                        visualTransformation = if (showRegPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = "Pilih Kategori Peserta",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        categories.forEach { cat ->
                            val selected = selectedCategory?.id == cat.id
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.5.dp,
                                    if (selected) reunionColors.gold else reunionColors.cardBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { selectedCategory = cat }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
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
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (cat.feeAmount == 0L) "Gratis" else Formatters.rupiah(cat.feeAmount),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = reunionColors.gold
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Konfirmasi Keikutsertaan", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Saya menyatakan siap hadir pada acara reuni ini",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = isConfirmed, onCheckedChange = { isConfirmed = it })
                    }

                    Button(
                        onClick = {
                            selectedCategory?.let { cat ->
                                onSubmit(
                                    fullName, batch, graduationYear, classOrMajor,
                                    whatsapp, email, address, job, cat, isConfirmed, photoUri?.toString(),
                                    customPassword.ifBlank { null }
                                )
                            }
                        },
                        enabled = selectedCategory != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("reg_submit_button")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Kirim Pendaftaran & Buat QR Code")
                    }
                }
            }
        }
    }
}
