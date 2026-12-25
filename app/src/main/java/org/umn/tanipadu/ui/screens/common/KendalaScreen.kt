package org.umn.tanipadu.ui.screens.common

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.*
import org.umn.tanipadu.data.*
import org.umn.tanipadu.ui.components.*
import org.umn.tanipadu.ui.theme.TaniTheme
import org.umn.tanipadu.util.Validators

data class KendalaUi(
    val interest: Interest? = null,
    val offer: Offer? = null,
    val alasan: String = "",
    val catatan: String = "",
    val foto: String? = null,
    val gambar: Int? = null,
    val satuan: String = "",
    val noteError: String? = null,
    val photoError: String? = null,
    val valid: Boolean = false,
    val error: String? = null,
    val saving: Boolean = false,
    val sent: Boolean = false,
)

class KendalaViewModel @JvmOverloads constructor(
    savedStateHandle: SavedStateHandle,
    private val repo: TaniRepository = AppGraph.repository,
) : ViewModel() {
    private val interestId: String = savedStateHandle["interestId"] ?: ""
    private val ui = MutableStateFlow(KendalaUi())
    val state: StateFlow<KendalaUi> = combine(ui, repo.interests, repo.offers, repo.currentUserId) { u, interests, offers, userId ->
        val i = interests.firstOrNull { it.id == interestId }
        val o = offers.firstOrNull { it.id == i?.offerId } ?: i?.offerId?.let(repo::orderOffer)
        val me = repo.currentUser()
        val owner = (me?.peran == Role.PEMBELI && i?.pembeliId == userId) || (me?.peran == Role.PENJUAL && o?.penjualId == userId)
        val noteError = Validators.kendalaNote(u.alasan, u.catatan)
        val photoError = Validators.kendalaPhoto(u.alasan, u.foto != null)
        u.copy(interest = i, offer = o, gambar = o?.let { it.foto ?: repo.commodity(it.komoditasId).gambar }, satuan = o?.let { repo.commodity(it.komoditasId).satuan }.orEmpty(), noteError = noteError, photoError = photoError,
            valid = owner && i?.bisaLaporKendala == true && Validators.kendalaReason(u.alasan) == null && noteError == null && photoError == null)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KendalaUi())

    fun setReason(value: String) = ui.update { it.copy(alasan = value, error = null) }
    fun setNote(value: String) = ui.update { it.copy(catatan = value, error = null) }
    fun setPhoto(value: String) = ui.update { it.copy(foto = value, error = null) }
    fun submit() {
        if (ui.value.sent || ui.value.saving) return
        val s = state.value
        if (!s.valid) return
        ui.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val result = repo.reportKendala(interestId, s.alasan, s.catatan, s.foto)
            ui.update { it.copy(saving = false, sent = result == ActionResult.Ok, error = (result as? ActionResult.Error)?.message) }
        }
    }
}

@Composable
fun KendalaScreen(
    onBack: () -> Unit,
    onReported: () -> Unit,
    onOpenCamera: (String) -> Unit,
    fotoResult: String?,
    onFotoConsumed: () -> Unit,
    vm: KendalaViewModel = viewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(fotoResult) {
        fotoResult?.let { vm.setPhoto(it); onFotoConsumed() }
    }
    LaunchedEffect(s.sent) { if (s.sent) onReported() }
    Column(Modifier.fillMaxSize().statusBarsPadding().imePadding()) {
        ScreenHeader("Laporkan Kendala", onBack = onBack)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            s.offer?.let { o ->
                val i = s.interest
                TaniCard(contentPadding = PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        s.gambar?.let {
                            CommodityImage(it, 52.dp, source = s.offer?.fotoUri)
                            Spacer(Modifier.width(12.dp))
                        }
                        Column {
                            Text(o.judul, style = MaterialTheme.typography.titleMedium)
                            if (i != null) Text("${i.jumlah} ${s.satuan} · ${i.status.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            FieldLabel("Apa kendalanya?", required = true)
            Validators.kendalaReasons.forEach { reason ->
                ReasonOption(reason, if (Validators.kendalaNeedsPhoto(reason)) "Foto bukti wajib" else if (reason == "Lainnya") "Catatan wajib diisi" else "Ceritakan kendala pesanan", s.alasan == reason, { vm.setReason(reason) })
            }
            FieldLabel("Catatan", required = s.alasan == "Lainnya")
            TaniTextField(s.catatan, vm::setNote, "Jelaskan kendala yang terjadi", error = s.noteError, showError = true, singleLine = false, minLines = 3, imeAction = ImeAction.Done)
            FieldLabel("Foto bukti", required = Validators.kendalaNeedsPhoto(s.alasan))
            s.foto?.let {
                    CommodityImage(s.gambar ?: org.umn.tanipadu.R.drawable.img_sawah, modifier = Modifier.fillMaxWidth().height(160.dp),
                        shape = MaterialTheme.shapes.medium, source = it, contentDescription = "Foto bukti kendala")
                }
            Spacer(Modifier.height(8.dp))
            SoftButton(if (s.foto == null) "Ambil foto bukti" else "Ambil ulang foto", { s.offer?.let { onOpenCamera(it.komoditasId) } }, icon = Icons.Outlined.PhotoCamera)
            s.photoError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
            if (s.interest != null && s.interest?.bisaLaporKendala != true) Text("Laporan sudah tidak tersedia untuk pesanan ini.", style = MaterialTheme.typography.bodySmall, color = TaniTheme.colors.warning.main, modifier = Modifier.padding(top = 6.dp))
            s.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 6.dp)) }
            Spacer(Modifier.height(16.dp))
        }
        Row(Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SecondaryButton("Batal", onBack, Modifier.weight(1f))
            PrimaryButton("Kirim Laporan", vm::submit, Modifier.weight(1f), enabled = s.valid, loading = s.saving)
        }
    }
}
