package com.curlyahn.personalos.data

import android.content.Context
import com.curlyahn.personalos.sync.SyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.util.UUID

data class SyncStatus(
    val running: Boolean = false,
    val lastSync: Long = 0L,
    val error: String? = null,
)

/**
 * 로컬 저장소 + 양방향 동기화.
 *  - 앱에서 저장/삭제 → 즉시 로컬 반영 → 몇 초 뒤 Notion으로 전송 (오프라인이면 연결될 때)
 *  - Notion → 앱: 앱을 열 때, 새로고침 버튼, 백그라운드 15분마다 전체 가져오기
 *  - 충돌 시: 아직 전송 안 된 앱의 수정이 우선, 그 외에는 Notion 내용이 기준
 */
class Repository(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val file = File(ctx.filesDir, "store.json")
    private val fileLock = Any()
    private val syncMutex = Mutex()

    private val _records = MutableStateFlow<List<Record>>(emptyList())
    val records: StateFlow<List<Record>> = _records.asStateFlow()

    private val _status = MutableStateFlow(SyncStatus(lastSync = prefs.getLong("last_sync", 0L)))
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    init {
        load()
    }

    var token: String
        get() = prefs.getString("token", "") ?: ""
        set(v) {
            prefs.edit().putString("token", v.trim()).apply()
        }

    fun dsId(def: DbDef): String =
        prefs.getString("ds_${def.key}", null)?.takeIf { it.isNotBlank() } ?: def.defaultDsId

    fun setDsId(def: DbDef, id: String) {
        prefs.edit().putString("ds_${def.key}", id.trim()).apply()
    }

    fun exists(id: String): Boolean = _records.value.any { it.id == id }

    fun newRecord(def: DbDef): Record =
        Record(id = "local-" + UUID.randomUUID(), db = def.key, values = def.defaults(), state = SyncState.NEW)

    fun pendingCount(): Int = _records.value.count { it.state != SyncState.SYNCED }

    /** 새 기록이거나 수정된 기록 저장 */
    fun save(rec: Record) {
        _records.update { list ->
            val idx = list.indexOfFirst { it.id == rec.id }
            if (idx < 0) {
                list + rec.copy(state = SyncState.NEW)
            } else {
                val old = list[idx]
                val newState = if (old.state == SyncState.NEW) SyncState.NEW else SyncState.DIRTY
                list.toMutableList().also { it[idx] = rec.copy(state = newState) }
            }
        }
        persist()
        SyncScheduler.kick(ctx)
    }

    fun delete(rec: Record) {
        _records.update { list ->
            val old = list.firstOrNull { it.id == rec.id } ?: return@update list
            if (old.state == SyncState.NEW) list.filterNot { it.id == rec.id }
            else list.map { if (it.id == rec.id) it.copy(state = SyncState.DELETED) else it }
        }
        persist()
        SyncScheduler.kick(ctx)
    }

    /** 앱에 저장된 내용 전부 지우기 (전송 안 된 변경도 사라짐) */
    fun resetLocal() {
        _records.value = emptyList()
        persist()
    }

    suspend fun testConnection(): List<String> = withContext(Dispatchers.IO) {
        if (token.isBlank()) return@withContext listOf("토큰을 먼저 입력하세요")
        val api = NotionApi(token)
        Schema.all.map { def ->
            try {
                val ds = api.getDataSource(dsId(def))
                val title = Codec.plain(ds.optJSONArray("title")).ifBlank { "연결됨" }
                "✅ ${def.label} — $title"
            } catch (e: Exception) {
                "❌ ${def.label} — ${e.message}"
            }
        }
    }

    /** @return 오류 없이 끝났으면 true */
    suspend fun sync(): Boolean = withContext(Dispatchers.IO) {
        if (token.isBlank()) {
            _status.update { it.copy(error = "설정에서 Notion 토큰을 입력하세요") }
            return@withContext false
        }
        if (!syncMutex.tryLock()) return@withContext true // 이미 동기화 중
        try {
            _status.update { it.copy(running = true) }
            val api = NotionApi(token)
            val errors = mutableListOf<String>()
            push(api, errors)
            for (def in Schema.all) {
                try {
                    pull(api, def)
                } catch (e: Exception) {
                    errors += "${def.label}: ${e.message}"
                }
            }
            persist()
            val now = System.currentTimeMillis()
            prefs.edit().putLong("last_sync", now).apply()
            _status.value = SyncStatus(
                running = false,
                lastSync = now,
                error = if (errors.isEmpty()) null else errors.joinToString("\n"),
            )
            errors.isEmpty()
        } catch (e: Exception) {
            _status.update { it.copy(running = false, error = e.message ?: e.toString()) }
            false
        } finally {
            syncMutex.unlock()
        }
    }

    private fun push(api: NotionApi, errors: MutableList<String>) {
        for (def in Schema.all) {
            val pending = _records.value.filter { it.db == def.key && it.state != SyncState.SYNCED }
            for (snap in pending) {
                try {
                    when (snap.state) {
                        SyncState.NEW -> {
                            val created = Codec.fromPage(api.createPage(dsId(def), Codec.toProperties(snap, def)), def)
                            _records.update { list ->
                                list.map { r ->
                                    when {
                                        r.id != snap.id -> r.replaceRef(snap.id, created.id)
                                        r.values == snap.values && r.state == SyncState.NEW -> created
                                        else -> r.copy(
                                            id = created.id,
                                            url = created.url,
                                            state = if (r.state == SyncState.DELETED) SyncState.DELETED else SyncState.DIRTY,
                                        )
                                    }
                                }
                            }
                        }
                        SyncState.DIRTY -> {
                            val updated = Codec.fromPage(api.updatePage(snap.id, Codec.toProperties(snap, def)), def)
                            _records.update { list ->
                                list.map { r ->
                                    if (r.id == snap.id && r.state == SyncState.DIRTY && r.values == snap.values) updated else r
                                }
                            }
                        }
                        SyncState.DELETED -> {
                            api.trashPage(snap.id)
                            _records.update { list -> list.filterNot { it.id == snap.id } }
                        }
                        SyncState.SYNCED -> Unit
                    }
                } catch (e: NotionException) {
                    if (e.code == 404 && snap.state != SyncState.NEW) {
                        // Notion에서 이미 지워진 페이지
                        _records.update { list -> list.filterNot { it.id == snap.id } }
                    } else {
                        errors += "${def.label} '${snap.get(def.titleField)}' 전송 실패: ${e.message}"
                    }
                }
            }
        }
        persist()
    }

    private fun pull(api: NotionApi, def: DbDef) {
        val server = api.queryAll(dsId(def)).map { Codec.fromPage(it, def) }
        val serverIds = server.map { it.id }.toHashSet()
        _records.update { list ->
            val localById = list.filter { it.db == def.key }.associateBy { it.id }
            val merged = server.map { s ->
                val local = localById[s.id]
                if (local != null && local.state != SyncState.SYNCED) local else s
            }
            val keepLocal = list.filter { it.db == def.key && it.id !in serverIds && it.state == SyncState.NEW }
            list.filter { it.db != def.key } + merged + keepLocal
        }
    }

    private fun persist() {
        val snapshot = _records.value
        synchronized(fileLock) {
            try {
                val arr = JSONArray()
                snapshot.forEach { arr.put(Codec.toJson(it)) }
                val tmp = File(file.path + ".tmp")
                tmp.writeText(arr.toString())
                if (!tmp.renameTo(file)) {
                    file.writeText(arr.toString())
                    tmp.delete()
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun load() {
        try {
            if (!file.exists()) return
            val arr = JSONArray(file.readText())
            _records.value = (0 until arr.length()).map { Codec.fromJson(arr.getJSONObject(it)) }
        } catch (_: Exception) {
        }
    }
}
