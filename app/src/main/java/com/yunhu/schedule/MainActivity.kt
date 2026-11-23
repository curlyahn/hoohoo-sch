package com.yunhu.schedule

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CalendarViewWeek
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yunhu.schedule.data.Assignment
import com.yunhu.schedule.data.Task
import com.yunhu.schedule.data.Settings
import com.yunhu.schedule.data.Snapshot
import com.yunhu.schedule.ui.screens.AboutScreen
import com.yunhu.schedule.ui.screens.MemoScreen
import com.yunhu.schedule.ui.screens.SettingsScreen
import com.yunhu.schedule.ui.screens.TasksScreen
import com.yunhu.schedule.ui.screens.TimetableScreen
import com.yunhu.schedule.ui.screens.TodayScreen
import com.yunhu.schedule.ui.screens.WorkScreen
import com.yunhu.schedule.ui.theme.Yh
import com.yunhu.schedule.ui.theme.YhTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repo = (application as ScheduleApp).repo
        setContent {
            YhTheme { AppRoot(repo) }
        }
    }
}

private enum class Page { Main, Settings, About }

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("오늘", Icons.Outlined.Today),
    Tab("시간표", Icons.Outlined.CalendarViewWeek),
    Tab("과제", Icons.Outlined.TaskAlt),
    Tab("할 일", Icons.AutoMirrored.Outlined.List),
    Tab("메모", Icons.Outlined.EditNote),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(repo: com.yunhu.schedule.data.Repository) {
    val snap by repo.snapshot.collectAsStateWithLifecycle(initialValue = Snapshot())
    val settings by repo.prefs.settings.collectAsStateWithLifecycle(initialValue = Settings())
    val syncing by repo.syncing.collectAsStateWithLifecycle()
    val error by repo.error.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val uri = LocalUriHandler.current

    var page by rememberSaveable { mutableStateOf(Page.Main) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    // 화면 시각 (수업 중 표시·지금 선 갱신용)
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            delay(30_000)
            value = LocalDateTime.now()
        }
    }

    // 앱으로 돌아올 때마다 노션에서 새로 받기
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        scope.launch { repo.sync() }
    }

    val open: (String?) -> Unit = { url ->
        if (url != null) runCatching { uri.openUri(url) }
    }
    val toggle: (Assignment) -> Unit = { a ->
        scope.launch { repo.setDone(a, !a.done)?.let { snackbar.showSnackbar(it) } }
    }
    val setStatus: (Task, String) -> Unit = { t, status ->
        scope.launch { repo.setTaskStatus(t, status)?.let { snackbar.showSnackbar(it) } }
    }
    val addTask: suspend (String, java.time.LocalDate?, String?) -> Boolean = { text, due, area ->
        val err = repo.addTask(text, due, area)
        if (err != null) snackbar.showSnackbar(err)
        err == null
    }
    val add: suspend (String, Boolean) -> Boolean = { text, today ->
        val err = repo.addHomeItem(text, today)
        if (err != null) snackbar.showSnackbar(err)
        err == null
    }

    when (page) {
        Page.Settings -> {
            BackHandler { page = Page.Main }
            SettingsScreen(repo, settings, snap.syncedAt, onBack = { page = Page.Main }, onAbout = { page = Page.About })
            return
        }
        Page.About -> {
            BackHandler { page = Page.Settings }
            AboutScreen(onBack = { page = Page.Settings })
            return
        }
        Page.Main -> Unit
    }

    Scaffold(
        containerColor = Yh.Ink,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (settings.demo) "윤후 일정표 · 예시" else "윤후 일정표",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (settings.demo) Yh.Amber else Yh.Muted,
                    )
                    IconButton(onClick = { page = Page.Settings }) {
                        Icon(Icons.Outlined.Settings, contentDescription = "설정", tint = Yh.Muted)
                    }
                }
                if (error != null && !settings.demo) {
                    Text(
                        error!!,
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Yh.Surface2)
                            .clickable { page = Page.Settings }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = Yh.Coral,
                    )
                }
            }
        },
        bottomBar = {
            NavigationBar(containerColor = Yh.Surface) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Icon(t.icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Yh.OnSky,
                            indicatorColor = Yh.Sky,
                            selectedTextColor = Yh.Text,
                            unselectedIconColor = Yh.Faint,
                            unselectedTextColor = Yh.Faint,
                        ),
                    )
                }
            }
        },
    ) { inner ->
        val pad = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 0.dp)
        PullToRefreshBox(
            isRefreshing = syncing,
            onRefresh = { scope.launch { repo.sync()?.let { snackbar.showSnackbar(it) } } },
            modifier = Modifier.fillMaxSize().padding(top = inner.calculateTopPadding()),
        ) {
            val today = now.toLocalDate()
            val bottomPad = PaddingValues(start = 20.dp, end = 20.dp, bottom = inner.calculateBottomPadding())
            Box(Modifier.fillMaxSize()) {
                when (tab) {
                    0 -> TodayScreen(snap, now, contentPadding = withBottom(pad, inner), onToggle = toggle, onTaskStatus = setStatus, onOpen = open)
                    1 -> TimetableScreen(snap, now, contentPadding = withBottom(pad, inner), onOpen = open)
                    2 -> TasksScreen(snap, today, contentPadding = withBottom(pad, inner), onToggle = toggle, onOpen = open)
                    3 -> WorkScreen(snap, today, contentPadding = bottomPad, onStatus = setStatus, onAdd = addTask, onOpen = open)
                    else -> MemoScreen(snap, today, contentPadding = bottomPad, onAdd = add, onOpen = open)
                }
            }
        }
    }
}

private fun withBottom(base: PaddingValues, inner: PaddingValues) = PaddingValues(
    start = 20.dp,
    end = 20.dp,
    top = base.calculateTopPadding(),
    bottom = inner.calculateBottomPadding(),
)
