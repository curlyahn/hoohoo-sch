package com.yunhu.schedule.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.yunhu.schedule.data.HomeItem
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.ui.components.Card
import com.yunhu.schedule.ui.components.Chip
import com.yunhu.schedule.ui.components.EmptyHint
import com.yunhu.schedule.ui.components.SectionTitle
import com.yunhu.schedule.ui.short
import com.yunhu.schedule.ui.theme.Yh
import kotlinx.coroutines.launch
import java.time.LocalDate

private val CATEGORY_ORDER = listOf("Today", "This Week", "Quick Capture")

private fun categoryLabel(c: String?) = when (c) {
    "Today" -> "오늘"
    "This Week" -> "이번 주"
    "Quick Capture" -> "빠른 메모"
    null -> "분류 없음"
    else -> c
}

/** 노션 HOME 목록 + 아래 입력창(빠른 메모 / 오늘 할 일 추가) */
@Composable
fun MemoScreen(
    snap: Snapshot,
    today: LocalDate,
    contentPadding: PaddingValues,
    onAdd: suspend (String, Boolean) -> Boolean,
    onOpen: (String?) -> Unit,
) {
    val items = snap.home.filter { it.title.isNotBlank() }
    val dated = items.filter { it.dateAt != null && it.dateAt!!.date >= today }.sortedBy { it.dateAt }
    val rest = items - dated.toSet()
    val groups = rest.groupBy { it.category }
        .toList()
        .sortedBy { (c, _) -> CATEGORY_ORDER.indexOf(c).let { if (it < 0) 99 else it } }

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
                    Text("메모 · 할 일", style = MaterialTheme.typography.displaySmall, color = Yh.Text)
                    Text("노션 HOME", style = MaterialTheme.typography.bodySmall, color = Yh.Faint)
                }
            }
            if (items.isEmpty()) {
                item { Spacer(Modifier.height(16.dp)) }
                item { Card { EmptyHint("아직 메모가 없어요. 아래 입력창에 적으면 노션 HOME에 저장돼요.") } }
            }
            if (dated.isNotEmpty()) {
                item { SectionTitle("날짜 있는 일정") }
                item { Card { dated.forEachIndexed { i, h -> if (i > 0) HorizontalDivider(color = Yh.Line); HomeRow(h, onOpen) } } }
            }
            groups.forEach { (cat, list) ->
                item(key = "h-$cat") { SectionTitle(categoryLabel(cat), trailing = "${list.size}") }
                item(key = "c-$cat") {
                    Card { list.forEachIndexed { i, h -> if (i > 0) HorizontalDivider(color = Yh.Line); HomeRow(h, onOpen) } }
                }
            }
        }
        val bottom = PaddingValues(bottom = contentPadding.calculateBottomPadding())
        // 키보드가 올라오면 아래 탭 높이만큼은 빼고 키보드 위로 올린다
        AddBar(onAdd, Modifier.padding(bottom).consumeWindowInsets(bottom).imePadding())
    }
}

@Composable
private fun HomeRow(h: HomeItem, onOpen: (String?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onOpen(h.url) }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(h.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, color = Yh.Text)
        h.dateAt?.let { Chip(it.date.short()) }
        h.tags.forEach { Chip(it) }
    }
}

@Composable
private fun AddBar(onAdd: suspend (String, Boolean) -> Boolean, modifier: Modifier = Modifier) {
    var text by rememberSaveable { mutableStateOf("") }
    var today by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun submit() {
        val t = text.trim()
        if (t.isEmpty() || busy) return
        busy = true
        scope.launch {
            if (onAdd(t, today)) text = ""
            busy = false
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Yh.Surface)
            .padding(start = 8.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(if (today) Yh.Sky else Yh.Surface2)
                .clickable { today = !today }
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Text("오늘", style = MaterialTheme.typography.labelLarge, color = if (today) Yh.OnSky else Yh.Muted)
        }
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = { Text(if (today) "오늘 할 일" else "빠른 메모", color = Yh.Faint) },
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
                Icon(Icons.AutoMirrored.Outlined.Send, contentDescription = "추가", tint = if (text.isNotBlank()) Yh.Sky else Yh.Faint)
            }
        }
    }
}
