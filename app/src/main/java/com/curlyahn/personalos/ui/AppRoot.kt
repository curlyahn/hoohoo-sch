package com.curlyahn.personalos.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.curlyahn.personalos.data.DbDef
import com.curlyahn.personalos.data.Record
import com.curlyahn.personalos.data.Repository

sealed interface Screen {
    data class Edit(val def: DbDef, val record: Record) : Screen
    data class ListOf(val def: DbDef) : Screen
    data object Settings : Screen
}

/** 화면 이동을 한곳에서 처리 */
class Nav(private val repo: Repository, private val stack: MutableList<Screen>) {
    fun edit(def: DbDef, r: Record) { stack.add(Screen.Edit(def, r)) }
    fun new(def: DbDef, extra: Map<String, String> = emptyMap()) {
        val r = repo.newRecord(def)
        stack.add(Screen.Edit(def, r.copy(values = r.values + extra)))
    }
    fun list(def: DbDef) { stack.add(Screen.ListOf(def)) }
    fun settings() { stack.add(Screen.Settings) }
    fun back() { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) }
}

private data class Tab(val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("오늘", Icons.Filled.Home),
    Tab("할 일", Icons.Filled.CheckCircle),
    Tab("학교", Icons.Filled.DateRange),
    Tab("가계부", Icons.Filled.ShoppingCart),
    Tab("더보기", Icons.Filled.Menu),
)

@Composable
fun AppRoot(repo: Repository) {
    val stack = remember { mutableStateListOf<Screen>() }
    val nav = remember { Nav(repo, stack) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val records by repo.records.collectAsState()
    val status by repo.status.collectAsState()

    BackHandler(enabled = stack.isNotEmpty()) { nav.back() }
    LaunchedEffect(Unit) { if (repo.token.isBlank()) nav.settings() }
    RequestNotificationPermission()

    when (val top = stack.lastOrNull()) {
        is Screen.Edit -> EditScreen(repo, records, top.def, top.record, onClose = { nav.back() })
        is Screen.ListOf -> GenericListScreen(repo, records, status, top.def, nav)
        Screen.Settings -> SettingsScreen(repo, status, records, onBack = { nav.back() })
        null -> Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { pad ->
            Box(Modifier.padding(pad)) {
                when (tab) {
                    0 -> HomeScreen(repo, records, status, nav)
                    1 -> TaskScreen(repo, records, status, nav)
                    2 -> SchoolScreen(repo, records, status, nav)
                    3 -> FinanceScreen(repo, records, status, nav)
                    else -> MoreScreen(records, nav)
                }
            }
        }
    }
}

@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < 33) return
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
