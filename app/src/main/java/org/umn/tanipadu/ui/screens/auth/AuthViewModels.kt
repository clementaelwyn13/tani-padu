package org.umn.tanipadu.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.umn.tanipadu.data.ActionResult
import org.umn.tanipadu.data.AppGraph
import org.umn.tanipadu.data.Role
import org.umn.tanipadu.data.SampleData
import org.umn.tanipadu.data.TaniRepository
import org.umn.tanipadu.data.VerificationStatus
import org.umn.tanipadu.ui.components.FieldState
import org.umn.tanipadu.ui.navigation.Routes
import org.umn.tanipadu.util.Validators

enum class RecoveryStep { EMAIL, CODE, COMPLETE }

data class RecoveryUiState(
    val available: Boolean,
    val email: FieldState,
    val code: FieldState = FieldState(),
    val password: FieldState = FieldState(),
    val step: RecoveryStep = RecoveryStep.EMAIL,
    val loading: Boolean = false,
    val error: String? = null,
) {
    val emailError: String? get() = Validators.email(email.value)
    val codeError: String? get() = Validators.recoveryCode(code.value)
    val passwordError: String? get() = Validators.password(password.value)
    val canSubmit: Boolean get() = available && !loading && emailError == null && when (step) {
        RecoveryStep.EMAIL -> true
        RecoveryStep.CODE -> codeError == null && passwordError == null
        RecoveryStep.COMPLETE -> false
    }
}

data class LoginUiState(
    val email: FieldState = FieldState(),
    val password: FieldState = FieldState(),
    val loading: Boolean = false,
    val error: String? = null,
    val navigateTo: String? = null,
    val recovery: RecoveryUiState? = null,
) {
    val emailError: String? get() = Validators.email(email.value)
    val passwordError: String? get() = Validators.loginPassword(password.value)
    val canSubmit: Boolean get() = emailError == null && passwordError == null && !loading && recovery == null
}

class LoginViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val _state = MutableStateFlow(LoginUiState())
    val state: StateFlow<LoginUiState> = _state.asStateFlow()

    fun onEmail(v: String) = _state.update { it.copy(email = it.email.copy(value = v.trim()), error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = it.password.copy(value = v), error = null) }
    fun touchEmail() = _state.update { it.copy(email = it.email.copy(touched = true)) }
    fun touchPassword() = _state.update { it.copy(password = it.password.copy(touched = true)) }

    fun openRecovery() = _state.update {
        if (it.loading) it else it.copy(recovery = RecoveryUiState(repo.passwordResetAvailable, it.email.copy(touched = false)))
    }

    fun closeRecovery() = _state.update { if (it.recovery?.loading == true) it else it.copy(recovery = null) }

    private fun editRecovery(edit: (RecoveryUiState) -> RecoveryUiState) = _state.update { login ->
        login.copy(recovery = login.recovery?.let(edit))
    }

    fun recoveryEmail(value: String) = editRecovery { it.copy(email = FieldState(value.trim(), touched = true), error = null) }
    fun recoveryCode(value: String) = editRecovery { it.copy(code = FieldState(value, touched = true), error = null) }
    fun recoveryPassword(value: String) = editRecovery { it.copy(password = FieldState(value, touched = true), error = null) }

    fun retryRecovery() = editRecovery {
        if (it.loading) it else it.copy(step = RecoveryStep.EMAIL, code = FieldState(), password = FieldState(), error = null)
    }

    fun submitRecovery() {
        val state = _state.value.recovery ?: return
        if (!state.canSubmit) return
        editRecovery { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val send = state.step == RecoveryStep.EMAIL
            val result = if (send) repo.requestPasswordReset(state.email.value)
                else repo.resetPassword(state.email.value, state.code.value, state.password.value)
            editRecovery {
                when (result) {
                    ActionResult.Ok -> it.copy(
                        loading = false,
                        step = if (send) RecoveryStep.CODE else RecoveryStep.COMPLETE,
                        code = FieldState(),
                        password = FieldState(),
                    )
                    is ActionResult.Error -> it.copy(loading = false, error = result.message)
                }
            }
        }
    }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {

            when (val r = repo.login(s.email.value, s.password.value)) {
                ActionResult.Ok -> _state.update { it.copy(loading = false, navigateTo = repo.currentUser()?.let(Routes::afterLogin)) }
                is ActionResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun onNavigated() = _state.update { LoginUiState() }
}

data class RegisterUiState(
    val nama: FieldState = FieldState(),
    val email: FieldState = FieldState(),
    val password: FieldState = FieldState(),
    val loading: Boolean = false,
    val error: String? = null,
    val done: Boolean = false,
) {
    val namaError: String? get() = Validators.name(nama.value)
    val emailError: String? get() = Validators.email(email.value)
    val passwordError: String? get() = Validators.password(password.value)
    val canSubmit: Boolean get() = namaError == null && emailError == null && passwordError == null && !loading
}

class RegisterViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val _state = MutableStateFlow(RegisterUiState())
    val state: StateFlow<RegisterUiState> = _state.asStateFlow()

    fun onNama(v: String) = _state.update { it.copy(nama = it.nama.copy(value = v), error = null) }
    fun onEmail(v: String) = _state.update { it.copy(email = it.email.copy(value = v.trim()), error = null) }
    fun onPassword(v: String) = _state.update { it.copy(password = it.password.copy(value = v), error = null) }
    fun touchNama() = _state.update { it.copy(nama = it.nama.copy(touched = true)) }
    fun touchEmail() = _state.update { it.copy(email = it.email.copy(touched = true)) }
    fun touchPassword() = _state.update { it.copy(password = it.password.copy(touched = true)) }

    fun submit() {
        val s = _state.value
        if (!s.canSubmit) return
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {

            when (val r = repo.register(s.nama.value, s.email.value, s.password.value)) {
                ActionResult.Ok -> _state.update { it.copy(loading = false, done = true) }
                is ActionResult.Error -> _state.update { it.copy(loading = false, error = r.message) }
            }
        }
    }

    fun onNavigated() = _state.update { RegisterUiState() }
}

data class RoleUiState(val selected: Role? = null, val saving: Boolean = false, val error: String? = null, val done: Boolean = false)

class RoleViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private val ui = MutableStateFlow(RoleUiState())
    val state = ui.asStateFlow()

    fun select(role: Role) = ui.update { if (it.saving) it else it.copy(selected = role, error = null) }

    fun confirm() {
        val role = ui.value.selected ?: return
        if (ui.value.saving || ui.value.done) return
        ui.update { it.copy(saving = true) }
        viewModelScope.launch {
            val result = repo.chooseRole(role)
            ui.update { it.copy(saving = false, done = result == ActionResult.Ok, error = (result as? ActionResult.Error)?.message) }
        }
    }
}

data class Lokasi(val desa: String, val lat: Double, val lng: Double, val gpsLat: Double? = null, val gpsLng: Double? = null) {
    val dariGps: Boolean get() = gpsLat != null && gpsLng != null
}

data class ProfileFormUiState(
    val editMode: Boolean = false,
    val role: Role? = null,
    val namaUsaha: FieldState = FieldState(),
    val noWa: FieldState = FieldState(),
    val lokasi: Lokasi? = null,
    val alamat: FieldState = FieldState(),
    val detectingLocation: Boolean = false,
    val locationMessage: String? = null,
    val saveError: String? = null,
    val showLocationPicker: Boolean = false,
    val cariLokasi: String = "",
    val dokumen: List<String> = emptyList(),
    val wajibUnggahUlang: Boolean = false,
    val fotoProfil: String? = null,
    val uploading: Boolean = false,
    val saving: Boolean = false,
    val triedSubmit: Boolean = false,
    val done: Boolean = false,
) {
    val namaUsahaError: String? get() = Validators.required(namaUsaha.value, "Nama usaha")
        ?: if (namaUsaha.value.trim().length < 3) "Nama usaha minimal 3 huruf" else null
    val noWaError: String? get() = Validators.phone(noWa.value)
    val lokasiError: String? get() = if (lokasi == null) "Tentukan lokasi dulu" else null
    val alamatError: String? get() = Validators.address(alamat.value)
    val dokumenError: String? get() = if ((!editMode || wajibUnggahUlang) && dokumen.isEmpty()) "Unggah dokumen untuk verifikasi admin" else null
    val canSubmit: Boolean
        get() = namaUsahaError == null && noWaError == null && lokasiError == null && alamatError == null && dokumenError == null &&
            !saving && !uploading && !detectingLocation

    val dokumenLabel: String
        get() = when (role) {
            Role.PENJUAL -> "Unggah KTP ketua Gapoktan"
            Role.LOGISTIK -> "Unggah KTP, SIM, dan STNK"
            else -> "Unggah KTP dan foto usaha"
        }

    val namaUsahaLabel: String
        get() = when (role) {
            Role.PENJUAL -> "Nama Gapoktan atau Usaha"
            Role.LOGISTIK -> "Nama Mitra atau Armada"
            else -> "Nama Usaha"
        }
}

class ProfileFormViewModel(private val repo: TaniRepository = AppGraph.repository) : ViewModel() {
    private var locationJob: Job? = null
    private val _state = MutableStateFlow(ProfileFormUiState())
    val state: StateFlow<ProfileFormUiState> = _state.asStateFlow()

    fun start(editMode: Boolean) {
        val user = repo.currentUser() ?: return
        if (_state.value.role != null) return
        _state.value = ProfileFormUiState(
            editMode = editMode,
            role = user.peran,
            namaUsaha = FieldState(user.namaUsaha),
            noWa = FieldState(user.whatsapp.let { if (it.startsWith("62")) "0" + it.drop(2) else it }),
            lokasi = user.desa.takeIf { it.isNotBlank() }?.let { Lokasi(it, user.lat, user.lng, user.gpsLat, user.gpsLng) },
            alamat = FieldState(user.alamat),
            dokumen = if (user.verifikasi == VerificationStatus.DITOLAK) emptyList() else user.verificationFiles,
            wajibUnggahUlang = user.verifikasi == VerificationStatus.DITOLAK,
            fotoProfil = user.fotoProfil,
        )
    }

    fun onNamaUsaha(v: String) = _state.update { it.copy(namaUsaha = it.namaUsaha.copy(value = v)) }
    fun onNoWa(v: String) = _state.update { it.copy(noWa = it.noWa.copy(value = v)) }
    fun touchNamaUsaha() = _state.update { it.copy(namaUsaha = it.namaUsaha.copy(touched = true)) }
    fun touchNoWa() = _state.update { it.copy(noWa = it.noWa.copy(touched = true)) }
    fun onAlamat(v: String) = _state.update { it.copy(alamat = it.alamat.copy(value = v)) }
    fun touchAlamat() = _state.update { it.copy(alamat = it.alamat.copy(touched = true)) }
    fun setFotoProfil(foto: String) = _state.update { it.copy(fotoProfil = foto) }
    fun removeFotoProfil() = _state.update { it.copy(fotoProfil = null) }

    fun locationPermissionDenied() = _state.update {
        it.copy(locationMessage = "Izin lokasi ditolak. Ketuk Ubah untuk memilih desa.")
    }

    fun detectLocation() {
        if (_state.value.detectingLocation) return
        locationJob = viewModelScope.launch {
            _state.update { it.copy(detectingLocation = true, locationMessage = null) }
            val result = repo.detectLocation()
            _state.update {
                if (result == null) {
                    it.copy(detectingLocation = false, locationMessage = "Lokasi tidak ditemukan. Aktifkan lokasi perangkat atau pilih desa lewat Ubah.")
                } else {
                    val alamat = if (it.alamat.value.isBlank() && result.alamat != null) it.alamat.copy(value = result.alamat) else it.alamat
                    it.copy(detectingLocation = false, lokasi = Lokasi(result.desa, result.lat, result.lng, result.gpsLat, result.gpsLng), alamat = alamat)
                }
            }
        }
    }

    fun openLocationPicker(open: Boolean) = _state.update { it.copy(showLocationPicker = open, cariLokasi = "") }
    fun onCariLokasi(v: String) = _state.update { it.copy(cariLokasi = v) }

    fun pickLocation(index: Int) {
        locationJob?.cancel()
        val (desa, lat, lng) = SampleData.wilayahDesa[index]
        _state.update { it.copy(lokasi = Lokasi(desa, lat, lng), showLocationPicker = false, detectingLocation = false, locationMessage = null) }
    }

    fun uploadDocuments(uris: List<android.net.Uri>) {
        if (_state.value.uploading || uris.isEmpty()) return
        _state.update { it.copy(uploading = true, saveError = null) }
        viewModelScope.launch {
            try {
                val documents = repo.importDocuments(uris)
                _state.update { it.copy(uploading = false, dokumen = it.dokumen + documents) }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: java.io.IOException) {
                _state.update { it.copy(uploading = false, saveError = e.message ?: "Dokumen tidak bisa dibaca.") }
            } catch (_: Exception) {
                _state.update { it.copy(uploading = false, saveError = "Dokumen tidak bisa dibaca.") }
            }
        }
    }

    fun removeDocuments() = _state.update { it.copy(dokumen = emptyList()) }

    fun submit() {
        val s = _state.value
        _state.update { it.copy(triedSubmit = true, namaUsaha = it.namaUsaha.copy(touched = true), noWa = it.noWa.copy(touched = true), alamat = it.alamat.copy(touched = true)) }
        if (!s.canSubmit) return
        viewModelScope.launch {
            _state.update { it.copy(saving = true) }

            val l = s.lokasi ?: return@launch
            val result = repo.saveProfile(
                s.namaUsaha.value, s.noWa.value, l.desa, l.lat, l.lng, s.dokumen,
                fotoProfil = s.fotoProfil, alamat = s.alamat.value, gpsLat = l.gpsLat, gpsLng = l.gpsLng,
            )
            _state.update { it.copy(saving = false, done = result == ActionResult.Ok, saveError = (result as? ActionResult.Error)?.message) }
        }
    }
}
