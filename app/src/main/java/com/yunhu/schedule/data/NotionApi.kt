package com.yunhu.schedule.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class NotionException(val code: Int, val apiCode: String?, message: String) : Exception(message)

/** 노션 공식 API (https://developers.notion.com) 최소 구현 */
class NotionApi(private val token: String) {

    private val json = Json { ignoreUnknownKeys = true }

    private fun call(method: String, path: String, body: JsonObject? = null): JsonObject {
        val rb = body?.toString()?.toRequestBody(JSON_TYPE)
        val req = Request.Builder()
            .url("https://api.notion.com/v1/$path")
            .header("Authorization", "Bearer $token")
            .header("Notion-Version", NOTION_VERSION)
            .method(method, rb)
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            val obj = runCatching { json.parseToJsonElement(text) as? JsonObject }.getOrNull()
            if (!resp.isSuccessful) {
                throw NotionException(
                    resp.code,
                    obj?.str("code"),
                    obj?.str("message") ?: "HTTP ${resp.code}",
                )
            }
            return obj ?: JsonObject(emptyMap())
        }
    }

    /** 데이터베이스의 모든 행 (100개씩 나눠 받음) */
    fun queryAll(databaseId: String): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        var cursor: String? = null
        do {
            val body = buildJsonObject {
                put("page_size", 100)
                cursor?.let { put("start_cursor", it) }
            }
            val res = call("POST", "databases/$databaseId/query", body)
            (res["results"] as? JsonArray)?.forEach { (it as? JsonObject)?.let(out::add) }
            val more = (res["has_more"] as? JsonPrimitive)?.booleanOrNull == true
            cursor = if (more) res.str("next_cursor") else null
        } while (cursor != null)
        return out
    }

    fun createPage(databaseId: String, properties: JsonObject): JsonObject =
        call("POST", "pages", buildJsonObject {
            put("parent", buildJsonObject { put("database_id", databaseId) })
            put("properties", properties)
        })

    fun updatePage(pageId: String, properties: JsonObject): JsonObject =
        call("PATCH", "pages/$pageId", buildJsonObject { put("properties", properties) })

    companion object {
        private const val NOTION_VERSION = "2022-06-28"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        private val client = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}

// ---------- 노션 속성 이름 (노션에서 이름을 바꾸면 여기도 바꿔야 함) ----------

object Schema {
    // 📚 COURSES
    const val PROFESSOR = "교수님"
    const val DAYS = "수업요일"
    const val START = "시작 시간"
    const val END = "종료 시간"
    const val ROOM = "강의실"
    const val CREDITS = "학점"
    const val SEMESTER = "학기"
    const val STATUS = "과목 상태"
    const val MATERIALS = "수업자료"

    // 과제·시험
    const val ASSIGNMENT_TITLE = "제목"
    const val COURSE = "과목"
    const val TYPE = "종류"
    const val DUE = "마감일"
    const val DONE = "완료"
    const val MEMO = "메모"

    // HOME
    const val CATEGORY = "분류"
    const val TAGS = "태그"
    const val DATE = "날짜"
    const val CREATED = "생성일"
    const val HOME_TITLE = "이름"

    // 📋 TASK DATABASE
    const val TASK_TITLE = "TASK"
    const val TASK_STATUS = "STATUS"
    const val TASK_PRIORITY = "PRIORITY"
    const val TASK_AREA = "AREA"
    const val TASK_DUE = "DUE DATE"

    // 🚀 PROJECTS DATABASE
    const val PROJECT_STATUS = "STATUS"
    const val PROJECT_CATEGORY = "CATEGORY"
    const val PROJECT_PRIORITY = "PRIORITY"
    const val PROJECT_START = "START DATE"
    const val PROJECT_TARGET = "TARGET DATE"
    const val PROJECT_TECH = "TECH STACK"
}

// ---------- 노션 페이지 → 앱 모델 ----------

object Parse {
    fun course(page: JsonObject) = Course(
        id = page.str("id").orEmpty(),
        name = page.title().orEmpty(),
        professor = page.text(Schema.PROFESSOR),
        days = page.names(Schema.DAYS),
        start = page.text(Schema.START),
        end = page.text(Schema.END),
        room = page.text(Schema.ROOM),
        credits = page.number(Schema.CREDITS),
        semester = page.text(Schema.SEMESTER),
        status = page.text(Schema.STATUS),
        materialsUrl = page.text(Schema.MATERIALS),
        url = page.str("url"),
    )

    fun assignment(page: JsonObject) = Assignment(
        id = page.str("id").orEmpty(),
        title = page.title().orEmpty(),
        courseIds = page.relationIds(Schema.COURSE),
        type = page.text(Schema.TYPE),
        due = page.dateStart(Schema.DUE),
        done = page.checkbox(Schema.DONE),
        memo = page.text(Schema.MEMO),
        url = page.str("url"),
    )

    fun home(page: JsonObject) = HomeItem(
        id = page.str("id").orEmpty(),
        title = page.title().orEmpty(),
        category = page.text(Schema.CATEGORY),
        date = page.dateStart(Schema.DATE),
        tags = page.names(Schema.TAGS),
        created = page.text(Schema.CREATED) ?: page.str("created_time"),
        url = page.str("url"),
    )

    fun task(page: JsonObject) = Task(
        id = page.str("id").orEmpty(),
        title = page.title().orEmpty(),
        status = page.text(Schema.TASK_STATUS),
        priority = page.text(Schema.TASK_PRIORITY),
        area = page.text(Schema.TASK_AREA),
        due = page.dateStart(Schema.TASK_DUE),
        url = page.str("url"),
    )

    fun project(page: JsonObject) = Project(
        id = page.str("id").orEmpty(),
        title = page.title().orEmpty(),
        status = page.text(Schema.PROJECT_STATUS),
        category = page.text(Schema.PROJECT_CATEGORY),
        priority = page.text(Schema.PROJECT_PRIORITY),
        start = page.dateStart(Schema.PROJECT_START),
        target = page.dateStart(Schema.PROJECT_TARGET),
        techStack = page.names(Schema.PROJECT_TECH),
        url = page.str("url"),
    )
}

// ---------- 앱 → 노션 속성 ----------

object Props {
    fun title(text: String) = buildJsonObject {
        put("title", buildJsonArray {
            add(buildJsonObject { put("text", buildJsonObject { put("content", text) }) })
        })
    }

    fun select(name: String) = buildJsonObject { put("select", buildJsonObject { put("name", name) }) }

    fun date(isoDate: String) = buildJsonObject { put("date", buildJsonObject { put("start", isoDate) }) }

    fun checkbox(on: Boolean) = buildJsonObject { put("checkbox", on) }

    fun relation(ids: List<String>) = buildJsonObject {
        put("relation", buildJsonArray { ids.forEach { id -> add(buildJsonObject { put("id", id) }) } })
    }
}

// ---------- JSON 도우미 ----------

internal fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull

private fun JsonObject.prop(name: String): JsonObject? =
    (this["properties"] as? JsonObject)?.get(name) as? JsonObject

private fun richText(el: JsonElement?): String? =
    (el as? JsonArray)?.joinToString("") { (it as? JsonObject)?.str("plain_text").orEmpty() }
        ?.trim()?.ifEmpty { null }

/** 이름과 상관없이 제목(title) 속성 */
private fun JsonObject.title(): String? {
    val props = this["properties"] as? JsonObject ?: return null
    val t = props.values.firstOrNull { (it as? JsonObject)?.str("type") == "title" } as? JsonObject
    return richText(t?.get("title"))
}

/** 글자·선택·URL·숫자·시간 속성을 글자로 */
private fun JsonObject.text(name: String): String? {
    val p = prop(name) ?: return null
    val type = p.str("type") ?: return null
    val v = p[type]
    return when (type) {
        "title", "rich_text" -> richText(v)
        "select", "status" -> (v as? JsonObject)?.str("name")
        "multi_select" -> (v as? JsonArray)?.mapNotNull { (it as? JsonObject)?.str("name") }
            ?.joinToString(", ")?.ifEmpty { null }
        "url", "email", "phone_number", "created_time", "last_edited_time" ->
            (v as? JsonPrimitive)?.contentOrNull?.ifBlank { null }
        "number" -> (v as? JsonPrimitive)?.contentOrNull
        "date" -> (v as? JsonObject)?.str("start")
        "formula" -> (v as? JsonObject)?.let { f -> f.str("string") ?: f.str("number") }
        else -> null
    }
}

private fun JsonObject.names(name: String): List<String> {
    val p = prop(name) ?: return emptyList()
    return when (p.str("type")) {
        "multi_select" -> (p["multi_select"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.str("name") }.orEmpty()
        else -> text(name)?.split(",", " ", "/")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
    }
}

private fun JsonObject.number(name: String): Double? =
    (prop(name)?.get("number") as? JsonPrimitive)?.doubleOrNull

private fun JsonObject.dateStart(name: String): String? =
    (prop(name)?.get("date") as? JsonObject)?.str("start")

private fun JsonObject.checkbox(name: String): Boolean =
    (prop(name)?.get("checkbox") as? JsonPrimitive)?.booleanOrNull == true

private fun JsonObject.relationIds(name: String): List<String> =
    (prop(name)?.get("relation") as? JsonArray)
        ?.mapNotNull { (it as? JsonObject)?.str("id") }.orEmpty()

/** 비교용: 대시 없는 소문자 ID */
fun String.compactId(): String = replace("-", "").lowercase()
