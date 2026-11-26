package com.curlyahn.personalos.data

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToLong

enum class SyncState { SYNCED, NEW, DIRTY, DELETED }

/** Notion 페이지 한 개(데이터베이스의 한 행). 값은 모두 문자열로 보관. */
data class Record(
    val id: String,
    val db: String,
    val values: Map<String, String>,
    val lastEdited: String = "",
    val url: String = "",
    val state: SyncState = SyncState.SYNCED,
) {
    fun get(field: String): String = values[field] ?: ""
    fun list(field: String): List<String> = decodeList(values[field])
    fun bool(field: String): Boolean = values[field] == "true"
    fun num(field: String): Double? = values[field]?.replace(",", "")?.toDoubleOrNull()

    fun replaceRef(old: String, new: String): Record {
        if (values.values.none { it.contains(old) }) return this
        return copy(values = values.mapValues { (_, v) ->
            if (v.contains(old)) encodeList(decodeList(v).map { if (it == old) new else it }) else v
        })
    }
}

const val END = "#end"
private const val SEP = "\u001F"

fun encodeList(l: List<String>): String = l.filter { it.isNotBlank() }.joinToString(SEP)
fun decodeList(s: String?): List<String> = if (s.isNullOrEmpty()) emptyList() else s.split(SEP).filter { it.isNotEmpty() }

fun List<Record>.of(def: DbDef): List<Record> = filter { it.db == def.key && it.state != SyncState.DELETED }

fun money(v: Double): String = NumberFormat.getNumberInstance(Locale.KOREA).format(v.roundToLong()) + "원"

object DateUtil {
    val DAYS = listOf("월", "화", "수", "목", "금", "토", "일")
    private val zone: ZoneId get() = ZoneId.systemDefault()
    private val dtFmt = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")

    fun today(): LocalDate = LocalDate.now()

    fun parseDate(s: String?): LocalDate? {
        if (s.isNullOrBlank()) return null
        return try {
            if (s.length > 10 && s.contains('T')) OffsetDateTime.parse(s).atZoneSameInstant(zone).toLocalDate()
            else LocalDate.parse(s.take(10))
        } catch (e: Exception) {
            try { LocalDate.parse(s.take(10)) } catch (e2: Exception) { null }
        }
    }

    fun parseTime(s: String?): LocalTime? {
        if (s.isNullOrBlank() || !s.contains('T')) return null
        return try {
            OffsetDateTime.parse(s).atZoneSameInstant(zone).toLocalTime()
        } catch (e: Exception) {
            try { LocalDateTime.parse(s.take(19)).toLocalTime() } catch (e2: Exception) { null }
        }
    }

    /** 날짜만 → "2026-11-26", 시간 포함 → "2026-11-26T09:00:00+09:00" */
    fun compose(d: LocalDate, t: LocalTime?): String =
        if (t == null) d.toString()
        else ZonedDateTime.of(d, t.withSecond(0).withNano(0), zone).format(dtFmt)

    fun dayName(d: LocalDate): String = DAYS[d.dayOfWeek.value - 1]

    fun fmtDate(d: LocalDate): String {
        val base = "${d.monthValue}/${d.dayOfMonth} (${dayName(d)})"
        return if (d.year != today().year) "${d.year}/$base" else base
    }

    fun fmtTime(t: LocalTime): String = "%02d:%02d".format(t.hour, t.minute)

    fun display(s: String?): String {
        val d = parseDate(s) ?: return ""
        val t = parseTime(s)
        return fmtDate(d) + (t?.let { " " + fmtTime(it) } ?: "")
    }

    fun daysUntil(d: LocalDate): Long = ChronoUnit.DAYS.between(today(), d)

    fun dday(d: LocalDate): String {
        val n = daysUntil(d)
        return when {
            n == 0L -> "D-DAY"
            n > 0 -> "D-$n"
            else -> "D+${-n}"
        }
    }
}
