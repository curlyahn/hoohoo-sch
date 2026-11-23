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
import kotlinx.serialization.json.buildJsonObject
import java.io.File
import java.io.IOException
import java.time.LocalDate

/**
 * 노션이 원본이고, 앱은 마지막으로 받은 내용을 기기에 캐시해 오프라인에서도 보여준다.
 * 앱에서 하는 쓰기: 빠른 메모 추가(HOME), 과제 완료 체크(과제·시험),
 * 할 일 추가·상태 변경(TASK DATABASE).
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
                val courses = api.queryAll(s.coursesDb).map(Parse::course)
                val assignments = api.queryAll(s.assignmentsDb).map(Parse::assignment)
                val home = api.queryAll(s.homeDb).map(Parse::home)
                // 할 일·프로젝트는 통합 연결이 빠져도 일정표는 보이도록 따로 받는다
                val prev = real.value
                val missing = mutableListOf<String>()
                val tasks = runCatching { api.queryAll(s.tasksDb).map(Parse::task) }
                    .getOrElse { missing += "📋 TASK MANAGEMENT"; prev.tasks }
                val projects = runCatching { api.queryAll(s.projectsDb).map(Parse::project) }
                    .getOrElse { missing += "🚀 PROJECTS"; prev.projects }
                val snap = Snapshot(courses, assignments, home, tasks, projects, System.currentTimeMillis())
                real.value = snap
                saveCache(snap)
                val warn = missing.takeIf { it.isNotEmpty() }?.let {
                    "${it.joinToString(", ")} 페이지를 불러오지 못했어요. 노션에서 그 페이지에도 통합을 연결해 주세요"
                }
                _error.value = warn
                warn
            } catch (e: Exception) {
                val msg = e.toFriendlyMessage()
                _error.value = msg
                msg
            } finally {
                _syncing.value = false
            }
        }
    }

    /** HOME에 메모·할 일 추가. today=true면 분류 Today + 오늘 날짜 */
    suspend fun addHomeItem(title: String, today: Boolean): String? = withContext(Dispatchers.IO) {
        val text = title.trim()
        if (text.isEmpty()) return@withContext null
        val s = prefs.current()
        val category = if (today) "Today" else "Quick Capture"
        val date = if (today) LocalDate.now().toString() else null
        if (s.demo) {
            demoState.update {
                it.copy(home = it.home + HomeItem("demo-${System.nanoTime()}", text, category, date))
            }
            return@withContext null
        }
        if (s.token.isBlank()) return@withContext "설정에서 노션 토큰을 먼저 입력해 주세요"
        try {
            val props = buildJsonObject {
                put(Schema.HOME_TITLE, Props.title(text))
                put(Schema.CATEGORY, Props.select(category))
                if (date != null) put(Schema.DATE, Props.date(date))
            }
            val page = NotionApi(s.token).createPage(s.homeDb, props)
            val item = Parse.home(page)
            real.update { it.copy(home = it.home + item) }
            saveCache(real.value)
            null
        } catch (e: Exception) {
            e.toFriendlyMessage()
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
            e.toFriendlyMessage()
        }
    }

    /** TASK DATABASE에 할 일 추가 (상태: 시작 전) */
    suspend fun addTask(title: String, due: LocalDate?, area: String?): String? = withContext(Dispatchers.IO) {
        val text = title.trim()
        if (text.isEmpty()) return@withContext null
        val s = prefs.current()
        if (s.demo) {
            demoState.update {
                it.copy(tasks = it.tasks + Task("demo-${System.nanoTime()}", text, TaskStatus.NOT_STARTED,
                    area = area, due = due?.toString()))
            }
            return@withContext null
        }
        if (s.token.isBlank()) return@withContext "설정에서 노션 토큰을 먼저 입력해 주세요"
        try {
            val props = buildJsonObject {
                put(Schema.TASK_TITLE, Props.title(text))
                put(Schema.TASK_STATUS, Props.select(TaskStatus.NOT_STARTED))
                if (area != null) put(Schema.TASK_AREA, Props.select(area))
                if (due != null) put(Schema.TASK_DUE, Props.date(due.toString()))
            }
            val page = NotionApi(s.token).createPage(s.tasksDb, props)
            real.update { it.copy(tasks = it.tasks + Parse.task(page)) }
            saveCache(real.value)
            null
        } catch (e: Exception) {
            e.toFriendlyMessage()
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

private fun Exception.toFriendlyMessage(): String = when (this) {
    is NotionException -> when {
        code == 401 -> "노션 토큰이 올바르지 않아요. 설정에서 다시 확인해 주세요"
        code == 404 || apiCode == "object_not_found" ->
            "노션 데이터베이스를 찾지 못했어요. 노션에서 UNIVERSITY, MY Personal OS, TASK MANAGEMENT, PROJECTS 페이지에 통합을 연결했는지 확인해 주세요"
        code == 400 && apiCode == "validation_error" -> "노션 속성 이름이 앱과 달라요: $message"
        code == 429 -> "노션 요청이 너무 많아요. 잠시 후 다시 시도해 주세요"
        else -> "노션 오류 ($code): $message"
    }
    is IOException -> "인터넷에 연결할 수 없어요. 저장된 내용을 보여드려요"
    else -> "오류: ${message ?: javaClass.simpleName}"
}
