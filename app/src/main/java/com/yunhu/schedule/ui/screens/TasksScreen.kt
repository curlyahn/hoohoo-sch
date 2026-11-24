package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.unit.LayoutDirection
import com.yunhu.schedule.ui.components.AssignmentAddBar
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Assignment
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.ui.components.AssignmentRow
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.EmptyHint
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.daysFrom
import com.yunhu.schedule.ui.theme.Yh
import java.time.LocalDate

@Composable
fun TasksScreen(
    snap: Snapshot,
    today: LocalDate,
    contentPadding: PaddingValues,
    onToggle: (Assignment) -> Unit,
    onAdd: suspend (String, String, LocalDate?, String?) -> Boolean,
    onOpen: (String?) -> Unit,
) {
    val all = snap.assignments.filter { it.title.isNotBlank() }
    val open = all.filter { !it.done }
    val overdue = open.filter { a -> a.dueAt?.let { it.daysFrom(today) < 0 } == true }.sortedBy { it.dueAt }
    val coming = open.filter { a -> a.dueAt?.let { it.daysFrom(today) >= 0 } == true }.sortedBy { it.dueAt }
    val noDate = open.filter { it.dueAt == null }
    val done = all.filter { it.done }.sortedByDescending { it.dueAt }
    var showDone by rememberSaveable { mutableStateOf(false) }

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
                Text("과제 · 시험", style = MaterialTheme.typography.displaySmall, color = Yh.Text)
                Text(
                    if (all.isEmpty()) "없음" else "남은 ${open.size}개 · 완료 ${done.size}개",
                    style = MaterialTheme.typography.bodySmall,
                    color = Yh.Faint,
                )
            }
        }

        if (all.isEmpty()) {
            item { Spacer(Modifier.height(16.dp)) }
            item {
                Card {
                    EmptyHint(
                        "아직 과제·시험이 없어요.\n\n아래 입력창에 적거나 노션 🎓 UNIVERSITY › 과제·시험에 넣으면 " +
                            "여기에 마감 순으로 나와요. 동그라미를 누르면 노션에도 완료로 체크돼요.",
                    )
                }
            }
        }

        fun group(title: String, items: List<Assignment>) {
            if (items.isEmpty()) return
            item(key = "h-$title") { SectionTitle(title, trailing = "${items.size}") }
            item(key = "c-$title") {
                Card {
                    items.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = Yh.Line)
                        AssignmentRow(a, snap.courses, onToggle = { onToggle(a) }, onOpen = { onOpen(a.url) }, today = today)
                    }
                }
            }
        }

        group("마감 지남", overdue)
        group("다가오는 마감", coming)
        group("마감일 없음", noDate)

        if (done.isNotEmpty()) {
            item(key = "h-done") {
                SectionTitle(
                    "완료",
                    Modifier.clickable { showDone = !showDone },
                    trailing = if (showDone) "접기" else "${done.size}개 펼치기",
                )
            }
            if (showDone) {
                item(key = "c-done") {
                    Card {
                        done.forEachIndexed { i, a ->
                            if (i > 0) HorizontalDivider(color = Yh.Line)
                            AssignmentRow(a, snap.courses, onToggle = { onToggle(a) }, onOpen = { onOpen(a.url) }, today = today)
                        }
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }
    }
    val bottom = PaddingValues(bottom = contentPadding.calculateBottomPadding())
    AssignmentAddBar(snap.courses, onAdd, Modifier.padding(bottom).consumeWindowInsets(bottom).imePadding())
    }
}
