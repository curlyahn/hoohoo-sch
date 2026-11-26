package com.curlyahn.personalos.data

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.floor

class NotionException(val code: Int, message: String) : Exception(message)

/** Notion 공식 REST API (버전 2025-09-03, data source 기반) */
class NotionApi(private val token: String) {

    companion object {
        private const val BASE = "https://api.notion.com/v1/"
        private const val VERSION = "2025-09-03"
        private val JSON_TYPE = "application/json; charset=utf-8".toMediaType()
        private val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(40, TimeUnit.SECONDS)
            .build()
    }

    private fun call(method: String, path: String, body: JSONObject? = null): JSONObject {
        for (attempt in 0..4) {
            val reqBody = if (method == "GET") null else (body ?: JSONObject()).toString().toRequestBody(JSON_TYPE)
            val req = Request.Builder()
                .url(BASE + path)
                .header("Authorization", "Bearer $token")
                .header("Notion-Version", VERSION)
                .method(method, reqBody)
                .build()
            val (code, text, retryAfter) = try {
                client.newCall(req).execute().use { r ->
                    Triple(r.code, r.body?.string().orEmpty(), r.header("Retry-After"))
                }
            } catch (e: IOException) {
                throw NotionException(-1, "네트워크 오류: ${e.message}")
            }
            if ((code == 429 || code >= 500) && attempt < 4) {
                val waitSec = retryAfter?.toLongOrNull() ?: (attempt + 1).toLong()
                Thread.sleep((waitSec * 1000L).coerceAtMost(10_000L))
                continue
            }
            if (code !in 200..299) throw NotionException(code, friendly(code, text))
            return JSONObject(text)
        }
        throw NotionException(429, "Notion 요청이 너무 많습니다. 잠시 후 다시 시도하세요.")
    }

    private fun friendly(code: Int, text: String): String {
        val msg = try { JSONObject(text).optString("message") } catch (e: Exception) { text.take(200) }
        return when (code) {
            401 -> "토큰이 올바르지 않습니다 (401)"
            403 -> "권한 없음 — 통합의 읽기/수정/삽입 권한을 확인하세요 (403)"
            404 -> "찾을 수 없음 — 해당 Notion 페이지에 통합을 연결했는지 확인하세요 (404)"
            else -> "$msg ($code)"
        }
    }

    fun queryAll(dsId: String): List<JSONObject> {
        val out = mutableListOf<JSONObject>()
        var cursor: String? = null
        do {
            val body = JSONObject().put("page_size", 100)
            if (cursor != null) body.put("start_cursor", cursor)
            val res = call("POST", "data_sources/$dsId/query", body)
            val arr = res.optJSONArray("results") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("object") == "page" && !o.optBoolean("in_trash") && !o.optBoolean("archived")) out += o
            }
            cursor = if (res.optBoolean("has_more")) {
                res.optString("next_cursor").takeIf { it.isNotBlank() && it != "null" }
            } else null
        } while (cursor != null)
        return out
    }

    fun createPage(dsId: String, props: JSONObject): JSONObject = call(
        "POST", "pages",
        JSONObject()
            .put("parent", JSONObject().put("type", "data_source_id").put("data_source_id", dsId))
            .put("properties", props),
    )

    fun updatePage(id: String, props: JSONObject): JSONObject =
        call("PATCH", "pages/$id", JSONObject().put("properties", props))

    fun trashPage(id: String): JSONObject =
        call("PATCH", "pages/$id", JSONObject().put("in_trash", true))

    fun getDataSource(dsId: String): JSONObject = call("GET", "data_sources/$dsId")
}

/** Notion JSON <-> Record 변환 */
object Codec {
    fun plain(arr: JSONArray?): String {
        if (arr == null) return ""
        val sb = StringBuilder()
        for (i in 0 until arr.length()) sb.append(arr.getJSONObject(i).optString("plain_text"))
        return sb.toString()
    }

    private fun rich(text: String): JSONArray {
        val arr = JSONArray()
        text.chunked(2000).forEach {
            arr.put(JSONObject().put("type", "text").put("text", JSONObject().put("content", it)))
        }
        return arr
    }

    private fun names(arr: JSONArray?, key: String): String {
        if (arr == null) return ""
        return encodeList((0 until arr.length()).map { arr.getJSONObject(it).optString(key) })
    }

    fun fmtNum(d: Double): String =
        if (d == floor(d) && abs(d) < 1e15) d.toLong().toString() else d.toString()

    fun fromPage(page: JSONObject, def: DbDef): Record {
        val props = page.optJSONObject("properties") ?: JSONObject()
        val v = mutableMapOf<String, String>()
        for (f in def.fields) {
            val p = props.optJSONObject(f.name) ?: continue
            when (f.type) {
                FType.TITLE -> v[f.name] = plain(p.optJSONArray("title"))
                FType.TEXT -> v[f.name] = plain(p.optJSONArray("rich_text"))
                FType.NUMBER -> if (!p.isNull("number")) v[f.name] = fmtNum(p.optDouble("number"))
                FType.SELECT -> p.optJSONObject("select")?.let { v[f.name] = it.optString("name") }
                FType.MULTI -> v[f.name] = names(p.optJSONArray("multi_select"), "name")
                FType.DATE -> p.optJSONObject("date")?.let { d ->
                    v[f.name] = d.optString("start")
                    if (!d.isNull("end")) v[f.name + END] = d.optString("end")
                }
                FType.CHECKBOX -> v[f.name] = p.optBoolean("checkbox").toString()
                FType.URL -> if (!p.isNull("url")) v[f.name] = p.optString("url")
                FType.RELATION -> v[f.name] = names(p.optJSONArray("relation"), "id")
            }
        }
        return Record(
            id = page.getString("id"),
            db = def.key,
            values = v,
            lastEdited = page.optString("last_edited_time"),
            url = page.optString("url"),
            state = SyncState.SYNCED,
        )
    }

    fun toProperties(r: Record, def: DbDef): JSONObject {
        val props = JSONObject()
        for (f in def.fields) {
            if (f.readOnly) continue
            val raw = r.values[f.name] ?: ""
            val obj = JSONObject()
            when (f.type) {
                FType.TITLE -> obj.put("title", rich(raw))
                FType.TEXT -> obj.put("rich_text", rich(raw))
                FType.NUMBER -> {
                    val n: Any = raw.replace(",", "").trim().toDoubleOrNull() ?: JSONObject.NULL
                    obj.put("number", n)
                }
                FType.SELECT -> {
                    val s: Any = if (raw.isBlank()) JSONObject.NULL else JSONObject().put("name", raw)
                    obj.put("select", s)
                }
                FType.MULTI -> {
                    val arr = JSONArray()
                    decodeList(raw).forEach { arr.put(JSONObject().put("name", it)) }
                    obj.put("multi_select", arr)
                }
                FType.DATE -> {
                    val d: Any = if (raw.isBlank()) JSONObject.NULL else {
                        val o = JSONObject().put("start", raw)
                        val end = r.values[f.name + END]
                        if (!end.isNullOrBlank() && end > raw) o.put("end", end)
                        o
                    }
                    obj.put("date", d)
                }
                FType.CHECKBOX -> obj.put("checkbox", raw == "true")
                FType.URL -> {
                    val u: Any = if (raw.isBlank()) JSONObject.NULL else raw.trim()
                    obj.put("url", u)
                }
                FType.RELATION -> {
                    val arr = JSONArray()
                    decodeList(raw).filterNot { it.startsWith("local-") }
                        .forEach { arr.put(JSONObject().put("id", it)) }
                    obj.put("relation", arr)
                }
            }
            props.put(f.name, obj)
        }
        return props
    }

    fun toJson(r: Record): JSONObject {
        val v = JSONObject()
        r.values.forEach { (k, value) -> v.put(k, value) }
        return JSONObject()
            .put("id", r.id).put("db", r.db).put("le", r.lastEdited)
            .put("url", r.url).put("st", r.state.name).put("v", v)
    }

    fun fromJson(o: JSONObject): Record {
        val vo = o.optJSONObject("v") ?: JSONObject()
        val v = mutableMapOf<String, String>()
        val keys = vo.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            v[k] = vo.optString(k)
        }
        val st = runCatching { SyncState.valueOf(o.optString("st")) }.getOrDefault(SyncState.SYNCED)
        return Record(o.getString("id"), o.getString("db"), v, o.optString("le"), o.optString("url"), st)
    }
}
