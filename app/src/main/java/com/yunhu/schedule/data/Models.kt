package com.yunhu.schedule.data

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId

/** 노션 📚 COURSES 한 줄 */
@Serializable
data class Course(
    val id: String,
    val name: String,
    val professor: String? = null,
    val days: List<String> = emptyList(),   // "월", "화" ...
    val start: String? = null,              // "09:00"
    val end: String? = null,                // "10:15"
    val room: String? = null,
    val credits: Double? = null,
    val semester: String? = null,
    val status: String? = null,             // 수강 중 / 수강 예정 / 수강 완료 / 휴학/미수강
    val materialsUrl: String? = null,
    val url: String? = null,
) {
    val startTime: LocalTime? get() = parseClock(start)
    val endTime: LocalTime?
        get() = parseClock(end) ?: startTime?.plusMinutes(75) // 끝 시간이 없으면 75분 수업으로 가정
    val dayOfWeeks: List<DayOfWeek> get() = days.mapNotNull { koreanDay(it) }

    /** 시간표·오늘 화면에 보일 과목 (수강 완료·휴학은 제외) */
    val isActive: Boolean get() = status != "수강 완료" && status != "휴학/미수강"
}

/** 노션 과제·시험 한 줄 */
@Serializable
data class Assignment(
    val id: String,
    val title: String,
    val courseIds: List<String> = emptyList(),
    val type: String? = null,               // 과제 / 시험 / 퀴즈 / 발표
    val due: String? = null,                // 노션 날짜 문자열 (ISO)
    val done: Boolean = false,
    val memo: String? = null,
    val url: String? = null,
) {
    val dueAt: Due? get() = parseNotionDate(due)
}

/** 노션 HOME 한 줄 (할 일·메모) */
@Serializable
data class HomeItem(
    val id: String,
    val title: String,
    val category: String? = null,           // Today / This Week / Quick Capture ...
    val date: String? = null,
    val tags: List<String> = emptyList(),
    val created: String? = null,
    val url: String? = null,
) {
    val dateAt: Due? get() = parseNotionDate(date)
}

/** 노션 📋 TASK DATABASE 한 줄 */
@Serializable
data class Task(
    val id: String,
    val title: String,
    val status: String? = null,             // INBOX / NOT STATED / IN PROGRESS / DONE
    val priority: String? = null,           // HIGH / MEDIUM / LOW
    val area: String? = null,               // UNIVERSITY / AI&TECH / PROJECTS / STARTUP / FINANCE / LIFE
    val due: String? = null,
    val url: String? = null,
) {
    val dueAt: Due? get() = parseNotionDate(due)
    val done: Boolean get() = status == "DONE"
}

/** 노션 🚀 PROJECTS DATABASE 한 줄 */
@Serializable
data class Project(
    val id: String,
    val title: String,
    val status: String? = null,             // IDEA / PLANNING / IN PROGRESS / ON HOLD / COMPLETE
    val category: String? = null,
    val priority: String? = null,
    val start: String? = null,
    val target: String? = null,
    val techStack: List<String> = emptyList(),
    val url: String? = null,
) {
    val targetAt: Due? get() = parseNotionDate(target)
}

object TaskStatus {
    const val INBOX = "INBOX"
    const val NOT_STARTED = "NOT STATED"   // 노션 선택지 이름 그대로
    const val IN_PROGRESS = "IN PROGRESS"
    const val DONE = "DONE"
    val ALL = listOf(INBOX, NOT_STARTED, IN_PROGRESS, DONE)

    fun label(s: String?) = when (s) {
        INBOX -> "수집함"
        NOT_STARTED -> "시작 전"
        IN_PROGRESS -> "진행 중"
        DONE -> "완료"
        else -> "상태 없음"
    }
}

/** 마지막으로 받아온 노션 내용 전체 (기기에 캐시) */
@Serializable
data class Snapshot(
    val courses: List<Course> = emptyList(),
    val assignments: List<Assignment> = emptyList(),
    val home: List<HomeItem> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val projects: List<Project> = emptyList(),
    val syncedAt: Long? = null,
)

data class Due(val date: LocalDate, val time: LocalTime?) : Comparable<Due> {
    override fun compareTo(other: Due): Int =
        compareValuesBy(this, other, { it.date }, { it.time ?: LocalTime.MAX })
}

// ---------- 해석 도우미 ----------

private val DAY_MAP = mapOf(
    "월" to DayOfWeek.MONDAY, "화" to DayOfWeek.TUESDAY, "수" to DayOfWeek.WEDNESDAY,
    "목" to DayOfWeek.THURSDAY, "금" to DayOfWeek.FRIDAY, "토" to DayOfWeek.SATURDAY,
    "일" to DayOfWeek.SUNDAY,
)

fun koreanDay(s: String): DayOfWeek? = DAY_MAP[s.trim().take(1)]

fun DayOfWeek.korean(): String = DAY_MAP.entries.first { it.value == this }.key

private val CLOCK = Regex("""(\d{1,2})\s*(?:[:시.]\s*(\d{1,2})?)?""")

/** "09:00", "9:00", "9시 30분", "오후 1:30" 같은 글자를 시각으로 */
fun parseClock(raw: String?): LocalTime? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return null
    val m = CLOCK.find(s) ?: return null
    var h = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: 0
    if (s.contains("오후") && h < 12) h += 12
    if (h !in 0..23 || min !in 0..59) return null
    return LocalTime.of(h, min)
}

/** 노션 날짜("2026-12-01" 또는 "2026-12-01T23:59:00.000+09:00")를 기기 시간대로 */
fun parseNotionDate(raw: String?): Due? {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty()) return null
    return runCatching {
        if (s.length <= 10) {
            Due(LocalDate.parse(s), null)
        } else {
            val dt: LocalDateTime = runCatching {
                OffsetDateTime.parse(s).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime()
            }.getOrElse { LocalDateTime.parse(s.take(19)) }
            Due(dt.toLocalDate(), dt.toLocalTime())
        }
    }.getOrNull()
}
