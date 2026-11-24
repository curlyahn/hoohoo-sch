package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Assignment
import com.yunhu.schedule.data.Course
import com.yunhu.schedule.data.HomeItem
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.data.Task
import com.yunhu.schedule.ui.components.AssignmentRow
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.Chip
import com.yunhu.schedule.ui.components.EmptyHint
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.daysFrom
import com.yunhu.schedule.ui.koreanHeader
import com.yunhu.schedule.ui.syncedLabel
import com.yunhu.schedule.ui.timeRange
import com.yunhu.schedule.ui.theme.Yh
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** 오늘 볼 할 일: 날짜가 오늘이거나, 날짜 없이 분류가 Today인 HOME 항목 */
fun todayItems(home: List<HomeItem>, today: LocalDate): List<HomeItem> =
    home.filter { it.title.isNotBlank() }
        .filter { item ->
            val d = item.dateAt?.date
            if (d != null) d == today else item.category == "Today"
        }

/** 오늘 요일 수업 (시간 순, 시간 없는 과목은 뒤로) */
fun todayCourses(courses: List<Course>, today: LocalDate): List<Course> =
    courses.filter { it.isActive && today.dayOfWeek in it.dayOfWeeks }
        .sortedWith(compareBy<Course, LocalTime?>(nullsLast()) { it.startTime })

/** 마감 임박: 끝나지 않았고 지났거나 7일 안 */
fun upcoming(assignments: List<Assignment>, today: LocalDate): List<Assignment> =
    assignments.filter { !it.done && it.title.isNotBlank() }
        .filter { a -> a.dueAt?.let { it.daysFrom(today) <= 7 } == true }
        .sortedBy { it.dueAt }

@Composable
fun TodayScreen(
    snap: Snapshot,
    now: LocalDateTime,
    contentPadding: PaddingValues,
    onToggle: (Assignment) -> Unit,
    onTaskStatus: (Task, String) -> Unit,
    onOpen: (String?) -> Unit,
) {
    val today = now.toLocalDate()
    val classes = todayCourses(snap.courses, today)
    val todos = todayItems(snap.home, today)
    val tasks = todayTasks(snap.tasks, today)
    val activeProjects = snap.projects.filter { it.status == "IN PROGRESS" }
    val dues = upcoming(snap.assignments, today)

    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            Column(Modifier.padding(top = 8.dp)) {
                Text(today.koreanHeader(), style = MaterialTheme.typography.displaySmall, color = Yh.Text)
                Text(syncedLabel(snap.syncedAt), style = MaterialTheme.typography.bodySmall, color = Yh.Faint)
            }
        }

        item { SectionTitle("오늘 수업", trailing = if (classes.isNotEmpty()) "${classes.size}개" else null) }
        item {
            Card {
                if (classes.isEmpty()) {
                    EmptyHint(
                        if (snap.courses.isEmpty()) "아직 과목이 없어요. 노션 COURSES에 과목을 넣으면 여기에 나와요."
                        else "오늘은 수업이 없어요.",
                    )
                } else {
                    val nowT = now.toLocalTime()
                    val nextIdx = classes.indexOfFirst { c -> c.startTime?.let { it > nowT } == true }
                    classes.forEachIndexed { i, c ->
                        if (i > 0) HorizontalDivider(color = Yh.Line)
                        val s = c.startTime
                        val e = c.endTime
                        val badge = when {
                            s != null && e != null && nowT >= s && nowT < e -> "수업 중"
                            i == nextIdx -> "다음"
                            e != null && nowT >= e -> "끝"
                            else -> null
                        }
                        ClassRow(c, badge, onClick = { onOpen(c.url) })
                    }
                }
            }
        }

        val todoCount = tasks.size + todos.size
        item { SectionTitle("할 일", trailing = if (todoCount > 0) "${todoCount}개" else null) }
        item {
            Card {
                if (todoCount == 0) {
                    EmptyHint("오늘 할 일이 없어요. 할 일 탭 아래 입력창에서 바로 기록할 수 있어요.")
                } else {
                    tasks.forEachIndexed { i, t ->
                        if (i > 0) HorizontalDivider(color = Yh.Line)
                        TaskRow(t, onTaskStatus, onOpen, today)
                    }
                    todos.forEachIndexed { i, t ->
                        if (i > 0 || tasks.isNotEmpty()) HorizontalDivider(color = Yh.Line)
                        Text(
                            t.title,
                            Modifier.fillMaxWidth().padding(vertical = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                            color = Yh.Text,
                        )
                    }
                }
            }
        }

        item { SectionTitle("마감 임박", trailing = "7일 안") }
        item {
            Card {
                if (dues.isEmpty()) {
                    EmptyHint("일주일 안에 마감되는 과제·시험이 없어요.")
                } else {
                    dues.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = Yh.Line)
                        AssignmentRow(a, snap.courses, onToggle = { onToggle(a) }, onOpen = { onOpen(a.url) }, today = today)
                    }
                }
            }
        }
        if (activeProjects.isNotEmpty()) {
            item { SectionTitle("진행 중 프로젝트", trailing = "${activeProjects.size}개") }
            item {
                Card {
                    activeProjects.forEachIndexed { i, p ->
                        if (i > 0) HorizontalDivider(color = Yh.Line)
                        ProjectRow(p, onOpen)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ClassRow(c: Course, badge: String?, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.width(4.dp).height(36.dp).clip(RoundedCornerShape(2.dp))
                .background(if (badge == "수업 중") Yh.Sky else Yh.courseColor(c.name)),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.width(92.dp)) {
            Text(c.timeRange() ?: "시간 미정", style = MaterialTheme.typography.labelLarge, color = Yh.Muted)
        }
        Column(Modifier.weight(1f)) {
            Text(c.name, style = MaterialTheme.typography.titleMedium, color = if (badge == "끝") Yh.Faint else Yh.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(c.room, c.professor).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Yh.Muted)
        }
        badge?.takeIf { it != "끝" }?.let {
            Chip(it, color = if (it == "수업 중") Yh.OnSky else Yh.Sky, background = if (it == "수업 중") Yh.Sky else Yh.Surface2)
        }
    }
}
