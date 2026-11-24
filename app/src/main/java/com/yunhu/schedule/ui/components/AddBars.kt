package com.yunhu.schedule.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.Course
import com.yunhu.schedule.ui.short
import com.yunhu.schedule.ui.theme.Yh
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

val AREAS = listOf("UNIVERSITY", "AI&TECH", "PROJECTS", "STARTUP", "FINANCE", "LIFE")
private val ASSIGNMENT_TYPES = listOf("과제", "시험", "퀴즈", "발표")

/** 작은 선택 칩 (켜짐 = 하늘색) */
@Composable
fun SmallToggle(text: String, on: Boolean, onClick: () -> Unit) {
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

/** 마감 고르기: 누르면 오늘 / 내일 / 일주일 뒤 / 날짜 선택… / 날짜 없음 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DuePicker(value: LocalDate?, onChange: (LocalDate?) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val label = when (value) {
        null -> "날짜 없음"
        today -> "오늘"
        today.plusDays(1) -> "내일"
        else -> value?.short().orEmpty()
    }
    Box {
        SmallToggle("$label ▾", value != null) { menu = true }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("오늘") }, onClick = { menu = false; onChange(today) })
            DropdownMenuItem(text = { Text("내일") }, onClick = { menu = false; onChange(today.plusDays(1)) })
            DropdownMenuItem(text = { Text("일주일 뒤") }, onClick = { menu = false; onChange(today.plusDays(7)) })
            DropdownMenuItem(text = { Text("날짜 선택…") }, onClick = { menu = false; picking = true })
            DropdownMenuItem(text = { Text("날짜 없음") }, onClick = { menu = false; onChange(null) })
        }
    }
    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = (value ?: today).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    picking = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("취소") } },
        ) { DatePicker(state = state) }
    }
}

/** 칩 줄 + 입력창 + 보내기 버튼으로 된 아래 입력 막대 */
@Composable
private fun AddBarShell(
    placeholder: String,
    modifier: Modifier,
    chips: @Composable () -> Unit,
    onSubmit: suspend (String) -> Boolean,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        busy = true
        scope.launch {
            if (onSubmit(t)) text = ""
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
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            chips()
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(placeholder, color = Yh.Faint) },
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
                    Icon(
                        Icons.AutoMirrored.Outlined.Send, contentDescription = "추가",
                        tint = if (text.isNotBlank()) Yh.Sky else Yh.Faint,
                    )
                }
            }
        }
    }
}

/** 할 일 기록 → 노션 TASK DATABASE (날짜 없으면 수집함) */
@Composable
fun TaskAddBar(onAdd: suspend (String, LocalDate?, String?) -> Boolean, modifier: Modifier = Modifier) {
    var due by rememberSaveable { mutableStateOf<LocalDate?>(LocalDate.now()) }
    var areaIdx by rememberSaveable { mutableIntStateOf(-1) }
    AddBarShell(
        placeholder = if (due == null) "할 일 (수집함에 저장)" else "할 일 추가",
        modifier = modifier,
        chips = {
            DuePicker(due) { due = it }
            SmallToggle(AREAS.getOrNull(areaIdx) ?: "영역 없음", areaIdx >= 0) {
                areaIdx = if (areaIdx + 1 >= AREAS.size) -1 else areaIdx + 1
            }
        },
        onSubmit = { onAdd(it, due, AREAS.getOrNull(areaIdx)) },
    )
}

/** 과제·시험 기록 → 노션 과제·시험 (과목 연결) */
@Composable
fun AssignmentAddBar(
    courses: List<Course>,
    onAdd: suspend (String, String, LocalDate?, String?) -> Boolean,
    modifier: Modifier = Modifier,
) {
    var typeIdx by rememberSaveable { mutableIntStateOf(0) }
    var due by rememberSaveable { mutableStateOf<LocalDate?>(LocalDate.now().plusDays(7)) }
    var courseIdx by rememberSaveable { mutableIntStateOf(-1) }
    val active = courses.filter { it.isActive && it.name.isNotBlank() }
    val course = active.getOrNull(courseIdx)
    AddBarShell(
        placeholder = "${ASSIGNMENT_TYPES[typeIdx]} 추가",
        modifier = modifier,
        chips = {
            SmallToggle(ASSIGNMENT_TYPES[typeIdx], true) { typeIdx = (typeIdx + 1) % ASSIGNMENT_TYPES.size }
            DuePicker(due) { due = it }
            if (active.isNotEmpty()) {
                SmallToggle(course?.name ?: "과목 없음", course != null) {
                    courseIdx = if (courseIdx + 1 >= active.size) -1 else courseIdx + 1
                }
            }
        },
        onSubmit = { onAdd(it, ASSIGNMENT_TYPES[typeIdx], due, course?.id) },
    )
}
