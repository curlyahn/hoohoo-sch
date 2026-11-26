@file:OptIn(ExperimentalMaterial3Api::class)

package com.curlyahn.personalos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.curlyahn.personalos.data.DateUtil
import com.curlyahn.personalos.data.Record
import com.curlyahn.personalos.data.Repository
import com.curlyahn.personalos.data.Schema
import com.curlyahn.personalos.data.SyncState
import com.curlyahn.personalos.data.SyncStatus
import com.curlyahn.personalos.data.decodeList
import com.curlyahn.personalos.data.money
import com.curlyahn.personalos.data.of
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private val PR_RANK = mapOf("HIGH" to 0, "MEDIUM" to 1, "LOW" to 2)

val taskOrder: Comparator<Record> = compareBy<Record>(
    { DateUtil.parseDate(it.get("DUE DATE")) ?: LocalDate.MAX },
    { PR_RANK[it.get("PRIORITY")] ?: 3 },
)

private val INACTIVE_COURSE = listOf("수강 완료", "휴학/미수강")

private fun timeRange(c: Record): String {
    val s = c.get("시작 시간"); val e = c.get("종료 시간")
    return if (s.isBlank()) "" else if (e.isBlank()) s else "$s–$e"
}

private fun ddayPills(d: LocalDate?): List<String> = if (d == null) emptyList() else listOf(DateUtil.dday(d))

// ───────── 할 일 한 줄 ─────────
@Composable
fun TaskRow(r: Record, repo: Repository, onClick: () -> Unit) {
    val done = r.get("STATUS") == "DONE"
    val due = DateUtil.parseDate(r.get("DUE DATE"))
    val overdue = !done && due != null && due.isBefore(DateUtil.today())
    RecordRow(
        title = r.get("TASK").ifBlank { "(제목 없음)" },
        subtitle = listOf(DateUtil.display(r.get("DUE DATE")), r.get("AREA"), r.get("STATUS").takeIf { it == "IN PROGRESS" } ?: "")
            .filter { it.isNotBlank() }.joinToString(" · "),
        pills = listOf(r.get("PRIORITY")),
        done = done,
        pending = r.state != SyncState.SYNCED,
        alert = overdue,
        leading = {
            Checkbox(checked = done, onCheckedChange = { c ->
                repo.save(r.copy(values = r.values + ("STATUS" to if (c) "DONE" else "NOT STATED")))
            })
        },
        onClick = onClick,
    )
}

@Composable
fun AssignRow(r: Record, repo: Repository, courseTitles: Map<String, String>, onClick: () -> Unit) {
    val done = r.bool("완료")
    val due = DateUtil.parseDate(r.get("마감일"))
    val course = r.list("과목").mapNotNull { courseTitles[it] }.joinToString(", ")
    RecordRow(
        title = r.get("제목").ifBlank { "(제목 없음)" },
        subtitle = listOf(course, DateUtil.display(r.get("마감일"))).filter { it.isNotBlank() }.joinToString(" · "),
        pills = listOf(r.get("종류")) + if (done) emptyList() else ddayPills(due),
        done = done,
        pending = r.state != SyncState.SYNCED,
        alert = !done && due != null && due.isBefore(DateUtil.today()),
        leading = {
            Checkbox(checked = done, onCheckedChange = { c ->
                repo.save(r.copy(values = r.values + ("완료" to c.toString())))
            })
        },
        onClick = onClick,
    )
}

// ───────── 오늘 ─────────
@Composable
fun HomeScreen(repo: Repository, records: List<Record>, status: SyncStatus, nav: Nav) {
    val today = DateUtil.today()
    val todayName = DateUtil.dayName(today)
    val courses = records.of(Schema.COURSES)
        .filter { todayName in it.list("수업요일") && it.get("과목 상태") !in INACTIVE_COURSE }
        .sortedBy { it.get("시작 시간") }
    val tasks = records.of(Schema.TASK).filter {
        val d = DateUtil.parseDate(it.get("DUE DATE"))
        it.get("STATUS") != "DONE" && d != null && !d.isAfter(today)
    }.sortedWith(taskOrder)
    val inProgress = records.of(Schema.TASK).filter {
        it.get("STATUS") == "IN PROGRESS" && it !in tasks
    }.sortedWith(taskOrder)
    val inbox = records.of(Schema.TASK).count { it.get("STATUS") == "INBOX" }
    val courseTitles = records.of(Schema.COURSES).associate { it.id to it.get("과목명") }
    val assigns = records.of(Schema.ASSIGN).filter {
        val d = DateUtil.parseDate(it.get("마감일"))
        !it.bool("완료") && d != null && !d.isAfter(today.plusDays(14))
    }.sortedBy { DateUtil.parseDate(it.get("마감일")) }
    val projects = records.of(Schema.PROJECTS).filter { it.get("STATUS") == "IN PROGRESS" }
    val month = YearMonth.now()
    val spend = records.of(Schema.TX).filter {
        it.get("TYPE") == "EXPENSE" && DateUtil.parseDate(it.get("DATE"))?.let { d -> YearMonth.from(d) == month } == true
    }.sumOf { it.num("AMOUNT") ?: 0.0 }

    TabScaffold(
        title = "${today.monthValue}월 ${today.dayOfMonth}일 ${todayName}요일",
        actions = { SyncAction(repo, status) },
    ) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            status.error?.let { err ->
                item(key = "err") {
                    Card(
                        onClick = { nav.settings() },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("동기화 문제: $err", Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item(key = "quick") {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { nav.new(Schema.TASK, mapOf("DUE DATE" to today.toString())) }, label = { Text("+ 오늘 할 일") })
                    AssistChip(onClick = { nav.new(Schema.TX) }, label = { Text("+ 지출") })
                    AssistChip(onClick = { nav.new(Schema.ASSIGN) }, label = { Text("+ 과제·시험") })
                    AssistChip(onClick = { nav.new(Schema.KNOWLEDGE) }, label = { Text("+ 메모") })
                    AssistChip(onClick = { nav.new(Schema.IDEAS) }, label = { Text("+ 아이디어") })
                }
            }

            item(key = "h-class") { SectionHeader("🎓 오늘 수업", if (courses.isEmpty()) "" else "${courses.size}개") }
            if (courses.isEmpty()) item(key = "e-class") { EmptyHint("오늘은 수업이 없어요") }
            items(courses, key = { "c-" + it.id }) { c ->
                RecordRow(
                    title = c.get("과목명"),
                    subtitle = listOf(timeRange(c), c.get("강의실")).filter { it.isNotBlank() }.joinToString(" · "),
                    onClick = { nav.edit(Schema.COURSES, c) },
                )
            }

            item(key = "h-task") { SectionHeader("✅ 오늘까지 할 일", if (inbox > 0) "INBOX $inbox" else "") }
            if (tasks.isEmpty()) item(key = "e-task") { EmptyHint("오늘 마감인 할 일이 없어요") }
            items(tasks, key = { "t-" + it.id }) { t -> TaskRow(t, repo) { nav.edit(Schema.TASK, t) } }
            if (inProgress.isNotEmpty()) {
                item(key = "h-prog") { SectionHeader("🔄 진행 중") }
                items(inProgress, key = { "p-" + it.id }) { t -> TaskRow(t, repo) { nav.edit(Schema.TASK, t) } }
            }

            item(key = "h-assign") { SectionHeader("📝 다가오는 과제·시험", "2주 이내") }
            if (assigns.isEmpty()) item(key = "e-assign") { EmptyHint("2주 안에 마감되는 과제·시험이 없어요") }
            items(assigns, key = { "a-" + it.id }) { a -> AssignRow(a, repo, courseTitles) { nav.edit(Schema.ASSIGN, a) } }

            if (projects.isNotEmpty()) {
                item(key = "h-proj") { SectionHeader("🚀 진행 중 프로젝트") }
                items(projects, key = { "pr-" + it.id }) { p ->
                    RecordRow(
                        title = p.get("PROJECT"),
                        subtitle = listOf(p.get("CATEGORY"), DateUtil.display(p.get("TARGET DATE")).let { if (it.isBlank()) "" else "목표 $it" })
                            .filter { it.isNotBlank() }.joinToString(" · "),
                        pills = listOf(p.get("PRIORITY")),
                        onClick = { nav.edit(Schema.PROJECTS, p) },
                    )
                }
            }

            item(key = "h-money") { SectionHeader("💰 이번 달 지출") }
            item(key = "money") {
                RecordRow(title = money(spend), subtitle = "${month.monthValue}월 지출 합계 · 눌러서 기록 추가", onClick = { nav.new(Schema.TX) })
            }
        }
    }
}

// ───────── 할 일 ─────────
@Composable
fun TaskScreen(repo: Repository, records: List<Record>, status: SyncStatus, nav: Nav) {
    var filter by rememberSaveable { mutableStateOf("오늘") }
    val today = DateUtil.today()
    val weekStart = today.with(DayOfWeek.MONDAY)
    val weekEnd = weekStart.plusDays(6)
    val list = records.of(Schema.TASK).filter { r ->
        val done = r.get("STATUS") == "DONE"
        val due = DateUtil.parseDate(r.get("DUE DATE"))
        when (filter) {
            "오늘" -> !done && due != null && !due.isAfter(today)
            "이번 주" -> !done && due != null && !due.isBefore(weekStart) && !due.isAfter(weekEnd)
            "INBOX" -> r.get("STATUS") == "INBOX"
            "진행 중" -> r.get("STATUS") == "IN PROGRESS"
            "완료" -> done
            else -> !done
        }
    }.let { l -> if (filter == "완료") l.sortedByDescending { it.lastEdited } else l.sortedWith(taskOrder) }

    TabScaffold(
        title = "할 일",
        actions = { SyncAction(repo, status) },
        onAdd = { nav.new(Schema.TASK, if (filter == "오늘") mapOf("DUE DATE" to today.toString()) else emptyMap()) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            ChipRow(listOf("오늘", "이번 주", "INBOX", "진행 중", "전체", "완료"), filter) { filter = it }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (list.isEmpty()) item { EmptyHint("해당하는 할 일이 없어요") }
                items(list, key = { it.id }) { t -> TaskRow(t, repo) { nav.edit(Schema.TASK, t) } }
            }
        }
    }
}

// ───────── 학교 ─────────
@Composable
fun SchoolScreen(repo: Repository, records: List<Record>, status: SyncStatus, nav: Nav) {
    var sub by rememberSaveable { mutableStateOf("시간표") }
    val courses = records.of(Schema.COURSES)
    val courseTitles = courses.associate { it.id to it.get("과목명") }
    val todayName = DateUtil.dayName(DateUtil.today())

    TabScaffold(
        title = "학교",
        actions = { SyncAction(repo, status) },
        onAdd = { if (sub == "과제·시험") nav.new(Schema.ASSIGN) else nav.new(Schema.COURSES) },
    ) { pad ->
        Column(Modifier.padding(pad)) {
            ChipRow(listOf("시간표", "과제·시험", "과목"), sub) { sub = it }
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (sub) {
                    "시간표" -> {
                        val active = courses.filter { it.get("과목 상태") !in INACTIVE_COURSE }
                        if (active.isEmpty()) item { EmptyHint("수강 중인 과목이 없어요. + 버튼으로 과목을 추가하면 요일별 시간표가 만들어져요.") }
                        DateUtil.DAYS.forEach { day ->
                            val dayCourses = active.filter { day in it.list("수업요일") }.sortedBy { it.get("시작 시간") }
                            if (dayCourses.isNotEmpty()) {
                                item(key = "h-$day") { SectionHeader("${day}요일" + if (day == todayName) "  ·  오늘" else "") }
                                items(dayCourses, key = { "$day-${it.id}" }) { c ->
                                    RecordRow(
                                        title = c.get("과목명"),
                                        subtitle = listOf(timeRange(c), c.get("강의실"), c.get("교수님")).filter { it.isNotBlank() }.joinToString(" · "),
                                        onClick = { nav.edit(Schema.COURSES, c) },
                                    )
                                }
                            }
                        }
                        val credits = active.sumOf { it.num("학점") ?: 0.0 }
                        if (credits > 0) item(key = "credits") { EmptyHint("이번 학기 ${active.size}과목 · ${credits.toInt()}학점") }
                    }
                    "과제·시험" -> {
                        val all = records.of(Schema.ASSIGN)
                        val open = all.filter { !it.bool("완료") }.sortedBy { DateUtil.parseDate(it.get("마감일")) ?: LocalDate.MAX }
                        val done = all.filter { it.bool("완료") }.sortedByDescending { it.get("마감일") }
                        if (open.isEmpty()) item { EmptyHint("남은 과제·시험이 없어요 🎉") }
                        items(open, key = { it.id }) { a -> AssignRow(a, repo, courseTitles) { nav.edit(Schema.ASSIGN, a) } }
                        if (done.isNotEmpty()) {
                            item(key = "h-done") { SectionHeader("완료", "${done.size}개") }
                            items(done, key = { it.id }) { a -> AssignRow(a, repo, courseTitles) { nav.edit(Schema.ASSIGN, a) } }
                        }
                    }
                    else -> {
                        if (courses.isEmpty()) item { EmptyHint("등록된 과목이 없어요") }
                        val order = listOf("수강 중", "수강 예정", "", "수강 완료", "휴학/미수강")
                        items(courses.sortedBy { order.indexOf(it.get("과목 상태")).let { i -> if (i < 0) 2 else i } }, key = { it.id }) { c ->
                            RecordRow(
                                title = c.get("과목명"),
                                subtitle = listOf(c.get("학기"), c.list("수업요일").joinToString(","), timeRange(c)).filter { it.isNotBlank() }.joinToString(" · "),
                                pills = listOf(c.get("과목 상태")),
                                pending = c.state != SyncState.SYNCED,
                                onClick = { nav.edit(Schema.COURSES, c) },
                            )
                        }
                    }
                }
            }
        }
    }
}

// ───────── 가계부 ─────────
@Composable
fun FinanceScreen(repo: Repository, records: List<Record>, status: SyncStatus, nav: Nav) {
    var ym by remember { mutableStateOf(YearMonth.now()) }
    val dated = records.of(Schema.TX).mapNotNull { r -> DateUtil.parseDate(r.get("DATE"))?.let { r to it } }
    val txs = dated.filter { YearMonth.from(it.second) == ym }.sortedByDescending { it.second }.map { it.first }
    fun sum(l: List<Record>) = l.sumOf { it.num("AMOUNT") ?: 0.0 }
    val income = sum(txs.filter { it.get("TYPE") == "INCOME" })
    val expenses = txs.filter { it.get("TYPE") == "EXPENSE" }
    val expense = sum(expenses)
    val impulse = sum(expenses.filter { it.bool("IMPULSE") })
    val byCat = expenses.groupBy { it.get("CATEGORY").ifBlank { "미분류" } }
        .map { (k, v) -> k to sum(v) }.sortedByDescending { it.second }
    val byNature = listOf("Need", "Want", "Investment").map { n -> n to sum(expenses.filter { it.get("NATURE") == n }) }

    TabScaffold(title = "가계부", actions = { SyncAction(repo, status) }, onAdd = { nav.new(Schema.TX) }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "month") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { ym = ym.minusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "이전 달") }
                    Text("${ym.year}년 ${ym.monthValue}월", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { ym = ym.plusMonths(1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 달") }
                }
            }
            item(key = "summary") {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("지출 ${money(expense)}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("수입 ${money(income)}  ·  잔액 ${money(income - expense)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            byNature.joinToString("  ·  ") { "${it.first} ${money(it.second)}" } +
                                if (impulse > 0) "\n충동구매 ${money(impulse)}" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (byCat.isNotEmpty()) {
                item(key = "h-cat") { SectionHeader("카테고리별 지출") }
                items(byCat, key = { "cat-" + it.first }) { (cat, amt) ->
                    val frac = if (expense > 0) (amt / expense).toFloat().coerceIn(0.02f, 1f) else 0f
                    Column {
                        Row {
                            Text(cat, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            Text(money(amt), style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
                            Box(Modifier.fillMaxWidth(frac).height(6.dp).clip(RoundedCornerShape(3.dp)).background(pillColor(cat)))
                        }
                    }
                }
            }
            item(key = "h-list") { SectionHeader("내역", "${txs.size}건") }
            if (txs.isEmpty()) item(key = "e-list") { EmptyHint("이 달의 기록이 없어요") }
            items(txs, key = { it.id }) { t ->
                val type = t.get("TYPE")
                val amt = t.num("AMOUNT") ?: 0.0
                RecordRow(
                    title = t.get("TRANSACTION").ifBlank { "(내용 없음)" },
                    subtitle = listOf(
                        DateUtil.display(t.get("DATE")), t.get("CATEGORY"), t.get("NATURE"),
                        if (t.bool("IMPULSE")) "충동" else "",
                    ).filter { it.isNotBlank() }.joinToString(" · "),
                    pending = t.state != SyncState.SYNCED,
                    trailing = {
                        Text(
                            (if (type == "EXPENSE") "-" else if (type == "INCOME") "+" else "") + money(amt),
                            fontWeight = FontWeight.Bold,
                            color = if (type == "INCOME") Mint else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    onClick = { nav.edit(Schema.TX, t) },
                )
            }
        }
    }
}

// ───────── 더보기 ─────────
@Composable
fun MoreScreen(records: List<Record>, nav: Nav) {
    val defs = listOf(Schema.PROJECTS, Schema.IDEAS, Schema.KNOWLEDGE, Schema.TASK, Schema.COURSES, Schema.ASSIGN, Schema.TX)
    TabScaffold(title = "더보기", actions = {
        IconButton(onClick = { nav.settings() }) { Icon(Icons.Filled.Settings, "설정") }
    }) { pad ->
        LazyColumn(
            Modifier.padding(pad).fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { SectionHeader("데이터베이스") }
            items(defs, key = { it.key }) { def ->
                val l = records.of(def)
                val pending = l.count { it.state != SyncState.SYNCED }
                RecordRow(
                    title = "${def.emoji}  ${def.label}",
                    subtitle = "${l.size}개" + if (pending > 0) " · 전송 대기 $pending" else "",
                    onClick = { nav.list(def) },
                )
            }
            item { SectionHeader("앱") }
            item { RecordRow(title = "⚙️  설정", subtitle = "Notion 연결 · 동기화", onClick = { nav.settings() }) }
            item {
                val tags = records.of(Schema.PROJECTS).flatMap { decodeList(it.get("TECH STACK")) }.distinct()
                if (tags.isNotEmpty()) EmptyHint("기술 스택: " + tags.joinToString(", "))
            }
            item { Spacer(Modifier.width(1.dp)) }
        }
    }
}
