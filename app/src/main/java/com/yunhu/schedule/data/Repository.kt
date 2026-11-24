package com.yunhu.schedule.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/**
 * 노션이 원본이고, 앱은 마지막으로 받은 내용을 기기에 캐시해 오프라인에서도 보여준다.
 * 앱에서 하는 쓰기: 할 일 추가·상태 변경(TASK DATABASE), 과제·시험 추가·완료 체크.
 */
class Repository(context: Context) {

    val prefs = Prefs(context)
    private val cacheFile = File(context.filesDir, "snapshot.json")
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val mutex = Mutex()

    private val real = MutableStateFlow(loadCache())
    private val demoState = MutableStateFlow(Demo.snapshot())

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** 화면에 보일 내용: 데모 모드면 예시 데이터 */
    val snapshot: Flow<Snapshot> =
        combine(real, demoState, prefs.settings) { r, d, s -> if (s.demo) d else r }

    /** 노션에서 전부 다시 받아온다. 실패하면 오류 메시지를 돌려준다. */
    suspend fun sync(): String? = withContext(Dispatchers.IO) {
        mutex.withLock {
            val s = prefs.current()
            if (s.demo) {
                demoState.value = Demo.snapshot()
                return@withLock null
            }
            if (s.token.isBlank()) {
                val msg = "설정에서 노션 토큰을 입력하면 일정표를 불러와요"
                _error.value = msg
                return@withLock msg
            }
            _syncing.value = true
            try {
                val api = NotionApi(s.token)
                val prev = real.value
                val failed = mutableListOf<Pair<String, Exception>>()

                // 데이터베이스마다 따로 받는다: 하나가 실패해도 나머지는 보인다
                fun <T> load(name: String, id: String, fallback: List<T>, parse: (JsonObject) -> T): List<T> =
                    try {
                        api.queryAll(id).map(parse)
                    } catch (e: Exception) {
                        failed += name to e
                        fallback
                    }

                val courses = load("🎓 UNIVERSITY(COURSES)", s.coursesDb, prev.courses, Parse::course)
                val assignments = load("🎓 UNIVERSITY(과제·시험)", s.assignmentsDb, prev.assignments, Parse::assignment)
                val tasks = load("📋 TASK MANAGEMENT", s.tasksDb, prev.tasks, Parse::task)
                val projects = load("🚀 PROJECTS", s.projectsDb, prev.projects, Parse::project)

                if (failed.size < 4) {
                    // HOME 데이터베이스는 노션에서 삭제돼 더 이상 받지 않는다 (기록은 TASK DATABASE로)
                    val snap = Snapshot(courses, assignments, emptyList(), tasks, projects, System.currentTimeMillis())
                    real.value = snap
                    saveCache(snap)
                }
                val msg = when {
                    failed.isEmpty() -> null
                    failed.any { it.second is IOException } -> "인터넷에 연결할 수 없어요. 저장된 내용을 보여드려요"
                    failed.any { (it.second as? NotionException)?.code in listOf(401, 403) } ->
                        failed.first { it.second is NotionException && (it.second as NotionException).code in listOf(401, 403) }
                            .second.toFriendlyMessage()
                    else -> failed.joinToString(", ") { it.first } +
                        " 를 불러오지 못했어요. 노션에서 그 페이지 ··· → 연결에 통합을 추가해 주세요"
                }
                _error.value = msg
                msg
            } catch (e: Exception) {
                val msg = e.toFriendlyMessage()
                _error.value = msg
                msg
            } finally {
                _syncing.value = false
            }
        }
    }

    /** 과제 완료 체크. 화면은 먼저 바꾸고, 노션 저장이 실패하면 되돌린다. */
    suspend fun setDone(item: Assignment, done: Boolean): String? = withContext(Dispatchers.IO) {
        val s = prefs.current()
        val target = if (s.demo) demoState else real
        target.update { snap ->
            snap.copy(assignments = snap.assignments.map { if (it.id == item.id) it.copy(done = done) else it })
        }
        if (s.demo) return@withContext null
        try {
            NotionApi(s.token).updatePage(item.id, buildJsonObject { put(Schema.DONE, Props.checkbox(done)) })
            saveCache(real.value)
            null
        } catch (e: Exception) {
            real.update { snap ->
                snap.copy(assignments = snap.assignments.map { if (it.id == item.id) it.copy(done = !done) else it })
            }
            e.toFriendlyMessage()
        }
    }

    /** 할 일 상태 변경. 화면은 먼저 바꾸고, 노션 저장이 실패하면 되돌린다. */
    suspend fun setTaskStatus(item: Task, status: String): String? = withContext(Dispatchers.IO) {
        val s = prefs.current()
        val target = if (s.demo) demoState else real
        val before = item.status
        target.update { snap ->
            snap.copy(tasks = snap.tasks.map { if (it.id == item.id) it.copy(status = status) else it })
        }
        if (s.demo) return@withContext null
        try {
            NotionApi(s.token).updatePage(item.id, buildJsonObject { put(Schema.TASK_STATUS, Props.select(status)) })
            saveCache(real.value)
            null
        } catch (e: Exception) {
            real.update { snap ->
                snap.copy(tasks = snap.tasks.map { if (it.id == item.id) it.copy(status = before) else it })
            }
            e.toFriendlyMessage("📋 TASK MANAGEMENT")
        }
    }

    /** TASK DATABASE에 할 일 추가 (상태: 시작 전) */
    suspend fun addTask(title: String, due: LocalDate?, area: String?): String? = withContext(Dispatchers.IO) {
        val text = title.trim()
        if (text.isEmpty()) return@withContext null
        val s = prefs.current()
        if (s.demo) {
            demoState.update {
                it.copy(tasks = it.tasks + Task("demo-${System.nanoTime()}", text,
                    if (due == null) TaskStatus.INBOX else TaskStatus.NOT_STARTED,
                    area = area, due = due?.toString()))
            }
            return@withContext null
        }
        if (s.token.isBlank()) return@withContext "설정에서 노션 토큰을 먼저 입력해 주세요"
        try {
            val props = buildJsonObject {
                put(Schema.TASK_TITLE, Props.title(text))
                put(Schema.TASK_STATUS, Props.select(if (due == null) TaskStatus.INBOX else TaskStatus.NOT_STARTED))
                if (area != null) put(Schema.TASK_AREA, Props.select(area))
                if (due != null) put(Schema.TASK_DUE, Props.date(due.toString()))
            }
            val page = NotionApi(s.token).createPage(s.tasksDb, props)
            real.update { it.copy(tasks = it.tasks + Parse.task(page)) }
            saveCache(real.value)
            null
        } catch (e: Exception) {
            e.toFriendlyMessage("📋 TASK MANAGEMENT")
        }
    }

    /** 과제·시험 추가 */
    suspend fun addAssignment(title: String, type: String, due: LocalDate?, courseId: String?): String? =
        withContext(Dispatchers.IO) {
            val text = title.trim()
            if (text.isEmpty()) return@withContext null
            val s = prefs.current()
            if (s.demo) {
                demoState.update {
                    it.copy(assignments = it.assignments + Assignment("demo-${System.nanoTime()}", text,
                        listOfNotNull(courseId), type, due?.toString()))
                }
                return@withContext null
            }
            if (s.token.isBlank()) return@withContext "설정에서 노션 토큰을 먼저 입력해 주세요"
            try {
                val props = buildJsonObject {
                    put(Schema.ASSIGNMENT_TITLE, Props.title(text))
                    put(Schema.TYPE, Props.select(type))
                    if (due != null) put(Schema.DUE, Props.date(due.toString()))
                    if (courseId != null) put(Schema.COURSE, Props.relation(listOf(courseId)))
                }
                val page = NotionApi(s.token).createPage(s.assignmentsDb, props)
                real.update { it.copy(assignments = it.assignments + Parse.assignment(page)) }
                saveCache(real.value)
                null
            } catch (e: Exception) {
                e.toFriendlyMessage("🎓 UNIVERSITY")
            }
        }

    fun clearError() {
        _error.value = null
    }

    private fun loadCache(): Snapshot = runCatching {
        if (cacheFile.exists()) json.decodeFromString(Snapshot.serializer(), cacheFile.readText()) else Snapshot()
    }.getOrElse { Snapshot() }

    private fun saveCache(snap: Snapshot) {
        runCatching {
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(json.encodeToString(Snapshot.serializer(), snap))
            tmp.renameTo(cacheFile)
        }
    }
}

private fun Exception.toFriendlyMessage(page: String? = null): String = when (this) {
    is NotionException -> when {
        code == 401 -> "노션 토큰이 올바르지 않아요. 설정에서 다시 확인해 주세요"
        code == 403 || apiCode == "restricted_resource" ->
            "노션 통합 권한이 부족해요. notion.so/profile/integrations에서 통합의 콘텐츠 읽기·업데이트·입력을 모두 켜 주세요"
        code == 404 || apiCode == "object_not_found" ->
            if (page != null) "노션 $page 페이지에 통합이 연결돼 있지 않아요. 그 페이지 ··· → 연결에서 통합을 추가해 주세요"
            else "노션 데이터베이스를 찾지 못했어요. UNIVERSITY, TASK MANAGEMENT, PROJECTS 페이지에 통합을 연결했는지 확인해 주세요"
        code == 400 && apiCode == "validation_error" -> "노션 속성이 앱과 달라요: $message"
        code == 429 -> "노션 요청이 너무 많아요. 잠시 후 다시 시도해 주세요"
        else -> "노션 오류 ($code): $message"
    }
    is IOException -> "인터넷에 연결할 수 없어요. 잠시 후 다시 시도해 주세요"
    else -> "오류: ${message ?: javaClass.simpleName}"
}
