package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Project
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.data.Task
import com.yunhu.schedule.data.TaskStatus
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.Chip
import com.yunhu.schedule.ui.components.EmptyHint
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.daysFrom
import com.yunhu.schedule.ui.dday
import com.yunhu.schedule.ui.label
import com.yunhu.schedule.ui.theme.Yh
import kotlinx.coroutines.launch
import java.time.LocalDate

val AREAS = listOf("UNIVERSITY", "AI&TECH", "PROJECTS", "STARTUP", "FINANCE", "LIFE")
private val PRIORITY_ORDER = listOf("HIGH", "MEDIUM", "LOW")

fun priorityColor(p: String?): Color = when (p) {
    "HIGH" -> Yh.Coral
    "MEDIUM" -> Yh.Amber
    else -> Yh.Faint
}

fun taskStatusColor(s: String?): Color = when (s) {
    TaskStatus.IN_PROGRESS -> Color(0xFF6FD49A)
    TaskStatus.INBOX -> Color(0xFFB89CFF)
    TaskStatus.DONE -> Yh.Faint
    else -> Yh.Muted
}

/** 미완료 먼저 → 마감 빠른 순 → 우선순위 */
fun List<Task>.sortedForList(): List<Task> = sortedWith(
    compareBy<Task>(
        { it.done },
        { it.dueAt?.date ?: LocalDate.MAX },
        { PRIORITY_ORDER.indexOf(it.priority).let { i -> if (i < 0) 9 else i } },
    )
)

/** 오늘 볼 할 일: 끝나지 않았고 마감이 오늘이거나 지난 것 */
fun todayTasks(tasks: List<Task>, today: LocalDate): List<Task> =
    tasks.filter { t -> !t.done && t.title.isNotBlank() && t.dueAt?.let { it.date <= today } == true }
        .sortedForList()

/** 할 일 한 줄: 동그라미(완료) · 제목 · 상태(눌러서 변경)/영역/마감 · D-day */
@Composable
fun TaskRow(
    item: Task,
    onStatus: (Task, String) -> Unit,
    onOpen: (String?) -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    var menu by remember { mutableStateOf(false) }
    val due = item.dueAt
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(item.url) }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(32.dp).clip(RoundedCornerShape(16.dp))
                .clickable { onStatus(item, if (item.done) TaskStatus.NOT_STARTED else TaskStatus.DONE) },
            contentAlignment = Alignment.Center,
        ) {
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
                Box {
                    Box(Modifier.clip(RoundedCornerShape(6.dp)).clickable { menu = true }) {
                        Chip(TaskStatus.label(item.status) + " ▾", color = taskStatusColor(item.status))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        TaskStatus.ALL.forEach { s ->
                            DropdownMenuItem(
                                text = { Text(TaskStatus.label(s)) },
                                onClick = { menu = false; if (s != item.status) onStatus(item, s) },
                            )
                        }
                    }
                }
                val sub = listOfNotNull(item.area, due?.label()).joinToString(" · ")
                if (sub.isNotEmpty()) {
                    Text(sub, style = MaterialTheme.typography.bodySmall, color = Yh.Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (!item.done) {
            if (item.priority != null) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.size(8.dp).clip(CircleShape).background(priorityColor(item.priority)))
            }
            if (due != null) {
                Spacer(Modifier.width(8.dp))
                val n = due.daysFrom(today)
                Text(
                    due.dday(today),
                    style = MaterialTheme.typography.labelLarge,
                    color = when {
                        n < 0 -> Yh.Coral
                        n <= 2 -> Yh.Sky
                        else -> Yh.Muted
                    },
                )
            }
        }
    }
}

@Composable
fun ProjectRow(p: Project, onOpen: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(p.url) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(p.title.ifBlank { "(제목 없음)" }, style = MaterialTheme.typography.titleMedium, color = Yh.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            val sub = listOfNotNull(
                p.category,
                p.targetAt?.let { "목표 ${it.label()}" },
                p.techStack.takeIf { it.isNotEmpty() }?.joinToString(", "),
            ).joinToString(" · ")
            if (sub.isNotEmpty()) Text(sub, style = MaterialTheme.typography.bodySmall, color = Yh.Muted,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        p.priority?.let { Chip(it, color = priorityColor(it)) }
    }
}

private val PROJECT_GROUPS = listOf(
    "IN PROGRESS" to "진행 중",
    "PLANNING" to "계획",
    "IDEA" to "아이디어",
    "ON HOLD" to "보류",
    "COMPLETE" to "완료",
)

private val TASK_FILTERS = listOf("남은 일", "수집함", "진행 중", "완료")

/** 노션 📋 TASK DATABASE + 🚀 PROJECTS */
@Composable
fun WorkScreen(
    snap: Snapshot,
    today: LocalDate,
    contentPadding: PaddingValues,
    onStatus: (Task, String) -> Unit,
    onAdd: suspend (String, LocalDate?, String?) -> Boolean,
    onOpen: (String?) -> Unit,
) {
    var mode by rememberSaveable { mutableIntStateOf(0) } // 0 할 일, 1 프로젝트
    var filter by rememberSaveable { mutableStateOf(TASK_FILTERS[0]) }
    var area by rememberSaveable { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(
                start = contentPadding.calculateLeftPadding(LayoutDirection.Ltr),
                end = contentPadding.calculateRightPadding(LayoutDirection.Ltr),
                top = contentPadding.calculateTopPadding(),
                bottom = 12.dp,
            ),
        ) {
            item {
                Column(Modifier.padding(top = 8.dp)) {
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        listOf("할 일", "프로젝트").forEachIndexed { i, t ->
                            Text(
                                t,
                                Modifier.clickable { mode = i },
                                style = if (mode == i) MaterialTheme.typography.displaySmall else MaterialTheme.typography.titleLarge,
                                color = if (mode == i) Yh.Text else Yh.Faint,
                            )
                        }
                    }
                    Text(
                        if (mode == 0) "노션 📋 TASK DATABASE" else "노션 🚀 PROJECTS",
                        style = MaterialTheme.typography.bodySmall, color = Yh.Faint,
                    )
                }
            }

            if (mode == 0) {
                item {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        TASK_FILTERS.forEach { f -> FilterPill(f, filter == f) { filter = f } }
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        FilterPill("모든 영역", area == null) { area = null }
                        AREAS.forEach { a -> FilterPill(a, area == a) { area = if (area == a) null else a } }
                    }
                }
                val list = snap.tasks.filter { it.title.isNotBlank() }.filter { t ->
                    when (filter) {
                        "수집함" -> t.status == TaskStatus.INBOX
                        "진행 중" -> t.status == TaskStatus.IN_PROGRESS
                        "완료" -> t.done
                        else -> !t.done
                    } && (area == null || t.area == area)
                }.sortedForList()

                if (list.isEmpty()) {
                    item { Spacer(Modifier.height(12.dp)) }
                    item {
                        Card {
                            EmptyHint(
                                if (snap.tasks.isEmpty()) "아직 할 일이 없어요. 아래 입력창에 적으면 노션 TASK DATABASE에 저장돼요."
                                else "해당하는 할 일이 없어요.",
                            )
                        }
                    }
                } else if (filter == "남은 일") {
                    val overdue = list.filter { t -> t.dueAt?.let { it.date < today } == true }
                    val todayList = list.filter { it.dueAt?.date == today }
                    val later = list.filter { t -> t.dueAt?.let { it.date > today } == true }
                    val noDate = list.filter { it.dueAt == null }
                    fun group(title: String, items: List<Task>) {
                        if (items.isEmpty()) return
                        item(key = "h-$title") { SectionTitle(title, trailing = "${items.size}") }
                        item(key = "c-$title") {
                            Card {
                                items.forEachIndexed { i, t ->
                                    if (i > 0) HorizontalDivider(color = Yh.Line)
                                    TaskRow(t, onStatus, onOpen, today)
                                }
                            }
                        }
                    }
                    group("마감 지남", overdue)
                    group("오늘", todayList)
                    group("예정", later)
                    group("날짜 없음", noDate)
                } else {
                    item { Spacer(Modifier.height(12.dp)) }
                    item {
                        Card {
                            list.forEachIndexed { i, t ->
                                if (i > 0) HorizontalDivider(color = Yh.Line)
                                TaskRow(t, onStatus, onOpen, today)
                            }
                        }
                    }
                }
            } else {
                if (snap.projects.isEmpty()) {
                    item { Spacer(Modifier.height(16.dp)) }
                    item { Card { EmptyHint("아직 프로젝트가 없어요. 노션 🚀 PROJECTS에 추가하면 여기에 나와요.") } }
                }
                val known = PROJECT_GROUPS.map { it.first }
                (PROJECT_GROUPS + listOf("" to "상태 없음")).forEach { (key, label) ->
                    val list = snap.projects.filter { p ->
                        if (key.isEmpty()) p.status !in known else p.status == key
                    }
                    if (list.isNotEmpty()) {
                        item(key = "ph-$label") { SectionTitle(label, trailing = "${list.size}") }
                        item(key = "pc-$label") {
                            Card {
                                list.forEachIndexed { i, p ->
                                    if (i > 0) HorizontalDivider(color = Yh.Line)
                                    ProjectRow(p, onOpen)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (mode == 0) {
            val bottom = PaddingValues(bottom = contentPadding.calculateBottomPadding())
            TaskAddBar(onAdd, Modifier.padding(bottom).consumeWindowInsets(bottom).imePadding())
        } else {
            Spacer(Modifier.padding(PaddingValues(bottom = contentPadding.calculateBottomPadding())))
        }
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text,
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) Yh.Sky else Yh.Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) Yh.OnSky else Yh.Muted,
    )
}

private val DUE_CHOICES = listOf("오늘", "내일", "날짜 없음")

/** 아래 입력창: [마감] [영역] 할 일 입력 → 노션 TASK DATABASE에 추가 */
@Composable
private fun TaskAddBar(onAdd: suspend (String, LocalDate?, String?) -> Boolean, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    var dueIdx by rememberSaveable { mutableIntStateOf(0) }
    var areaIdx by rememberSaveable { mutableIntStateOf(-1) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        busy = true
        val today = LocalDate.now()
        val due = when (dueIdx) {
            0 -> today
            1 -> today.plusDays(1)
            else -> null
        }
        scope.launch {
            if (onAdd(t, due, AREAS.getOrNull(areaIdx))) text = ""
            busy = false
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Yh.Surface)
            .padding(start = 8.dp, end = 4.dp, top = 8.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallToggle(DUE_CHOICES[dueIdx], dueIdx != 2) { dueIdx = (dueIdx + 1) % DUE_CHOICES.size }
            SmallToggle(AREAS.getOrNull(areaIdx) ?: "영역 없음", areaIdx >= 0) {
                areaIdx = if (areaIdx + 1 >= AREAS.size) -1 else areaIdx + 1
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("할 일 추가", color = Yh.Faint) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { submit() }),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
            )
            if (busy) {
                CircularProgressIndicator(Modifier.padding(12.dp).size(20.dp), strokeWidth = 2.dp)
            } else {
                IconButton(onClick = { submit() }, enabled = text.isNotBlank()) {
                    Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "추가",
                        tint = if (text.isNotBlank()) Yh.Sky else Yh.Faint)
                }
            }
        }
    }
}

@Composable
private fun SmallToggle(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (on) Yh.Sky else Yh.Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 5.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = if (on) Yh.OnSky else Yh.Muted)
    }
}
