package org.umn.tanipadu.data.remote

import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.MemorySessionManager
import io.github.jan.supabase.auth.OtpType
import io.github.jan.supabase.auth.SettingsSessionManager
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.providers.builtin.Email
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.realtime.RealtimeChannel
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import io.github.jan.supabase.realtime.realtime
import io.github.jan.supabase.serializer.KotlinXSerializer
import io.github.jan.supabase.storage.Storage
import io.github.jan.supabase.storage.storage
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.http.ContentType
import java.io.File
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

internal class TaniRemoteDataSource(private val url: String, private val key: String) {
    private val client = createSupabaseClient(url, key) {
        httpEngine = OkHttp.create()
        defaultSerializer = KotlinXSerializer(remoteJson)
        install(Auth) {
            sessionManager = SettingsSessionManager(key = "tani-uas:$url")
            alwaysAutoRefresh = false
            enableLifecycleCallbacks = false
        }
        install(Postgrest)
        install(Storage)
        install(Realtime)
    }
    val userId: String? get() = client.auth.currentUserOrNull()?.id

    suspend fun restore(): String? {
        withTimeoutOrNull(5_000) { client.auth.awaitInitialization() } ?: return null
        return if (client.auth.sessionStatus.value is SessionStatus.Authenticated) userId else null
    }

    suspend fun login(address: String, secret: String): String {
        client.auth.signInWith(Email) {
            email = address
            password = secret
        }
        return checkNotNull(userId)
    }

    suspend fun requestPasswordReset(address: String) {
        client.auth.resetPasswordForEmail(email = address)
    }

    suspend fun resetPassword(address: String, code: String, secret: String) {
        val recovery = createSupabaseClient(url, key) {
            httpEngine = OkHttp.create()
            defaultSerializer = KotlinXSerializer(remoteJson)
            install(Auth) {
                sessionManager = MemorySessionManager()
                autoLoadFromStorage = false
                autoSaveToStorage = false
                alwaysAutoRefresh = false
                enableLifecycleCallbacks = false
            }
        }
        try {
            recovery.auth.verifyEmailOtp(OtpType.Email.RECOVERY, email = address, token = code)
            recovery.auth.updateUser { password = secret }
        } finally {
            withContext(NonCancellable) {
                try {
                    if (recovery.auth.currentSessionOrNull() != null) {
                        withTimeoutOrNull(3_000) { recovery.auth.signOut(SignOutScope.LOCAL) }
                    }
                } catch (_: Exception) {
                    Unit
                } finally {
                    recovery.close()
                }
            }
        }
    }

    suspend fun register(name: String, address: String, secret: String): String? {
        client.auth.signUpWith(Email) {
            email = address
            password = secret
            data = buildJsonObject { put("nama", name) }
        }
        return userId
    }

    suspend fun logout(online: Boolean) {
        try {
            if (online) withTimeoutOrNull(5_000) { client.auth.signOut(SignOutScope.LOCAL) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        } finally {
            withContext(NonCancellable) { client.auth.clearSession() }
        }
    }

    @OptIn(kotlin.time.ExperimentalTime::class)
    suspend fun authorize(account: String) {
        check(userId == account)
        val session = checkNotNull(client.auth.currentSessionOrNull())
        if (session.expiresAt.epochSeconds <= System.currentTimeMillis() / 1000 + 60) refresh()
    }

    suspend fun refresh() {
        try {
            client.auth.refreshCurrentSession()
        } catch (e: RestException) {
            if (e.statusCode in listOf(400, 401, 403)) throw SignInRequired()
            throw e
        }
    }


    suspend fun ratings(): Map<String, org.umn.tanipadu.data.Rating> =
        client.from("tani_rating").select().decodeList<RatingRow>().associate { it.userId to org.umn.tanipadu.data.Rating(it.rata, it.jumlah) }

    suspend fun deleteAccount() {
        client.postgrest.rpc("tani_hapus_akun")
    }

    suspend fun resetDemo() {
        client.postgrest.rpc("tani_reset_demo")
    }

    suspend fun apply(batch: String, changes: List<RowChange>) {
        client.postgrest.rpc("apply_tani_batch", buildJsonObject {
            put("batch_id", batch)
            put("changes", remoteJson.encodeToJsonElement(changes))
        })
    }

    private fun decode(table: Table, raw: JsonObject): SyncRecord {
        if (table != Table.OFFER) {
            val result = remoteJson.decodeFromJsonElement(DataRow.serializer(), raw).toRecord(table)
            val payload = when (table) {
                Table.PROFILE -> record(table, result.id, result.profile()).data
                Table.ORDER -> record(table, result.id, result.order()).data
                Table.DELIVERY -> record(table, result.id, result.delivery()).data
                Table.CASE -> JsonObject(record(table, result.id, result.case()).data + ("orderId" to result.data.getValue("orderId")))
                Table.ACTIVITY -> record(table, result.id, result.activity()).data
                else -> result.data
            }
            return result.copy(data = payload)
        }
        val offer = remoteJson.decodeFromJsonElement(OfferRow.serializer(), raw)
        val meta = remoteJson.decodeFromJsonElement(OfferResult.serializer(), raw)
        return SyncRecord(table, offer.id, meta.versi, remoteJson.encodeToJsonElement(OfferRow.serializer(), offer) as JsonObject, meta.deleted, meta.updatedAt)
    }

    suspend fun find(key: RecordKey): SyncRecord? = client.from(key.table.readName).select {
        filter { eq("id", key.id) }
        limit(1)
    }.decodeList<JsonObject>().singleOrNull()?.let { decode(key.table, it) }

    suspend fun changesSince(table: Table, cursor: String?): List<SyncRecord> = buildList {
        var offset = 0L
        do {
            val rows = client.from(table.readName).select {
                if (cursor != null) filter { gte("updated_at", cursor) }
                order("updated_at", Order.ASCENDING)
                order("id", Order.ASCENDING)
                range(offset, offset + 199)
            }.decodeList<JsonObject>()
            addAll(rows.map { decode(table, it) })
            offset += rows.size
        } while (rows.size == 200)
    }

    suspend fun visibleVersions(table: Table): Map<String, String> = buildMap {
        var after: String? = null
        do {
            val rows = client.from(table.readName).select(Columns.list("id", table.versionColumn)) {
                after?.let { last -> filter { gt("id", last) } }
                order("id", Order.ASCENDING)
                limit(200)
            }.decodeList<JsonObject>()
            rows.forEach {
                val id = it.getValue("id").jsonPrimitive.content
                put(id, it.getValue(table.versionColumn).jsonPrimitive.content)
                after = id
            }
        } while (rows.size == 200)
    }

    suspend fun upload(account: String, asset: LocalAsset): String {
        val file = File(asset.path.removePrefix("file://"))
        val bytes = withContext(Dispatchers.IO) {
            try {
                if (file.length() > 10 * 1024 * 1024) throw RejectedChange("Ukuran berkas melebihi 10 MB.")
                file.readBytes()
            } catch (_: IOException) {
                throw RejectedChange("Berkas lokal tidak ditemukan. Pilih atau ambil foto lagi.")
            }
        }
        val name = file.name
        val path = "$account/${asset.folder}/$name"
        val bucket = client.storage.from(if (asset.document) "dokumen-tani" else "foto-panen")
        bucket.upload(path, bytes) {
            upsert = true
            contentType = when (file.extension.lowercase()) {
                "pdf" -> ContentType.Application.Pdf
                "png" -> ContentType.Image.PNG
                "webp" -> ContentType.parse("image/webp")
                else -> ContentType.Image.JPEG
            }
        }
        return if (asset.document) "dokumen:$path" else bucket.publicUrl(path)
    }

    suspend fun document(path: String): String =
        client.storage.from("dokumen-tani").createSignedUrl(path.removePrefix("dokumen:"), 2.minutes)

    fun realtime(account: String) = channelFlow {
        val channel = client.channel("tanipadu-$account")
        val tables = listOf(Table.OFFER, Table.ORDER, Table.DELIVERY, Table.CASE, Table.PROFILE, Table.ACTIVITY)
        try {
            tables.forEach { kind ->
                val records = channel.postgresChangeFlow<PostgresAction>("public") { table = kind.nameInDb }
                launch(start = CoroutineStart.UNDISPATCHED) { records.collect { send(Unit) } }
            }
            launch { channel.status.collect { if (it == RealtimeChannel.Status.SUBSCRIBED) send(Unit) } }
            if (withTimeoutOrNull(30_000) { channel.subscribe(blockUntilSubscribed = true) } == null) {
                throw IOException("Realtime belum tersambung")
            }
            awaitCancellation()
        } finally {
            withContext(NonCancellable) { runCatching { client.realtime.removeChannel(channel) } }
        }
    }.buffer(Channel.CONFLATED)
}

@kotlinx.serialization.Serializable
internal data class RatingRow(
    @kotlinx.serialization.SerialName("user_id") val userId: String,
    val rata: Double,
    val jumlah: Int,
)

internal class RejectedChange(message: String) : Exception(message)
internal class SignInRequired : Exception()
