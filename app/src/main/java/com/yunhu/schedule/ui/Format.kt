package com.yunhu.schedule.ui

import com.yunhu.schedule.data.Course
import com.yunhu.schedule.data.Due
import com.yunhu.schedule.data.compactId
import com.yunhu.schedule.data.korean
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

fun LocalTime.hm(): String = "%02d:%02d".format(hour, minute)

fun LocalDate.koreanHeader(): String =
    "${monthValue}월 ${dayOfMonth}일 ${dayOfWeek.getDisplayName(TextStyle.FULL, Locale.KOREAN)}"

fun LocalDate.short(): String = "$monthValue/$dayOfMonth(${dayOfWeek.korean()})"

fun Due.label(): String = buildString {
    append(date.short())
    time?.let { append(" ").append(it.hm()) }
}

/** D-day 표시: 지남 → D+n, 오늘 → D-day, 앞으로 → D-n */
fun Due.dday(today: LocalDate = LocalDate.now()): String {
    val n = ChronoUnit.DAYS.between(today, date)
    return when {
        n == 0L -> "D-day"
        n > 0 -> "D-$n"
        else -> "D+${-n}"
    }
}

fun Due.daysFrom(today: LocalDate = LocalDate.now()): Long = ChronoUnit.DAYS.between(today, date)

fun Course.timeRange(): String? {
    val s = startTime ?: return null
    val e = endTime
    return if (e != null) "${s.hm()}–${e.hm()}" else s.hm()
}

/** 과제의 과목 ID 목록 → 과목 이름 */
fun courseNames(ids: List<String>, courses: List<Course>): String? {
    if (ids.isEmpty()) return null
    val byId = courses.associateBy { it.id.compactId() }
    return ids.mapNotNull { byId[it.compactId()]?.name?.ifBlank { null } }.joinToString(", ").ifEmpty { null }
}

fun syncedLabel(millis: Long?): String {
    if (millis == null) return "아직 불러온 적 없음"
    val mins = (System.currentTimeMillis() - millis) / 60000
    return when {
        mins < 1 -> "방금 동기화"
        mins < 60 -> "${mins}분 전 동기화"
        mins < 60 * 24 -> "${mins / 60}시간 전 동기화"
        else -> "${mins / 60 / 24}일 전 동기화"
    }
}
