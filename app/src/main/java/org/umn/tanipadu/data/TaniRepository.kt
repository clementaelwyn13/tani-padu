package org.umn.tanipadu.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.work.WorkInfo
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.File
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import org.umn.tanipadu.BuildConfig
import org.umn.tanipadu.data.device.DeviceLocation
import org.umn.tanipadu.data.local.MIGRATION_2_3
import org.umn.tanipadu.data.local.OfferDatabase
import org.umn.tanipadu.data.local.PendingOp
import org.umn.tanipadu.data.local.SessionPreferences
import org.umn.tanipadu.data.local.TaniLocalDataSource
import org.umn.tanipadu.data.remote.RecordKey
import org.umn.tanipadu.data.remote.RowChange
import org.umn.tanipadu.data.remote.SignInRequired
import org.umn.tanipadu.data.remote.Table
import org.umn.tanipadu.data.remote.TaniRemoteDataSource
import org.umn.tanipadu.data.remote.assets
import org.umn.tanipadu.data.remote.newId
import org.umn.tanipadu.data.remote.profile
import org.umn.tanipadu.data.remote.record
import org.umn.tanipadu.data.remote.remoteJson
import org.umn.tanipadu.data.remote.toRecord
import org.umn.tanipadu.data.sync.LAST_SYNC
import org.umn.tanipadu.data.sync.NetworkMonitor
import org.umn.tanipadu.data.sync.SYNC_ERROR
import org.umn.tanipadu.data.sync.SyncStatus
import org.umn.tanipadu.data.sync.SyncWorker
import org.umn.tanipadu.data.sync.TaniNotifications
import org.umn.tanipadu.data.sync.TaniSync
import org.umn.tanipadu.data.sync.UPLOAD
import org.umn.tanipadu.util.jarakKm

enum class ThemeMode(val label: String) { SISTEM("Ikuti sistem"), TERANG("Terang"), GELAP("Gelap") }

object AppGraph {
    private lateinit var context: Context
    val repository by lazy { TaniRepository(context) }
    val themeMode get() = repository.themeMode

    fun initialize(context: Context) {
        this.context = context.applicationContext
        repository.start()
    }

    fun setTheme(mode: ThemeMode) = repository.setTheme(mode)
}

data class HargaUiState(val loading: Boolean = false, val error: String? = null, val summaries: List<PriceSummary> = emptyList())

@OptIn(ExperimentalCoroutinesApi::class)
class TaniRepository(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val preferences = SessionPreferences(context)
    private val network = NetworkMonitor(context)
    private val notifications = TaniNotifications(context)
    private val remote = if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_KEY.isBlank()) null
        else TaniRemoteDataSource(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_KEY)
    private val project = if (remote == null) "local" else BuildConfig.SUPABASE_URL.hashCode().toUInt().toString(16)
    private val db = Room.databaseBuilder(context, OfferDatabase::class.java, "tanipadu-uas-$project.db")
        .addMigrations(MIGRATION_2_3)
        .build()
    private val local = TaniLocalDataSource(db)
    private val harga = HargaDataSource(db)
    private val messages = Channel<String>(Channel.BUFFERED)
    val syncMessages = messages.receiveAsFlow()
    private val sync = remote?.let { TaniSync(local, it, notifications) { msg -> messages.trySend(msg) } }
    private val sessionMutex = Mutex()
    private val mutationMutex = Mutex()
    private val projectionMutex = Mutex()
    private val initialized = CompletableDeferred<Unit>()
    private val _currentUserId = MutableStateFlow<String?>(null)
    val currentUserId = _currentUserId.asStateFlow()
    private val _sessionLoading = MutableStateFlow(true)
    val sessionLoading = _sessionLoading.asStateFlow()
    private val room = MutableStateFlow(RoomState())
    private val online = network.changes.stateIn(scope, SharingStarted.Eagerly, network.online())
    private val syncing = MutableStateFlow(false)
    private val syncIssue = MutableStateFlow<String?>(null)
    private val account get() = if (remote == null) "local" else currentUserId.value

    val themeMode = preferences.theme.stateIn(scope, SharingStarted.Eagerly, ThemeMode.SISTEM)
    val profiles = room.map { it.profiles }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val offers = room.map { it.offers }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val interests = room.map { it.interests }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val deliveries = room.map { it.deliveries }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val activities = room.map { it.activities }.stateIn(scope, SharingStarted.Eagerly, emptyList())
    val mitraReady = room.map { records ->
        records.profiles.filter { it.peran == Role.LOGISTIK }.associate { it.id to it.mitraSiap }
    }.stateIn(scope, SharingStarted.Eagerly, emptyMap())

    private val pending = currentUserId.flatMapLatest { id ->
        if (remote != null && id != null) local.observePending(id) else flowOf(emptyList())
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    val pendingCount = pending.map { list -> list.map { it.batchId }.distinct().size }
        .stateIn(scope, SharingStarted.Eagerly, 0)

    val offerSyncStatus = pending.map { list ->
        val offers = list.filter { it.entity == Table.OFFER.name && it.op != UPLOAD }
        offers.map { it.entityId }.toSet() to offers.filter { it.op == "DELETE" }.map { it.entityId }.toSet()
    }

    val pendingOrders = pending.map { list -> list.filter { it.entity == Table.ORDER.name && it.op != UPLOAD }.map { it.entityId }.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    val pendingDeliveries = pending.map { list -> list.filter { it.entity == Table.DELIVERY.name && it.op != UPLOAD }.map { it.entityId }.toSet() }
        .stateIn(scope, SharingStarted.Eagerly, emptySet())

    private fun stored(key: String) = currentUserId.flatMapLatest { id ->
        if (remote != null && id != null) local.observeValue(id, key).map { it?.value } else flowOf(null)
    }

    private val working = currentUserId.flatMapLatest { id ->
        if (remote != null && id != null) SyncWorker.observe(context, id).map { work ->
            work.any { it.state == WorkInfo.State.RUNNING }
        } else flowOf(false)
    }

    private val connectivity = combine(online, syncing, working) { connected, running, worker ->
        connected to (running || worker)
    }

    val syncStatus = combine(connectivity, pendingCount, stored(LAST_SYNC), stored(SYNC_ERROR), syncIssue) { (connected, running), n, last, error, issue ->
        when {
            remote == null -> SyncStatus.Local
            !connected -> SyncStatus.Offline(n)
            running && n > 0 -> SyncStatus.Syncing
            error != null || issue != null -> SyncStatus.Failed(error ?: issue.orEmpty())
            n > 0 -> SyncStatus.Pending(n)
            last != null -> SyncStatus.Synced(last.toLong())
            else -> SyncStatus.Loading
        }
    }.stateIn(scope, SharingStarted.Eagerly, if (remote == null) SyncStatus.Local else SyncStatus.Loading)

    val initialLoading = combine(currentUserId, online, stored(LAST_SYNC), syncIssue) { id, connected, last, issue ->
        remote != null && id != null && connected && last == null && issue == null
    }.stateIn(scope, SharingStarted.Eagerly, false)

    private val priceSummaries = harga.summaries.flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())
    val offersWithPrices = combine(offers, priceSummaries, profiles) { items, _, _ -> items }
    val hargaState = combine(priceSummaries, harga.loading, harga.error) { summaries, loading, error ->
        HargaUiState(loading || summaries.isEmpty(), error, summaries)
    }.stateIn(scope, SharingStarted.Eagerly, HargaUiState(loading = true))

    internal fun start() {
        notifications.setup()
        SyncWorker.stopLegacy(context)
        SyncWorker.schedule(context)
        scope.launch {
            currentUserId.collectLatest { id ->
                _ratings.value = if (id == null) emptyMap() else cachedRatings(id)
                if (id != null && network.online()) refreshRatings(id)
            }
        }
        scope.launch {
            harga.seed()
            online.collectLatest { connected ->
                if (connected) refreshHarga()
            }
        }
        scope.launch {
            try {
                if (remote == null) seedLocal()
                val id = if (remote == null) preferences.user() else remote.restore()
                if (id != null) {
                    val partition = if (remote == null) "local" else id
                    if (local.records(partition).none { it.key == RecordKey(Table.PROFILE, id) } && remote != null && network.online()) {
                        remote.authorize(id)
                        remote.find(RecordKey(Table.PROFILE, id))?.let { local.save(id, it) }
                    }
                    val result = activate(id)
                    if (result is ActionResult.Error) {
                        messages.trySend(result.message)
                        remote?.logout(false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                messages.trySend("Sesi belum bisa dibuka. Silakan masuk lagi.")
            } finally {
                _sessionLoading.value = false
                initialized.complete(Unit)
            }
        }

        scope.launch {
            currentUserId.collectLatest { id ->
                if (id == null) return@collectLatest
                val partition = if (remote == null) "local" else id
                local.observe(partition).collect {
                    reload(partition, id)
                    val user = currentUser()
                    if (user != null && !user.diblokir) preferences.session(id, user.peran)
                }
            }
        }

        if (remote != null) {
            scope.launch {
                combine(currentUserId, online) { id, connected -> id?.takeIf { connected } }.collectLatest { id ->
                    if (id == null) return@collectLatest
                    SyncWorker.enqueue(context, id)
                    remote.realtime(id).retryWhen { failure, _ ->
                        if (failure is CancellationException) false else {
                            delay(5_000)
                            true
                        }
                    }.collect { syncNow(id) }
                }
            }
        }
    }

    internal suspend fun syncNow(expectedAccount: String? = null): Boolean {
        initialized.await()
        val engine = sync ?: return true
        return sessionMutex.withLock {
            val id = currentUserId.value ?: return@withLock true
            if (expectedAccount != null && expectedAccount != id) return@withLock true
            if (!network.online()) return@withLock false
            syncing.value = true
            try {
                engine.synchronize(id)
                syncIssue.value = null
                refreshRatings(id)
                true
            } catch (e: CancellationException) {
                throw e
            } catch (_: SignInRequired) {
                messages.trySend("Sesi kedaluwarsa. Masuk kembali untuk melanjutkan sinkronisasi.")
                mutationMutex.withLock { endSession(false) }
                true
            } catch (_: Exception) {
                syncIssue.value = "Data belum bisa disegarkan. Sinkronisasi akan dicoba lagi."
                false
            } finally {
                syncing.value = false
            }
        }
    }

    internal suspend fun refreshHarga() {
        try {
            harga.refresh()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            harga.error.value = "Harga belum bisa disegarkan."
        }
    }

    suspend fun refreshMarket(): Boolean = syncNow()

    private val _ratings = MutableStateFlow<Map<String, Rating>>(emptyMap())
    val ratings = _ratings.asStateFlow()

    private suspend fun refreshRatings(partition: String) {
        val source = remote ?: return
        try {
            val latest = source.ratings()
            _ratings.value = latest
            local.value(partition, RATING_CACHE, kotlinx.serialization.json.Json.encodeToString(latest))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (_ratings.value.isEmpty()) _ratings.value = cachedRatings(partition)
        }
    }

    private suspend fun cachedRatings(partition: String): Map<String, Rating> =
        local.value(partition, RATING_CACHE)?.let {
            runCatching { kotlinx.serialization.json.Json.decodeFromString<Map<String, Rating>>(it) }.getOrNull()
        }.orEmpty()

    fun rating(userId: String): Rating? = _ratings.value[userId]

    suspend fun deleteAccount(): ActionResult = sessionMutex.withLock {
        mutationMutex.withLock deleteAction@ {
            val source = remote ?: return@deleteAction ActionResult.Error("Hapus akun butuh koneksi ke server.")
            val partition = account ?: return@deleteAction ActionResult.Error("Sesi berakhir. Silakan masuk lagi.")
            if (!network.online()) return@deleteAction ActionResult.Error("Sambungkan internet untuk menghapus akun.")
            if (local.pending(partition).isNotEmpty()) return@deleteAction ActionResult.Error("Tunggu semua perubahan tersinkron dulu.")
            try {
                source.deleteAccount()
                endSession(true)
                ActionResult.Ok
            } catch (e: CancellationException) {
                throw e
            } catch (e: RestException) {
                ActionResult.Error(e.error.takeIf { it.startsWith("Tani: ") }?.removePrefix("Tani: ") ?: "Akun belum bisa dihapus. Coba lagi.")
            } catch (_: Exception) {
                ActionResult.Error("Akun belum bisa dihapus. Coba lagi.")
            }
        }
    }

    fun setTheme(mode: ThemeMode) {
        scope.launch {
            try {
                preferences.setTheme(mode)
            } catch (_: IOException) {
                messages.trySend("Pilihan tema belum bisa disimpan.")
            }
        }
    }

    suspend fun shouldRequestNotifications(): Boolean = try {
        preferences.requestNotifications()
    } catch (_: IOException) {
        false
    }

    private suspend fun seedLocal() = local.transaction {
        if (local.value("local", "seeded") != null) return@transaction
        val time = Instant.now().toString()
        val seed = SampleData.profiles.map {
            val user = it.copy(mitraSiap = it.peran == Role.LOGISTIK && it.terverifikasi && !it.diblokir)
            record(Table.PROFILE, user.id, user)
        } + SampleData.offers.map(Offer::toRecord) + SampleData.interests.flatMap(Interest::toRecords) +
            SampleData.deliveries.map { record(Table.DELIVERY, it.id, it) } +
            SampleData.activities.map { record(Table.ACTIVITY, it.id, it) }
        seed.forEach { local.save("local", it.copy(version = newId(), updatedAt = time)) }
        local.value("local", "seeded", "1")
    }

    suspend fun login(email: String, password: String): ActionResult = authenticate(false, "", email, password)
    suspend fun register(nama: String, email: String, password: String): ActionResult = authenticate(true, nama, email, password)

    val passwordResetAvailable: Boolean get() = remote != null

    fun isTester(user: Profile?): Boolean = remote != null && user != null &&
        SampleData.profiles.any { it.email.equals(user.email, ignoreCase = true) }

    suspend fun resetDemoData(): ActionResult {
        val api = remote ?: return ActionResult.Error("Reset data butuh akun server.")
        val id = currentUserId.value ?: return ActionResult.Error("Masuk dulu untuk reset data.")
        if (!isTester(profile(id))) return ActionResult.Error("Reset data hanya untuk akun tester.")
        if (!network.online()) return ActionResult.Error("Sambungkan internet untuk reset data.")
        return try {
            mutationMutex.withLock {
                local.clearPending(id)
                api.resetDemo()
            }
            syncNow(id)
            ActionResult.Ok
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ActionResult.Error("Reset data gagal. Coba lagi sebentar.")
        }
    }

    suspend fun requestPasswordReset(email: String): ActionResult = recoverPassword { api ->
        api.requestPasswordReset(email.trim().lowercase())
    }

    suspend fun resetPassword(email: String, code: String, password: String): ActionResult = recoverPassword { api ->
        api.resetPassword(email.trim().lowercase(), code, password)
    }

    private suspend fun recoverPassword(action: suspend (TaniRemoteDataSource) -> Unit): ActionResult {
        val api = remote ?: return ActionResult.Error("Reset kata sandi hanya tersedia saat online dengan akun server.")
        if (!network.online()) return ActionResult.Error("Sambungkan internet untuk mereset kata sandi.")
        return try {
            action(api)
            ActionResult.Ok
        } catch (e: CancellationException) {
            throw e
        } catch (e: RestException) {
            ActionResult.Error(when (e.statusCode) {
                429 -> "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
                400, 401, 403, 422 -> "Permintaan reset ditolak. Periksa kode atau coba minta kode baru."
                else -> "Server belum bisa memproses reset kata sandi."
            })
        } catch (_: Exception) {
            ActionResult.Error("Koneksi ke server reset gagal. Coba lagi saat internet stabil.")
        }
    }

    private suspend fun authenticate(register: Boolean, nama: String, email: String, password: String): ActionResult {
        initialized.await()
        return sessionMutex.withLock {
            val address = email.trim().lowercase()
            try {
                val api = remote
                val id = if (api == null) {
                    val found = local.records("local").firstOrNull { it.table == Table.PROFILE && it.profile().email == address }?.profile()
                    if (register) {
                        if (found != null) return@withLock ActionResult.Error("Email ini sudah terdaftar. Silakan masuk.")
                        val user = Profile(newId(), nama.trim(), address)
                        val hash = passwordHash(user.id, password)
                        local.transaction {
                            val row = record(Table.PROFILE, user.id, user)
                            local.save("local", row.copy(version = newId(), updatedAt = Instant.now().toString()))
                            local.value("local", "password:${user.id}", hash)
                            val log = ActivityLog(newId(), ActivityType.AKUN, "Akun baru terdaftar", user.nama, "Hari ini")
                            local.save("local", record(Table.ACTIVITY, log.id, log).copy(version = newId(), updatedAt = Instant.now().toString()))
                        }
                        user.id
                    } else {
                        if (found == null) return@withLock ActionResult.Error("Email belum terdaftar. Coba daftar dulu.")
                        val hash = local.value("local", "password:${found.id}")
                        val valid = if (hash == null) password == SampleData.DEMO_PASSWORD else hash == passwordHash(found.id, password)
                        if (!valid) return@withLock ActionResult.Error("Kata sandi salah.")
                        found.id
                    }
                } else {
                    if (!network.online()) return@withLock ActionResult.Error("Tidak ada koneksi. Sambungkan internet untuk ${if (register) "mendaftar" else "masuk pertama kali"}.")
                    val userId = if (register) api.register(nama.trim(), address, password)
                        else api.login(address, password)
                    if (userId == null) return@withLock ActionResult.Error("Konfirmasi email pendaftaran sebelum masuk.")
                    val key = RecordKey(Table.PROFILE, userId)
                    val profile = api.find(key) ?: run {
                        api.logout(false)
                        return@withLock ActionResult.Error("Profil belum tersedia. Hubungi admin.")
                    }
                    local.transaction {
                        if (profile.profile().diblokir || local.pending(userId).none { it.entity == Table.PROFILE.name && it.entityId == userId }) {
                            local.save(userId, profile)
                        }
                    }
                    userId
                }
                activate(id).also { if (it is ActionResult.Error) remote?.logout(false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: RestException) {
                ActionResult.Error(authMessage(e))
            } catch (_: HttpRequestTimeoutException) {
                ActionResult.Error("Server belum merespons. Coba lagi.")
            } catch (_: HttpRequestException) {
                ActionResult.Error("Koneksi ke server terputus. Coba lagi.")
            } catch (_: Exception) {
                ActionResult.Error("Akun belum bisa dibuka. Coba lagi.")
            }
        }
    }

    private fun authMessage(e: RestException): String {
        val error = "${e.error} ${e.description.orEmpty()}".lowercase()
        return when {
            "invalid login" in error || "invalid_credentials" in error -> "Email atau kata sandi salah."
            "already" in error || "user_already_exists" in error || "email_exists" in error -> "Email ini sudah terdaftar. Silakan masuk."
            "email_not_confirmed" in error || "not confirmed" in error -> "Konfirmasi email pendaftaran sebelum masuk."
            "password" in error && ("weak" in error || "short" in error) -> "Kata sandi belum memenuhi syarat."
            e.statusCode == 429 -> "Terlalu banyak percobaan. Tunggu sebentar lalu coba lagi."
            else -> "Akun belum bisa dibuka. Coba lagi."
        }
    }

    private suspend fun passwordHash(id: String, password: String): String = withContext(Dispatchers.Default) {
        val spec = PBEKeySpec(password.toCharArray(), id.toByteArray(), 120_000, 256)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
        } finally {
            spec.clearPassword()
        }
    }

    private suspend fun activate(id: String): ActionResult {
        val partition = if (remote == null) "local" else id
        val data = RoomState(local.records(partition))
        val user = data.profiles.firstOrNull { it.id == id } ?: return ActionResult.Error("Profil belum tersedia di perangkat.")
        if (user.diblokir) return ActionResult.Error("Akun ini diblokir. Pembukaan blokir ditangani admin Tani Padu.")
        preferences.session(id, user.peran)
        room.value = data
        syncIssue.value = null
        _currentUserId.value = id
        return ActionResult.Ok
    }

    suspend fun logout(confirmed: Boolean = false): ActionResult = sessionMutex.withLock {
        mutationMutex.withLock logoutAction@ {
            val queued = account?.let { local.pending(it) }?.distinctBy { it.batchId }?.size ?: 0
            if (!confirmed && queued > 0) {
                return@logoutAction ActionResult.Error("Ada $queued perubahan menunggu sinkron. Antrean tersimpan dan dilanjutkan saat akun ini masuk lagi.")
            }
            try {
                endSession(network.online())
                ActionResult.Ok
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                ActionResult.Error("Sesi belum bisa ditutup. Coba lagi.")
            }
        }
    }

    private suspend fun endSession(connected: Boolean) {
        preferences.session(null, null)
        _currentUserId.value = null
        room.value = RoomState()
        syncIssue.value = null
        notifications.clear()
        remote?.logout(connected)
    }

    private suspend fun reload(partition: String, id: String) = projectionMutex.withLock {
        val data = RoomState(local.records(partition))
        if (currentUserId.value == id) room.value = data
    }

    private suspend fun <T> mutate(onError: (String) -> T, block: TransactionDraft.() -> T): T = mutationMutex.withLock {
        val user = currentUserId.value ?: return@withLock onError("Sesi berakhir. Silakan masuk lagi.")
        val partition = account ?: return@withLock onError("Sesi berakhir. Silakan masuk lagi.")
        try {
            var changed = false
            val result = local.transaction {
                val before = RoomState(local.records(partition))
                if (before.profiles.firstOrNull { it.id == user }?.diblokir != false) {
                    return@transaction onError("Akun tidak dapat mengubah data. Hubungi admin.")
                }
                val draft = TransactionDraft(user, before, remote != null, ::commodity, ::jarak)
                val outcome = draft.block()
                val byKey = before.records.associateBy { it.key }
                val latest = before.records.maxOfOrNull { it.updatedAt.toInstant() } ?: Instant.EPOCH
                val time = maxOf(Instant.now(), latest.plusNanos(1_000)).toString()
                val changes = draft.records().mapNotNull { row ->
                    val old = byKey[row.key]
                    if (old != null && old.data == row.data && old.deleted == row.deleted && old.drawable == row.drawable) null
                    else RowChange(row.copy(version = newId(), updatedAt = time), old?.version,
                        row.table == Table.OFFER && row.id in draft.stockFromOrder,
                        row.table == Table.OFFER && row.id in draft.failedHarvest,
                        row.data.keys.filter { old?.data?.get(it) != row.data[it] },
                        row.table == Table.ORDER && row.id in draft.autoRejected)
                }
                if (changes.isNotEmpty()) {
                    changed = true
                    changes.forEach { local.save(partition, it.row) }
                    if (remote != null) {
                        enqueue(partition, changes)
                        local.clearValue(partition, SYNC_ERROR)
                    }
                }
                outcome
            }
            if (changed) {
                reload(partition, user)
                if (remote != null) SyncWorker.enqueue(context, user)
            }
            result
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onError("Perubahan belum bisa disimpan di perangkat. Coba lagi.")
        }
    }

    private suspend fun enqueue(partition: String, changes: List<RowChange>) {
        val batch = newId()
        val time = System.currentTimeMillis()
        val operations = buildList {
            changes.forEach { change ->
                val row = change.row
                val op = when {
                    row.deleted -> "DELETE"
                    change.expected == null -> "CREATE"
                    else -> "UPDATE"
                }
                if (!row.deleted && !change.stockFromOrder) {
                    row.assets().distinct().forEach { asset ->
                        add(PendingOp(id = newId(), account = partition, batchId = batch, entity = row.table.name,
                            entityId = row.id, op = UPLOAD, payload = remoteJson.encodeToString(asset), createdAt = time))
                    }
                }
                add(PendingOp(id = newId(), account = partition, batchId = batch, entity = row.table.name,
                    entityId = row.id, op = op, payload = remoteJson.encodeToString(change), createdAt = time))
            }
        }
        local.enqueue(operations)
    }

    private suspend fun action(block: TransactionDraft.() -> ActionResult): ActionResult =
        mutate({ ActionResult.Error(it) }, block)

    suspend fun chooseRole(role: Role) = action { chooseRole(role) }
    suspend fun saveProfile(namaUsaha: String, noWa: String, desa: String, lat: Double, lng: Double,
        dokumen: List<String>, fotoProfil: String?, alamat: String, gpsLat: Double?, gpsLng: Double?) =
        action { saveProfile(namaUsaha, noWa, desa, lat, lng, dokumen, fotoProfil, alamat, gpsLat, gpsLng) }

    suspend fun createOffer(komoditasId: String, judul: String, jumlah: Int, tanggalPanen: LocalDate, deskripsi: String, fotoUri: String?) =
        action { createOffer(komoditasId, judul, jumlah, tanggalPanen, deskripsi, fotoUri) }

    suspend fun editOffer(id: String, judul: String, jumlah: Int, tanggalPanen: LocalDate?, deskripsi: String,
        fotoUri: String?, foto: Int?, expectedVersion: String) =
        action { editOffer(id, judul, jumlah, tanggalPanen, deskripsi, fotoUri, foto, expectedVersion) }

    suspend fun setOfferClosed(offerId: String, closed: Boolean) = action { setOfferClosed(offerId, closed) }
    suspend fun deleteOffer(id: String) = action { deleteOffer(id) }
    suspend fun acceptInterest(id: String) = action { acceptInterest(id) }
    suspend fun rejectInterest(id: String, alasan: String) = action { rejectInterest(id, alasan) }
    suspend fun confirmPayment(id: String) = action { confirmPayment(id) }
    suspend fun reportKendala(id: String, alasan: String, catatan: String, fotoUri: String?) =
        action { reportKendala(id, alasan, catatan, fotoUri) }

    suspend fun resolveKendala(id: String, batalkan: Boolean) = action { resolveKendala(id, batalkan) }
    suspend fun cancelBySeller(id: String, alasan: String, stokKembali: Boolean) = action { cancelBySeller(id, alasan, stokKembali) }
    suspend fun declineCancelRequest(id: String) = action { declineCancelRequest(id) }
    suspend fun cancelInterest(id: String) = action { cancelInterest(id) }
    suspend fun requestCancel(id: String, alasan: String) = action { requestCancel(id, alasan) }
    suspend fun submitInterest(offerId: String, jumlah: Int, hargaTawar: Int, tanggalButuh: LocalDate, catatan: String): Result<Interest> =
        mutate({ Result.failure(IllegalStateException(it)) }) { submitInterest(offerId, jumlah, hargaTawar, tanggalButuh, catatan) }

    suspend fun setMitraReady(ready: Boolean) = action { setMitraReady(ready); ActionResult.Ok }
    suspend fun saveDeliveryProof(id: String, pickup: Boolean, fotoUri: String) = action { saveDeliveryProof(id, pickup, fotoUri) }
    suspend fun confirmDeliveryProgress(id: String) = action { confirmDeliveryProgress(id) }
    suspend fun reportDeliveryFailure(id: String, alasan: String, fotoUri: String?) = action { reportDeliveryFailure(id, alasan, fotoUri) }
    suspend fun reviewOrder(id: String, bintangPenjual: Int, bintangMitra: Int?, komentar: String) =
        action { reviewOrder(id, bintangPenjual, bintangMitra, komentar) }

    private val _positionFailed = MutableStateFlow(false)
    val positionFailed: kotlinx.coroutines.flow.StateFlow<Boolean> = _positionFailed.asStateFlow()

    fun activeTrips(): List<Delivery> {
        val me = currentUserId.value ?: return emptyList()
        return room.value.deliveries.filter { it.mitraId == me && it.status == DeliveryStatus.DALAM_PERJALANAN }
    }

    suspend fun shareTripPositions() {
        val trips = activeTrips()
        if (trips.isEmpty()) return
        val position = try {
            DeviceLocation(context).position()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        if (position == null) {
            _positionFailed.value = true
            return
        }
        val results = trips.map { trip -> action { updateMitraPosition(trip.id, position.first, position.second) } }
        _positionFailed.value = results.any { it is ActionResult.Error }
    }

    suspend fun updateMitraPosition(id: String): ActionResult {
        val position = try {
            DeviceLocation(context).position()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return ActionResult.Error("Lokasi belum terbaca. Aktifkan GPS.")
        return action { updateMitraPosition(id, position.first, position.second) }
    }
    suspend fun reviewAdminUser(id: String, approve: Boolean) = action { reviewAdminUser(id, approve) }
    suspend fun setAdminUserBlocked(id: String, blocked: Boolean) = action { setAdminUserBlocked(id, blocked) }

    fun profile(id: String): Profile? = room.value.profiles.firstOrNull { it.id == id }
    fun currentUser(): Profile? = currentUserId.value?.let(::profile)
    fun offer(id: String): Offer? = room.value.offers.firstOrNull { it.id == id }
    fun orderOffer(id: String): Offer? = offer(id) ?: room.value.archivedOffers[id]
    fun interest(id: String): Interest? = room.value.interests.firstOrNull { it.id == id }
    fun sellerOf(offer: Offer): Profile? = profile(offer.penjualId) ?: offer.sellerSummary()
    fun offerAvailable(offer: Offer) = offer.bisaDipesan && profile(offer.penjualId)?.diblokir != true

    fun deleteOfferReason(id: String): String? =
        currentUserId.value?.let { TransactionDraft(it, room.value, remote != null, ::commodity, ::jarak).deleteOfferReason(id) }

    fun deliveryContact(delivery: Delivery, pickup: Boolean): Profile? {
        val order = delivery.interestId?.let(::interest)
        return if (pickup) order?.let { orderOffer(it.offerId) }?.let(::sellerOf)
            ?: room.value.profiles.firstOrNull { it.namaTampil == delivery.penjual }
        else order?.let { profile(it.pembeliId) } ?: room.value.profiles.firstOrNull { it.namaTampil == delivery.pembeli }
    }

    suspend fun detectLocation() = try {
        DeviceLocation(context).detect()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    val commodities: List<Commodity> get() = SampleData.commodities

    fun commodity(id: String): Commodity = commodities.first { it.id == id }

    suspend fun importDocuments(uris: List<Uri>): List<String> = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "dokumen").apply { mkdirs() }
        uris.map { uri ->
            val type = context.contentResolver.getType(uri)
            val extension = when (type) {
                "application/pdf" -> "pdf"
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/jpeg" -> "jpg"
                else -> throw IOException("Pilih dokumen PDF, JPEG, PNG, atau WebP.")
            }
            val name = context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
                ?.substringBeforeLast('.')?.take(50)?.replace(Regex("[^A-Za-z0-9_-]"), "_") ?: "dokumen"
            val target = File(directory, "${newId()}_$name.$extension")
            val source = context.contentResolver.openInputStream(uri) ?: throw IOException("Dokumen tidak bisa dibaca.")
            try {
                source.use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(8192)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > 10 * 1024 * 1024) throw IOException("Ukuran dokumen melebihi 10 MB.")
                            output.write(buffer, 0, count)
                        }
                        if (total == 0L) throw IOException("Dokumen kosong.")
                    }
                }
                target.absolutePath
            } catch (e: Exception) {
                target.delete()
                throw e
            }
        }
    }

    suspend fun documentUri(document: String): Uri? = when {
        document.startsWith("/") -> File(document).takeIf { it.isFile }?.let {
            FileProvider.getUriForFile(context, "${context.packageName}.documents", it)
        }
        document.startsWith("dokumen:") -> sessionMutex.withLock {
            val id = currentUserId.value ?: return@withLock null
            remote?.authorize(id)
            remote?.document(document)?.let(Uri::parse)
        }
        else -> null
    }

    fun priceSummary(komoditasId: String): PriceSummary? =
        priceSummaries.value.firstOrNull { it.commodity.id == komoditasId }

    fun adilPrice(komoditasId: String): Int? = priceSummary(komoditasId)?.hargaHariIni

    fun perkiraanSaatPanen(offer: Offer): Int? {
        val date = offer.tanggalPanen?.takeIf { it > SampleData.today } ?: return null
        return priceSummary(offer.komoditasId)?.model?.onDate(date)?.price
    }

    fun jarak(user: Profile, offer: Offer): Int = jarakKm(user.lat, user.lng, offer.lat, offer.lng)
    fun ongkir(user: Profile, offer: Offer): Int = jarak(user, offer) * SampleData.TARIF_PER_KM
}

internal const val RATING_CACHE = "rating"
