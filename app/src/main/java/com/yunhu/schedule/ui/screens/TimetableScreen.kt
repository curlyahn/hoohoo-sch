package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Course
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.data.korean
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.EmptyHint
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.timeRange
import com.yunhu.schedule.ui.theme.Yh
import java.time.DayOfWeek
import java.time.LocalDateTime

@Composable
fun TimetableScreen(
    snap: Snapshot,
    now: LocalDateTime,
    contentPadding: PaddingValues,
    onOpen: (String?) -> Unit,
) {
    val active = snap.courses.filter { it.isActive && it.name.isNotBlank() }
    val timed = active.filter { it.startTime != null && it.dayOfWeeks.isNotEmpty() }
    val untimed = active - timed.toSet()
    var selected by remember { mutableStateOf<Course?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding),
    ) {
        Text("시간표", style = MaterialTheme.typography.displaySmall, color = Yh.Text, modifier = Modifier.padding(top = 8.dp))
        val credits = active.sumOf { it.credits ?: 0.0 }
        Text(
            if (active.isEmpty()) "과목 없음" else "${active.size}과목" + if (credits > 0) " · ${credits.fmt()}학점" else "",
            style = MaterialTheme.typography.bodySmall,
            color = Yh.Faint,
        )
        Spacer(Modifier.height(16.dp))

        if (timed.isEmpty()) {
            Card {
                EmptyHint(
                    "아직 시간표에 그릴 과목이 없어요.\n\n" +
                        "노션 📚 COURSES에 과목명 · 수업요일 · 시작 시간(예: 09:00) · 종료 시간을 넣으면 " +
                        "여기에 주간 시간표가 그려져요.\n\n" +
                        "미리 보려면 설정에서 '예시 데이터로 보기'를 켜세요.",
                )
            }
        } else {
            WeekGrid(timed, now, onSelect = { selected = it })
        }

        if (untimed.isNotEmpty()) {
            SectionTitle("시간 미정")
            Card {
                untimed.forEachIndexed { i, c ->
                    if (i > 0) HorizontalDivider(color = Yh.Line)
                    Row(
                        Modifier.fillMaxWidth().clickable { selected = c }.padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(c.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Yh.Text)
                        val days = c.days.joinToString("")
                        if (days.isNotEmpty()) Text(days, style = MaterialTheme.typography.bodySmall, color = Yh.Muted)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    selected?.let { c ->
        CourseDialog(c, onDismiss = { selected = null }, onOpen = onOpen)
    }
}

private val HOUR_H = 56.dp
private val TIME_COL = 28.dp

@Composable
private fun WeekGrid(courses: List<Course>, now: LocalDateTime, onSelect: (Course) -> Unit) {
    val used = courses.flatMap { it.dayOfWeeks }.toSet()
    val days = buildList {
        addAll(listOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY))
        if (DayOfWeek.SATURDAY in used || DayOfWeek.SUNDAY in used) add(DayOfWeek.SATURDAY)
        if (DayOfWeek.SUNDAY in used) add(DayOfWeek.SUNDAY)
    }
    val firstHour = minOf(9, courses.minOf { it.startTime!!.hour })
    val lastHour = maxOf(18, courses.maxOf { c -> c.endTime!!.let { if (it.minute > 0) it.hour + 1 else it.hour } })
        .coerceAtMost(24)
    val hours = lastHour - firstHour
    val today = now.dayOfWeek

    // 요일 머리글
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp)) {
        Spacer(Modifier.width(TIME_COL))
        days.forEach { d ->
            Text(
                d.korean(),
                Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = if (d == today) Yh.Sky else Yh.Muted,
            )
        }
    }

    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .height(HOUR_H * hours)
            .clip(RoundedCornerShape(12.dp))
            .background(Yh.Surface),
    ) {
        val colW = (maxWidth - TIME_COL) / days.size

        // 오늘 열 강조
        val todayIdx = days.indexOf(today)
        if (todayIdx >= 0) {
            Box(
                Modifier.offset(x = TIME_COL + colW * todayIdx).width(colW).fillMaxHeight()
                    .background(Yh.Sky.copy(alpha = 0.06f)),
            )
        }

        // 시간 줄과 숫자
        for (h in 0 until hours) {
            Box(Modifier.offset(y = HOUR_H * h).fillMaxWidth().height(1.dp).background(Yh.Line))
            Text(
                "${firstHour + h}",
                Modifier.offset(x = 6.dp, y = HOUR_H * h + 4.dp),
                style = MaterialTheme.typography.labelSmall,
                color = Yh.Faint,
            )
        }

        // 지금 시각 선
        val nowMin = now.hour * 60 + now.minute - firstHour * 60
        if (todayIdx >= 0 && nowMin in 0..(hours * 60)) {
            Box(
                Modifier.offset(x = TIME_COL + colW * todayIdx, y = HOUR_H * (nowMin / 60f))
                    .width(colW).height(2.dp).background(Yh.Sky),
            )
        }

        // 과목 블록
        courses.forEach { c ->
            val s = c.startTime!!
            val e = c.endTime!!
            val top = (s.hour * 60 + s.minute - firstHour * 60) / 60f
            val len = ((e.hour * 60 + e.minute) - (s.hour * 60 + s.minute)).coerceAtLeast(30) / 60f
            c.dayOfWeeks.forEach { d ->
                val idx = days.indexOf(d)
                if (idx >= 0) {
                    Column(
                        Modifier
                            .offset(x = TIME_COL + colW * idx, y = HOUR_H * top)
                            .width(colW)
                            .height(HOUR_H * len)
                            .padding(1.5.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Yh.courseColor(c.name))
                            .clickable { onSelect(c) }
                            .padding(horizontal = 4.dp, vertical = 3.dp),
                    ) {
                        Text(
                            c.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = Yh.Text,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        c.room?.let {
                            Text(it, style = MaterialTheme.typography.labelSmall, color = Yh.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CourseDialog(c: Course, onDismiss: () -> Unit, onOpen: (String?) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Yh.Surface,
        title = { Text(c.name, color = Yh.Text) },
        text = {
            Column {
                val rows = listOfNotNull(
                    c.days.takeIf { it.isNotEmpty() }?.let { "요일" to it.joinToString(" · ") },
                    c.timeRange()?.let { "시간" to it },
                    c.room?.let { "강의실" to it },
                    c.professor?.let { "교수님" to it },
                    c.credits?.let { "학점" to it.fmt() },
                    c.semester?.let { "학기" to it },
                    c.status?.let { "상태" to it },
                )
                if (rows.isEmpty()) Text("노션에 아직 정보가 없어요.", color = Yh.Muted)
                rows.forEach { (k, v) ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(k, Modifier.width(64.dp), color = Yh.Muted, style = MaterialTheme.typography.bodyMedium)
                        Text(v, color = Yh.Text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            if (c.url != null) TextButton(onClick = { onOpen(c.url); onDismiss() }) { Text("노션에서 열기") }
        },
        dismissButton = {
            Row {
                if (c.materialsUrl != null) TextButton(onClick = { onOpen(c.materialsUrl) }) { Text("수업자료") }
                TextButton(onClick = onDismiss) { Text("닫기") }
            }
        },
    )
}

private fun Double.fmt(): String = if (this % 1.0 == 0.0) toInt().toString() else toString()
