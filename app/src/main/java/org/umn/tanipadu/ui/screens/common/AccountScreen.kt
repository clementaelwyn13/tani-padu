package org.umn.tanipadu.ui.screens.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mail
import androidx.compose.material.icons.outlined.Work
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.umn.tanipadu.R
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.flow.stateIn
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.ActionResult
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.data.sync.SyncStatus
import org.umn.tanipadu.ui.components.MessageEffect
import org.umn.tanipadu.ui.components.SyncStatusRow
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.Profile
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.ThemeMode
import org.umn.tanipadu.ui.components.CommodityImage
import org.umn.tanipadu.ui.components.ConfirmSheet
import org.umn.tanipadu.ui.components.RatingBadge
import org.umn.tanipadu.ui.components.StarRow
import org.umn.tanipadu.ui.components.SoftButton
import org.umn.tanipadu.ui.components.IconBadge
import org.umn.tanipadu.ui.components.InitialsAvatar
import org.umn.tanipadu.ui.components.OutlinedToneButton
import org.umn.tanipadu.ui.components.Pill
import org.umn.tanipadu.ui.components.ScreenHeader
import org.umn.tanipadu.ui.components.SectionTitle
import org.umn.tanipadu.ui.components.TaniCard
import org.umn.tanipadu.ui.components.ToneButton
import org.umn.tanipadu.ui.screens.auth.roleTone
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.ui.theme.Tone

data class AccountUi(val resetting: Boolean = false, val message: String? = null, val deleting: Boolean = false)

data class ReviewItem(val id: String, val judul: String, val bintang: Int, val komentar: String, val tanggal: String)

class AccountViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(AccountUi())
    val state: StateFlow<AccountUi> = ui.asStateFlow()
    val syncStatus = repo.syncStatus
    val ratings = repo.ratings
    val reviews: StateFlow<List<ReviewItem>> = kotlinx.coroutines.flow.combine(repo.currentUserId, repo.interests, repo.deliveries) { id, interests, deliveries ->
        val me = id?.let(repo::profile) ?: return@combine emptyList()
        when (me.peran) {
            Role.PENJUAL -> interests.mapNotNull { i ->
                val u = i.ulasan ?: return@mapNotNull null
                val o = repo.orderOffer(i.offerId)?.takeIf { it.penjualId == me.id } ?: return@mapNotNull null
                ReviewItem(i.id, "${o.judul} · ${repo.profile(i.pembeliId)?.namaTampil ?: "Pembeli"}", u.bintangPenjual, u.komentar, u.tanggal)
            }
            Role.LOGISTIK -> deliveries.filter { it.mitraId == me.id }.mapNotNull { d ->
                val i = interests.firstOrNull { it.id == d.interestId } ?: return@mapNotNull null
                val stars = i.ulasan?.bintangMitra ?: return@mapNotNull null
                ReviewItem(i.id, "${d.kode} · ${d.pembeli}", stars, i.ulasan.komentar, i.ulasan.tanggal)
            }
            else -> emptyList()
        }.sortedByDescending { it.tanggal }
    }.stateIn(viewModelScope, kotlinx.coroutines.flow.SharingStarted.WhileSubscribed(5_000), emptyList())

    fun deleteAccount(onDeleted: () -> Unit) {
        if (ui.value.deleting) return
        ui.update { it.copy(deleting = true) }
        viewModelScope.launch {
            when (val result = repo.deleteAccount()) {
                ActionResult.Ok -> {
                    ui.update { it.copy(deleting = false) }
                    onDeleted()
                }
                is ActionResult.Error -> ui.update { it.copy(deleting = false, message = result.message) }
            }
        }
    }

    fun isTester(user: Profile) = repo.isTester(user)

    fun resetDemo() {
        if (ui.value.resetting) return
        ui.update { it.copy(resetting = true) }
        viewModelScope.launch {
            val result = repo.resetDemoData()
            ui.update {
                it.copy(
                    resetting = false,
                    message = if (result is ActionResult.Error) result.message else "Data demo kembali ke awal",
                )
            }
        }
    }

    fun messageShown() = ui.update { it.copy(message = null) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountScreen(
    user: Profile,
    onBack: () -> Unit,
    onEditProfile: () -> Unit,
    onLogout: () -> Unit,
    pendingCount: Int,
    loggingOut: Boolean,
    onAccountDeleted: () -> Unit = {},
    vm: AccountViewModel = viewModel(),
) {
    val ratings by vm.ratings.collectAsStateWithLifecycle()
    val reviews by vm.reviews.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val account by vm.state.collectAsStateWithLifecycle()
    val syncStatus by vm.syncStatus.collectAsStateWithLifecycle(SyncStatus.Loading)
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    MessageEffect(account.message, vm::messageShown)
    val tone = roleTone(user.peran)
    val themeMode by AppGraph.themeMode.collectAsStateWithLifecycle()
    val notificationContext = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val notificationManager = NotificationManagerCompat.from(notificationContext)
    var notificationsEnabled by rememberSaveable { mutableStateOf(notificationManager.areNotificationsEnabled()) }
    DisposableEffect(lifecycle, notificationContext) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) notificationsEnabled = notificationManager.areNotificationsEnabled()
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    var confirmLogout by rememberSaveable { mutableStateOf(false) }
    val wa = user.whatsapp.let { if (it.startsWith("62")) "0" + it.drop(2) else it }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        ScreenHeader("Akun", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            TaniCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.clip(MaterialTheme.shapes.extraLarge).clickable(enabled = user.peran != Role.ADMIN, onClickLabel = "Ubah foto profil", onClick = onEditProfile)) {
                        if (user.fotoProfil != null) {
                            CommodityImage(R.drawable.img_mascot, 64.dp, shape = MaterialTheme.shapes.extraLarge, source = user.fotoProfil, contentDescription = "Foto profil ${user.nama}")
                        } else {
                            InitialsAvatar(user.initials, 64.dp, tone)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(user.nama, style = MaterialTheme.typography.titleLarge)
                        Text(user.namaUsaha, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Pill(user.peran?.label.orEmpty(), tone)
                            if (user.peran != Role.ADMIN) {
                                Pill(user.verifikasi.label, if (user.terverifikasi) TaniTheme.colors.success else TaniTheme.colors.warning)
                            }
                        }
                    }
                }
            }
            if (user.peran == Role.PENJUAL || user.peran == Role.LOGISTIK) {
                SectionTitle("Ulasan")
                TaniCard {
                    RatingBadge(ratings[user.id])
                    if (reviews.isEmpty()) {
                        Text(
                            if (user.peran == Role.PENJUAL) "Ulasan muncul setelah pembeli mengonfirmasi pesanan." else "Ulasan muncul setelah pembeli menilai pengantaranmu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    reviews.take(5).forEach { r ->
                        HorizontalDivider(Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(r.judul, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            StarRow(r.bintang, size = 14.dp)
                        }
                        if (r.komentar.isNotBlank()) {
                            Text(r.komentar, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            SectionTitle("Data profil")
            TaniCard {
                InfoRow(
                    Icons.Outlined.Work,
                    if (user.peran == Role.PENJUAL) "Nama Gapoktan atau usaha" else "Jabatan",
                    if (user.peran == Role.PENJUAL) user.namaUsaha.ifBlank { user.nama } else user.peran?.label.orEmpty(),
                    tone,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow(
                    Icons.Outlined.LocationOn,
                    when (user.peran) {
                        Role.ADMIN -> "Wilayah pantauan"
                        Role.PEMBELI -> "Wilayah Pencarian"
                        Role.PENJUAL -> "Desa"
                        else -> "Wilayah"
                    },
                    user.wilayah.ifBlank { user.desa }.ifBlank { "-" },
                    tone,
                )
                if (user.peran != Role.ADMIN && user.alamat.isNotBlank()) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(Icons.Outlined.Home, "Detail alamat", user.alamat, tone)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow(Icons.Outlined.ChatBubbleOutline, "Nomor WhatsApp", wa.ifBlank { "Belum diisi" }, tone)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoRow(Icons.Outlined.Mail, "Email", user.email, tone)
                if (user.peran != Role.ADMIN) {
                    Spacer(Modifier.height(8.dp))
                    if (user.peran == Role.PEMBELI) {
                        OutlinedToneButton("Ubah Profil", onEditProfile, tone, icon = Icons.Outlined.Edit)
                    } else {
                        ToneButton("Ubah Profil", onEditProfile, tone, icon = Icons.Outlined.Edit)
                    }
                }
            }
            SectionTitle("Tampilan")
            TaniCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Icons.Outlined.DarkMode, TaniTheme.colors.neutral, 36.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Tema aplikasi", style = MaterialTheme.typography.titleSmall)
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    ThemeMode.entries.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = themeMode == m,
                            onClick = { AppGraph.setTheme(m) },
                            shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                            icon = {},
                            label = { Text(m.label, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
            }
            SectionTitle("Data")
            TaniCard {
                Text("Sinkronisasi", style = MaterialTheme.typography.titleSmall)
                SyncStatusRow(syncStatus, Modifier.padding(top = 6.dp))
                if (vm.isTester(user)) {
                    HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                    Text("Akun tester", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Kembalikan semua penawaran, pesanan, dan akun demo ke kondisi awal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
                    )
                    OutlinedToneButton(
                        if (account.resetting) "Mereset data…" else "Reset data demo",
                        { if (!account.resetting) confirmReset = true },
                        TaniTheme.colors.warning,
                        icon = Icons.Outlined.RestartAlt,
                    )
                }
            }
            Row(Modifier.padding(vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Text(
                    if (user.peran == Role.ADMIN) "Akun admin dibuat oleh tim Tani Padu." else "Ganti peran lewat admin Tani Padu.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (!notificationsEnabled) {
                TaniCard {
                    Text("Notifikasi nonaktif", style = MaterialTheme.typography.titleSmall)
                    Text("Aktifkan notifikasi untuk menerima kabar transaksi.", style = MaterialTheme.typography.bodySmall)
                    SoftButton("Buka pengaturan notifikasi", {
                        notificationContext.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, notificationContext.packageName))
                    })
                }
                Spacer(Modifier.height(12.dp))
            }
            OutlinedToneButton(if (loggingOut) "Sedang keluar…" else "Keluar", { if (!loggingOut) confirmLogout = true },
                TaniTheme.colors.danger, icon = Icons.AutoMirrored.Outlined.Logout, height = 48.dp)
            if (user.peran != Role.ADMIN) {
                androidx.compose.material3.TextButton(
                    onClick = { confirmDelete = true },
                    enabled = !account.deleting,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp),
                ) {
                    Text(if (account.deleting) "Menghapus akun…" else "Hapus akun", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmReset) {
        ConfirmSheet(
            title = "Reset data demo?",
            message = "Penawaran, pesanan, pengiriman, dan kendala kembali seperti awal. Akun tester tambahan ikut dihapus. Tidak bisa dibatalkan.",
            confirmText = "Ya, Reset",
            danger = true,
            loading = account.resetting,
            onConfirm = { confirmReset = false; vm.resetDemo() },
            onDismiss = { confirmReset = false },
        )
    }

    if (confirmDelete) {
        ConfirmSheet(
            title = "Hapus akun ini?",
            message = when (user.peran) {
                Role.PENJUAL -> "Akunmu tidak bisa dipakai masuk lagi dan semua penawaranmu ditutup. Riwayat pesanan tetap tersimpan untuk pembeli. Pesanan yang masih berjalan harus selesai dulu."
                Role.LOGISTIK -> "Akunmu tidak bisa dipakai masuk lagi dan tidak menerima tugas baru. Riwayat pengiriman tetap tersimpan. Tugas yang masih berjalan harus selesai dulu."
                else -> "Akunmu tidak bisa dipakai masuk lagi. Riwayat pesanan tetap tersimpan untuk penjual. Pesanan yang masih berjalan harus selesai dulu."
            },
            confirmText = "Ya, Hapus Akun",
            danger = true,
            loading = account.deleting,
            onConfirm = { confirmDelete = false; vm.deleteAccount(onAccountDeleted) },
            onDismiss = { confirmDelete = false },
        )
    }

    if (confirmLogout) {
        ConfirmSheet(
            title = "Keluar dari akun?",
            message = if (pendingCount > 0) "Ada $pendingCount perubahan menunggu sinkron. Antrean tersimpan dan dilanjutkan saat akun ini masuk lagi." else "Kamu perlu masuk lagi dengan email dan kata sandi.",
            confirmText = "Ya, Keluar",
            danger = true,
            loading = loggingOut,
            onConfirm = { confirmLogout = false; onLogout() },
            onDismiss = { confirmLogout = false },
        )
    }
}

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String, tone: Tone) {
    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, tone, 36.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
    }
}
