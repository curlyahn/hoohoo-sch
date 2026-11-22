package com.yunhu.schedule.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Assignment
import com.yunhu.schedule.data.Course
import com.yunhu.schedule.ui.courseNames
import com.yunhu.schedule.ui.daysFrom
import com.yunhu.schedule.ui.dday
import com.yunhu.schedule.ui.label
import com.yunhu.schedule.ui.theme.Yh
import java.time.LocalDate

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, trailing: String? = null) {
    Row(
        modifier.fillMaxWidth().padding(top = 20.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text.uppercase(), style = MaterialTheme.typography.labelMedium, color = Yh.Muted)
        Spacer(Modifier.weight(1f))
        trailing?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = Yh.Faint) }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Yh.Surface)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        content = content,
    )
}

@Composable
fun EmptyHint(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        modifier.fillMaxWidth().padding(vertical = 14.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = Yh.Faint,
    )
}

@Composable
fun Chip(text: String, color: Color = Yh.Muted, background: Color = Yh.Surface2) {
    Text(
        text,
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(background)
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = color,
    )
}

fun typeColor(type: String?): Color = when (type) {
    "시험" -> Yh.Coral
    "퀴즈" -> Yh.Amber
    "발표" -> Color(0xFFB89CFF)
    else -> Yh.Sky
}

/** 과제·시험 한 줄: 동그라미(완료) · 제목 · 과목/종류 · D-day */
@Composable
fun AssignmentRow(
    item: Assignment,
    courses: List<Course>,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    val due = item.dueAt
    val overdue = !item.done && due != null && due.daysFrom(today) < 0
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onToggle), contentAlignment = Alignment.Center) {
            Icon(
                if (item.done) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = if (item.done) "완료 취소" else "완료",
                tint = if (item.done) Yh.Sky else Yh.Faint,
            )
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title.ifBlank { "(제목 없음)" },
                style = MaterialTheme.typography.titleMedium,
                color = if (item.done) Yh.Faint else Yh.Text,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                item.type?.let { Chip(it, color = typeColor(it)) }
                val sub = listOfNotNull(courseNames(item.courseIds, courses), due?.label()).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Yh.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (due != null && !item.done) {
            Spacer(Modifier.width(8.dp))
            val n = due.daysFrom(today)
            Text(
                due.dday(today),
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    overdue -> Yh.Coral
                    n <= 2 -> Yh.Sky
                    else -> Yh.Muted
                },
            )
        }
    }
}
