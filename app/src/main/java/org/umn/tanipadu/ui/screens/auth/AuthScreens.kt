package org.umn.tanipadu.ui.screens.auth

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SignalWifiStatusbarConnectedNoInternet4
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role as SemanticsRole
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import org.umn.tanipadu.R
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.PriceSummary
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.documentName
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.data.VerificationStatus
import org.umn.tanipadu.ui.components.CommodityImage
import org.umn.tanipadu.ui.components.DotsIndicator
import org.umn.tanipadu.ui.components.FieldLabel
import org.umn.tanipadu.ui.components.InfoBanner
import org.umn.tanipadu.ui.components.LogoMark
import org.umn.tanipadu.ui.components.MapUnavailable
import org.umn.tanipadu.ui.components.PriceSourceCaption
import org.umn.tanipadu.ui.components.MapPin
import org.umn.tanipadu.ui.components.PasswordField
import org.umn.tanipadu.ui.components.PrimaryButton
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SecondaryButton
import org.umn.tanipadu.ui.components.SmallChip
import org.umn.tanipadu.ui.components.StepProgress
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.components.TaniMap
import org.umn.tanipadu.ui.components.TaniTextField
import org.umn.tanipadu.ui.components.showError
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.Tone
import org.umn.tanipadu.util.rupiah
import androidx.compose.foundation.Canvas
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import org.umn.tanipadu.ui.components.AdilLabel
import org.umn.tanipadu.ui.components.PriceWeekTrend
import org.umn.tanipadu.ui.theme.PillShape
import org.umn.tanipadu.ui.theme.angka

@Composable
private fun AuthColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        content = content,
    )
}

@Composable
private fun FooterLink(prefix: String, link: String, onClick: () -> Unit) {
    Text(
        buildAnnotatedString {
            append(prefix)
            withStyle(SpanStyle(color = MaterialTheme.colorScheme.secondary)) { append(link) }
        },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick)
            .padding(12.dp),
    )
}

@Composable
private fun AuthTitle(title: String, subtitle: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 24.dp)) {
        LogoMark(48.dp)
        Spacer(Modifier.width(14.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
    Text(
        subtitle,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
    )
}

private data class Slide(val title: String, val body: String)

private val slides = listOf(
    Slide("Harga pasar, tiap hari", "Adil Price dari PIHPS BI, Bapanas, dan Info Pangan Jakarta."),
    Slide("Jual sebelum panen", "Pembeli bisa pesan dari jauh hari."),
    Slide("Langsung ke dapur UMKM", "Mitra Logistik jemput dari Gapoktan."),
)

@Composable
fun OnboardingScreen(onLogin: () -> Unit, onRegister: () -> Unit) {
    val pager = rememberPagerState { slides.size }
    val homePrices by AppGraph.repository.hargaState.collectAsStateWithLifecycle()
    AuthColumn {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
            LogoMark(36.dp)
            Spacer(Modifier.width(10.dp))
            Text("Tani Padu", style = MaterialTheme.typography.titleLarge)
        }
        HorizontalPager(pager, Modifier.weight(1f).padding(top = 12.dp)) { page ->
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f, fill = false).aspectRatio(1.05f)) {
                    SlideIllustration(page, homePrices.summaries.firstOrNull { it.commodity.id == "cabai" })
                }
                Text(
                    slides[page].title,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.padding(top = 24.dp),
                )
                Text(
                    slides[page].body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        Box(Modifier.fillMaxWidth().padding(vertical = 20.dp), contentAlignment = Alignment.Center) {
            DotsIndicator(pager.currentPage, slides.size)
        }
        PrimaryButton("Masuk", onLogin)
        Spacer(Modifier.height(12.dp))
        SecondaryButton("Daftar", onRegister)
    }
}

@Composable
private fun SlideIllustration(page: Int, price: PriceSummary?) {
    val shape = MaterialTheme.shapes.large
    when (page) {
        0 -> Box(Modifier.fillMaxSize().clip(shape)) {
            Image(
                painterResource(R.drawable.img_sawah),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
            Box(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                TaniCard(contentPadding = PaddingValues(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CommodityImage(R.drawable.img_cabai, 44.dp, shape = CircleShape)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            AdilLabel(text = "Adil Price · Cabai")
                            Text(
                                price?.let { "${it.hargaHariIni.rupiah()}/${it.commodity.satuan}" } ?: "Memuat harga",
                                style = MaterialTheme.typography.titleLarge.angka(),
                            )
                        }
                        price?.let { PriceWeekTrend(it) }
                    }
                }
            }
        }
        1 -> Box(
            Modifier
                .fillMaxSize()
                .clip(shape)
                .background(TaniTheme.colors.success.container)
                .padding(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(SampleData.commodities.take(2), SampleData.commodities.slice(2..3)).forEach { row ->
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c ->
                            Box(Modifier.weight(1f).fillMaxSize()) {
                                CommodityImage(c.gambar, modifier = Modifier.fillMaxSize(), shape = MaterialTheme.shapes.medium, source = c.gambarUrl)
                                Box(Modifier.align(Alignment.BottomStart).padding(8.dp)) {
                                    SmallChip(c.namaPendek, Tone(MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.surface, MaterialTheme.colorScheme.onSurface))
                                }
                            }
                        }
                    }
                }
            }
        }
        else -> RouteIllustration(Modifier.fillMaxSize().clip(shape))
    }
}

@Composable
private fun RouteIllustration(modifier: Modifier) {
    val field = TaniTheme.colors.success.container
    val contour = TaniTheme.colors.success.main.copy(alpha = 0.18f)
    val path = TaniTheme.colors.harvest.main
    Box(modifier.background(field)) {
        Canvas(Modifier.matchParentSize()) {
            val gap = 22.dp.toPx()
            var y = -size.height * 0.2f
            while (y < size.height * 1.2f) {
                val p = Path().apply {
                    moveTo(0f, y)
                    cubicTo(size.width * 0.3f, y - 30.dp.toPx(), size.width * 0.7f, y + 30.dp.toPx(), size.width, y)
                }
                drawPath(p, contour, style = Stroke(1.5.dp.toPx()))
                y += gap
            }
            val route = Path().apply {
                moveTo(size.width * 0.24f, size.height * 0.30f)
                cubicTo(size.width * 0.70f, size.height * 0.28f, size.width * 0.20f, size.height * 0.72f, size.width * 0.74f, size.height * 0.70f)
            }
            drawPath(route, path, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 14f))))
        }
        RouteStop("Gapoktan Rajeg", true, Modifier.align(BiasAlignment(-0.52f, -0.62f)))
        RouteStop("Katering Barokah", false, Modifier.align(BiasAlignment(0.48f, 0.62f)))
    }
}

@Composable
private fun RouteStop(label: String, origin: Boolean, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        if (origin) {
            LogoMark(48.dp)
        } else {
            Box(
                Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(TaniTheme.colors.harvest.main),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Outlined.Storefront, null, tint = TaniTheme.colors.harvest.onMain, modifier = Modifier.size(26.dp))
            }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier
                .padding(top = 6.dp)
                .clip(PillShape)
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun LoginScreen(onLoggedIn: (String) -> Unit, onRegister: () -> Unit, vm: LoginViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(s.navigateTo) {
        s.navigateTo?.let { onLoggedIn(it); vm.onNavigated() }
    }

    AuthColumn {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            AuthTitle("Masuk ke Tani Padu", "Masuk untuk melihat harga dan penawaran panen.")
            FieldLabel("Email", required = true)
            TaniTextField(
                s.email.value, vm::onEmail, "contoh@email.com", enabled = !s.loading,
                error = s.emailError, showError = s.email.showError, onTouched = vm::touchEmail,
                leadingIcon = Icons.Outlined.Mail, keyboardType = KeyboardType.Email,
            )
            FieldLabel("Kata Sandi", required = true)
            PasswordField(
                s.password.value, vm::onPassword, "Masukkan kata sandi", enabled = !s.loading,
                error = s.passwordError, showError = s.password.showError, onTouched = vm::touchPassword,
                leadingIcon = Icons.Outlined.Lock,
            )
            TextButton(onClick = vm::openRecovery, enabled = !s.loading, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text("Lupa kata sandi?", color = MaterialTheme.colorScheme.secondary)
            }
            AnimatedContent(s.error, label = "loginError") { err ->
                if (err != null) InfoBanner(err, TaniTheme.colors.danger, Icons.Outlined.ErrorOutline, Modifier.padding(bottom = 12.dp))
            }
            PrimaryButton("Masuk", vm::submit, enabled = s.canSubmit, loading = s.loading)
        }
        FooterLink("Belum punya akun? ", "Daftar", onRegister)
    }

    s.recovery?.let { recovery ->
        val finished = recovery.step == RecoveryStep.COMPLETE
        AlertDialog(
            onDismissRequest = vm::closeRecovery,
            icon = { Icon(Icons.Outlined.Lock, null) },
            title = { Text("Atur ulang kata sandi") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    when {
                        !recovery.available -> Text("Reset kata sandi hanya tersedia saat online dengan akun server.")
                        finished -> Text("Kata sandi berhasil diperbarui. Gunakan kata sandi baru saat masuk.")
                        recovery.step == RecoveryStep.EMAIL -> {
                            Text("Masukkan email akun untuk menerima kode pemulihan.")
                            TaniTextField(
                                recovery.email.value, vm::recoveryEmail, "Email akun",
                                error = recovery.emailError, showError = recovery.email.showError,
                                enabled = !recovery.loading, keyboardType = KeyboardType.Email,
                            )
                        }
                        else -> {
                            Text("Jika akun terdaftar, kode pemulihan dikirim ke ${recovery.email.value}.")
                            TaniTextField(
                                recovery.code.value, vm::recoveryCode, "Kode 6 digit",
                                error = recovery.codeError, showError = recovery.code.showError,
                                enabled = !recovery.loading, keyboardType = KeyboardType.Number,
                            )
                            PasswordField(
                                recovery.password.value, vm::recoveryPassword, "Kata sandi baru",
                                error = recovery.passwordError, showError = recovery.password.showError,
                                onTouched = {}, leadingIcon = Icons.Outlined.Lock, enabled = !recovery.loading,
                            )
                            TextButton(onClick = vm::retryRecovery, enabled = !recovery.loading) {
                                Text("Ganti email atau minta kode lagi")
                            }
                        }
                    }
                    recovery.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                if (finished || !recovery.available) TextButton(onClick = vm::closeRecovery) { Text("Tutup") }
                else PrimaryButton(
                    if (recovery.step == RecoveryStep.EMAIL) "Kirim kode" else "Simpan kata sandi",
                    vm::submitRecovery, modifier = Modifier.fillMaxWidth(), enabled = recovery.canSubmit, loading = recovery.loading,
                )
            },
            dismissButton = {
                if (recovery.available && !finished) TextButton(onClick = vm::closeRecovery, enabled = !recovery.loading) { Text("Batal") }
            },
        )
    }
}

@Composable
fun RegisterScreen(onRegistered: () -> Unit, onLogin: () -> Unit, vm: RegisterViewModel = viewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(s.done) {
        if (s.done) { onRegistered(); vm.onNavigated() }
    }

    AuthColumn {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            StepProgress(1)
            AuthTitle("Daftar Akun Tani Padu", "Buat akun untuk mulai memakai Tani Padu.")
            FieldLabel("Nama Lengkap", required = true)
            TaniTextField(
                s.nama.value, vm::onNama, "Masukkan nama lengkap", enabled = !s.loading,
                error = s.namaError, showError = s.nama.showError, onTouched = vm::touchNama,
                leadingIcon = Icons.Outlined.Person,
            )
            FieldLabel("Email", required = true)
            TaniTextField(
                s.email.value, vm::onEmail, "contoh@email.com", enabled = !s.loading,
                error = s.emailError, showError = s.email.showError, onTouched = vm::touchEmail,
                leadingIcon = Icons.Outlined.Mail, keyboardType = KeyboardType.Email,
            )
            FieldLabel("Kata Sandi", required = true)
            PasswordField(
                s.password.value, vm::onPassword, "Minimal 8 karakter", enabled = !s.loading,
                error = s.passwordError, showError = s.password.showError, onTouched = vm::touchPassword,
                leadingIcon = Icons.Outlined.Lock,
                supporting = "Minimal 8 karakter",
            )
            AnimatedContent(s.error, label = "registerError") { err ->
                if (err != null) InfoBanner(err, TaniTheme.colors.danger, Icons.Outlined.ErrorOutline, Modifier.padding(top = 12.dp))
            }
            Spacer(Modifier.height(24.dp))
        }
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Daftar", vm::submit, enabled = s.canSubmit, loading = s.loading)
        Spacer(Modifier.height(12.dp))
        FooterLink("Sudah punya akun? ", "Masuk", onLogin)
    }
}

private data class RoleOption(val role: Role, val desc: String, val icon: ImageVector)

private val roleOptions = listOf(
    RoleOption(Role.PENJUAL, "Petani atau Gapoktan yang menjual hasil panen", Icons.Outlined.Spa),
    RoleOption(Role.PEMBELI, "UMKM pangan: warung, katering, pedagang pasar", Icons.Outlined.Storefront),
    RoleOption(Role.LOGISTIK, "Mengatur penjemputan dan pengiriman", Icons.Outlined.LocalShipping),
)

@Composable
fun roleTone(role: Role?): Tone = when (role) {
    Role.PENJUAL, null -> TaniTheme.colors.success
    Role.PEMBELI -> TaniTheme.colors.info
    Role.LOGISTIK -> TaniTheme.colors.logistik
    Role.ADMIN -> TaniTheme.colors.admin
}

@Composable
fun RolePickerScreen(onChosen: () -> Unit, vm: RoleViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    val selected = state.selected
    LaunchedEffect(state.done) { if (state.done) onChosen() }
    AuthColumn {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            StepProgress(2)
            Text("Mau pakai Tani Padu sebagai apa?", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 24.dp))
            Text(
                "Dipilih sekali, nggak bisa diganti sendiri.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
            )
            roleOptions.forEach { opt ->
                val isSel = opt.role == selected
                val tone = roleTone(opt.role)
                TaniCard(
                    highlighted = isSel,
                    tone = if (isSel) tone.copy(container = tone.container.copy(alpha = 0.5f)) else null,
                    modifier = Modifier.padding(bottom = 12.dp).selectable(
                        selected = isSel,
                        role = SemanticsRole.RadioButton,
                        onClick = { vm.select(opt.role) },
                    ),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.small).background(tone.container), contentAlignment = Alignment.Center) {
                            Icon(opt.icon, null, tint = tone.main)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(opt.role.label, style = MaterialTheme.typography.titleMedium)
                            Text(opt.desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (isSel) {
                            Icon(Icons.Filled.CheckCircle, null, tint = tone.main, modifier = Modifier.size(26.dp))
                        } else {
                            Box(Modifier.size(24.dp).border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        PrimaryButton("Lanjut", vm::confirm, enabled = selected != null, loading = state.saving)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileFormScreen(
    editMode: Boolean,
    onBack: () -> Unit,
    onDone: () -> Unit,
    onOpenCamera: () -> Unit,
    fotoResult: String?,
    onFotoConsumed: () -> Unit,
    vm: ProfileFormViewModel = viewModel(),
) {
    LaunchedEffect(Unit) { vm.start(editMode) }
    val s by vm.state.collectAsStateWithLifecycle()
    val pickDocuments = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments(), vm::uploadDocuments)
    val fotoProfil = s.fotoProfil
    val context = LocalContext.current
    val gpsPermissions = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) vm.detectLocation() else vm.locationPermissionDenied()
    }
    fun requestLocation() {
        if (gpsPermissions.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }) {
            vm.detectLocation()
        } else {
            locationPermission.launch(gpsPermissions)
        }
    }
    LaunchedEffect(fotoResult) {
        fotoResult?.let {
            vm.setFotoProfil(it)
            onFotoConsumed()
        }
    }

    LaunchedEffect(s.done) { if (s.done) onDone() }

    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        if (!editMode && !s.wajibUnggahUlang) StepProgress(3, Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp))
        ScreenHeader(
            if (editMode) "Ubah Profil" else "Lengkapi Profil",
            if (editMode) "Perbarui data akunmu" else "Langkah terakhir sebelum mulai",
            onBack = onBack,
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(96.dp)
                        .clip(CircleShape)
                        .background(roleTone(s.role).container)
                        .clickable(enabled = !s.saving, onClickLabel = "Ambil foto profil", onClick = onOpenCamera),
                    contentAlignment = Alignment.Center,
                ) {
                    if (fotoProfil != null) {
                        CommodityImage(R.drawable.img_mascot, modifier = Modifier.fillMaxSize(), shape = CircleShape, source = fotoProfil, contentDescription = "Foto profil")
                    } else {
                        Icon(Icons.Outlined.CameraAlt, null, tint = roleTone(s.role).main, modifier = Modifier.size(32.dp))
                    }
                }
                TextButton(onClick = onOpenCamera, enabled = !s.saving) {
                    Text(if (s.fotoProfil != null) "Ambil ulang foto profil" else "Tambah foto profil", color = MaterialTheme.colorScheme.secondary)
                }
                if (s.fotoProfil != null) TextButton(onClick = vm::removeFotoProfil, enabled = !s.saving) {
                    Text("Hapus foto profil", color = MaterialTheme.colorScheme.error)
                }
            }
            FieldLabel(s.namaUsahaLabel, required = true)
            TaniTextField(
                s.namaUsaha.value, vm::onNamaUsaha,
                when (s.role) {
                    Role.PENJUAL -> "Contoh: Gapoktan Sumber Tani"
                    Role.LOGISTIK -> "Contoh: Mitra Tani Padu"
                    else -> "Contoh: Pembeli Hasil Tani"
                },
                error = s.namaUsahaError, showError = s.namaUsaha.showError || s.triedSubmit, onTouched = vm::touchNamaUsaha,
                leadingIcon = Icons.Outlined.Groups,
            )
            FieldLabel("Nomor WhatsApp", required = true)
            TaniTextField(
                s.noWa.value, vm::onNoWa, "0812 xxxx xxxx",
                error = s.noWaError, showError = s.noWa.showError || s.triedSubmit, onTouched = vm::touchNoWa,
                leadingIcon = Icons.Outlined.ChatBubbleOutline, keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done,
                supporting = "Terlihat pihak lain setelah tawaran diterima",
            )
            FieldLabel("Lokasi", required = true)
            TaniCard(contentPadding = PaddingValues(0.dp)) {
                Box {
                    val pin = s.lokasi?.let { MapPin("profil", it.desa, it.gpsLat ?: it.lat, it.gpsLng ?: it.lng) }
                    if (pin == null) MapUnavailable(null, "Pilih desa atau deteksi lokasi.")
                    else TaniMap(120.dp, listOf(pin))
                    if (s.detectingLocation) {
                        Box(Modifier.matchParentSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Mencari lokasi GPS…", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.lokasi?.desa ?: "Lokasi belum ditentukan", style = MaterialTheme.typography.titleSmall)
                        Text(
                            when { s.lokasi == null -> "Ketuk Deteksi atau pilih manual"; s.lokasi!!.dariGps -> "Terdeteksi dari GPS"; else -> "Dipilih dari daftar desa" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    TextButton(onClick = { vm.openLocationPicker(true) }) { Text("Ubah", color = MaterialTheme.colorScheme.secondary) }
                }
                if (s.lokasi == null) {
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
                        SecondaryButton("Deteksi lokasi saya", ::requestLocation, icon = Icons.Outlined.MyLocation, enabled = !s.detectingLocation)
                    }
                }
            }
            s.locationMessage?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp))
            }
            if (s.triedSubmit && s.lokasiError != null) {
                Text(s.lokasiError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp, top = 4.dp))
            }
            FieldLabel("Detail alamat", required = true)
            TaniTextField(
                s.alamat.value, vm::onAlamat, "Contoh: Jl. Raya Rajeg No. 12, RT 03/RW 02, dekat masjid",
                error = s.alamatError, showError = s.alamat.showError || s.triedSubmit, onTouched = vm::touchAlamat,
                supporting = "Dipakai Mitra Logistik saat menjemput atau mengantar",
                singleLine = false, minLines = 2, imeAction = ImeAction.Done,
            )
            if (s.wajibUnggahUlang) {
                InfoBanner("Dokumen ditolak. Unggah yang baru.", TaniTheme.colors.warning, Icons.Outlined.Info)
            }
            FieldLabel("Dokumen verifikasi (dicek admin)", required = !editMode || s.wajibUnggahUlang)
            DocumentUpload(s.dokumen.map(::documentName), s.uploading, s.dokumenLabel,
                { pickDocuments.launch(arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")) }, vm::removeDocuments)
            Spacer(Modifier.height(16.dp))
            Spacer(Modifier.height(16.dp))
        }
        s.saveError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 24.dp))
        }
        Box(Modifier.navigationBarsPadding().padding(24.dp)) {
            PrimaryButton(if (editMode) "Simpan Perubahan" else "Simpan dan Mulai", vm::submit, enabled = s.canSubmit, loading = s.saving)
        }
    }

    if (s.showLocationPicker) {
        ModalBottomSheet(onDismissRequest = { vm.openLocationPicker(false) }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surface) {
            Column(Modifier.navigationBarsPadding()) {
                Text("Pilih lokasi", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
                Box(Modifier.padding(24.dp)) {
                    SecondaryButton("Deteksi lokasi saya (GPS)", { vm.openLocationPicker(false); requestLocation() }, icon = Icons.Outlined.MyLocation)
                }
                TaniTextField(
                    s.cariLokasi, vm::onCariLokasi, "Cari desa atau kecamatan",
                    modifier = Modifier.padding(horizontal = 24.dp),
                    leadingIcon = Icons.Outlined.Search, imeAction = ImeAction.Search,
                    supporting = "GPS kurang tepat? Ketik nama desamu di sini",
                )
                val hasilCari = SampleData.wilayahDesa.withIndex().filter { it.value.first.contains(s.cariLokasi.trim(), ignoreCase = true) }
                if (hasilCari.isEmpty()) {
                    Text(
                        "Desa \"${s.cariLokasi.trim()}\" belum ada di daftar. Pilih desa terdekat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                }
                LazyColumn(Modifier.heightIn(max = 360.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                    items(hasilCari, key = { it.value.first }) { (i, location) ->
                        val desa = location.first
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .animateItem()
                                .clickable { vm.pickLocation(i) }
                                .padding(horizontal = 24.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Outlined.LocationOn, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(12.dp))
                            Text(desa, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (s.lokasi?.desa == desa) Icon(Icons.Filled.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentUpload(dokumen: List<String>, uploading: Boolean, label: String, onUpload: () -> Unit, onRemove: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    if (dokumen.isEmpty()) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(TaniTheme.colors.success.container.copy(alpha = 0.4f))
                .drawDashedBorder(primary)
                .clickable(enabled = !uploading, onClick = onUpload)
                .padding(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (uploading) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Outlined.CloudUpload, null, tint = primary)
                }
                Spacer(Modifier.width(10.dp))
                Text(if (uploading) "Mengunggah dokumen…" else label, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.titleSmall)
            }
        }
    } else {
        TaniCard(contentPadding = PaddingValues(16.dp)) {
            dokumen.forEach { d ->
                Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Description, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(d, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Icon(Icons.Filled.CheckCircle, null, tint = TaniTheme.colors.success.main, modifier = Modifier.size(18.dp))
                }
            }
            TextButton(onClick = onRemove, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Outlined.Close, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ganti dokumen")
            }
        }
    }
}

private fun Modifier.drawDashedBorder(color: Color): Modifier = drawBehind {
    drawRoundRect(
        color = color,
        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))),
        cornerRadius = CornerRadius(14.dp.toPx()),
    )
}

@Composable
fun VerificationScreen(user: Profile, onContinue: () -> Unit, onReupload: () -> Unit, onLogout: () -> Unit) {
    if (user.diblokir) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            ScreenHeader("Akun diblokir")
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Pembukaan blokir ditangani admin Tani Padu.", style = MaterialTheme.typography.bodyMedium)
                PrimaryButton("Keluar", onLogout)
            }
        }
        return
    }
    val ditolak = user.verifikasi == VerificationStatus.DITOLAK
    val tone = if (ditolak) TaniTheme.colors.danger else TaniTheme.colors.success
    val aksi = when (user.peran) {
        Role.PENJUAL -> "Jual Panen"
        Role.LOGISTIK -> "Menerima tugas antar"
        else -> "Ajukan Minat"
    }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader("Verifikasi Akun", if (ditolak) "Dokumen perlu diperbaiki" else "Dokumen sedang dicek admin")
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Box(Modifier.size(96.dp).clip(CircleShape).background(tone.container), contentAlignment = Alignment.Center) {
                Icon(if (ditolak) Icons.Outlined.ErrorOutline else Icons.Outlined.Shield, null, tint = tone.main, modifier = Modifier.size(44.dp))
            }
            Text(
                if (ditolak) "Dokumen perlu diunggah ulang" else "Akun sedang diverifikasi",
                style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp),
            )
            Text(
                if (ditolak) "Foto dokumen kurang jelas. Unggah ulang."
                else "Sambil menunggu, harga dan Pasar sudah bisa dibuka.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
            TaniCard {
                CheckRow("Profil tersimpan", "Nama usaha, WhatsApp, dan lokasi", TaniTheme.colors.success, Icons.Filled.CheckCircle)
                val files = user.verificationFiles
                if (files.isNotEmpty()) {
                    CheckRow("Dokumen tersimpan", files.joinToString(", ", transform = ::documentName), TaniTheme.colors.success, Icons.Filled.CheckCircle)
                } else {
                    CheckRow("Berkas belum tersedia", "Tambahkan dokumen di Ubah Profil.", TaniTheme.colors.warning, Icons.Outlined.Info)
                }
                if (ditolak) {
                    CheckRow("Diperiksa admin", "Ditolak · unggah ulang dokumen", TaniTheme.colors.danger, Icons.Outlined.ErrorOutline)
                } else {
                    CheckRow("Diperiksa admin", "Menunggu pemeriksaan", TaniTheme.colors.warning, Icons.Outlined.Schedule)
                }
            }
            Spacer(Modifier.height(12.dp))
            InfoBanner("$aksi aktif setelah akun disetujui", TaniTheme.colors.warning, Icons.Outlined.Info)
        }
        Box(Modifier.padding(horizontal = 24.dp).padding(top = 12.dp)) {
            if (ditolak) {
                PrimaryButton("Unggah Ulang Dokumen", onReupload)
            } else {
                PrimaryButton("Lanjut ke Beranda", onContinue)
            }
        }
        TextButton(onClick = onLogout, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Text("Keluar", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun CheckRow(title: String, subtitle: String, tone: Tone, icon: ImageVector) {
    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tone.main, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = if (tone == TaniTheme.colors.success) MaterialTheme.colorScheme.onSurfaceVariant else tone.main)
        }
    }
}
