package com.grasscut.pro

import android.app.Activity
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = LocalRepository(this)
        setContent {
            GrassCutRoot(repo)
        }
    }
}

enum class AppScreen(val label: String, val icon: ImageVector) {
    WORK("Work", Icons.Rounded.Timer),
    SCHEDULE("Schedule", Icons.Rounded.CalendarMonth),
    COSTS("Costs", Icons.Rounded.LocalGasStation),
    SUMMARY("Summary", Icons.Rounded.BarChart),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun GrassCutRoot(repo: LocalRepository) {
    var settings by remember { mutableStateOf(repo.loadSettings()) }
    var workLogs by remember { mutableStateOf(repo.loadWorkLogs()) }
    var schedules by remember { mutableStateOf(repo.loadSchedules()) }
    var expenses by remember { mutableStateOf(repo.loadExpenses()) }
    var timerState by remember { mutableStateOf(repo.loadTimer()) }
    var currentScreen by remember { mutableStateOf(AppScreen.WORK) }

    var prefillClient by remember { mutableStateOf("") }
    var prefillPhone by remember { mutableStateOf("") }
    var prefillRate by remember { mutableStateOf("") }

    val context = LocalContext.current

    DisposableEffect(timerState.isRunning, settings.wakeLock) {
        val window = (context as? Activity)?.window
        if (timerState.isRunning && settings.wakeLock) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    GrassCutTheme(themeId = settings.themeId) {
        val p = LocalAppPalette.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(p.backgroundBrush())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            modifier = Modifier.size(30.dp),
                            shape = RoundedCornerShape(9.dp),
                            color = p.accent
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Grass, contentDescription = null, tint = p.onAccent, modifier = Modifier.size(18.dp))
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = settings.bizName.ifBlank { "GrassCut Pro" },
                            color = p.text,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = p.accentBg,
                            border = BorderStroke(1.dp, p.border)
                        ) {
                            Text(
                                text = LocalDate.now().format(DateTimeFormatter.ofPattern("dd MMM")),
                                color = p.accentHi,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val order = listOf("glass", "red", "bw", "green")
                                    val next = order[(order.indexOf(settings.themeId) + 1) % order.size]
                                    settings = settings.copy(themeId = next)
                                    repo.saveSettings(settings)
                                    val label = when (next) {
                                        "glass" -> "Liquid Glass"
                                        "red" -> "Black & Red"
                                        "bw" -> "Black & White"
                                        else -> "Emerald Green"
                                    }
                                    Toast.makeText(context, "$label theme", Toast.LENGTH_SHORT).show()
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = p.card,
                            border = BorderStroke(1.dp, p.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Contrast, contentDescription = "Theme", tint = p.text, modifier = Modifier.size(17.dp))
                            }
                        }
                        val isSet = currentScreen == AppScreen.SETTINGS
                        Surface(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    currentScreen = if (isSet) AppScreen.WORK else AppScreen.SETTINGS
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSet) p.accent else p.card,
                            border = BorderStroke(1.dp, if (isSet) p.accent else p.border)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = if (isSet) p.onAccent else p.text, modifier = Modifier.size(17.dp))
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (currentScreen) {
                        AppScreen.WORK -> WorkScreen(
                            repo = repo,
                            settings = settings,
                            workLogs = workLogs,
                            timerState = timerState,
                            onTimerChange = {
                                timerState = it
                                repo.saveTimer(it)
                            },
                            prefillClient = prefillClient,
                            prefillPhone = prefillPhone,
                            prefillRate = prefillRate,
                            onConsumePrefill = {
                                prefillClient = ""
                                prefillPhone = ""
                                prefillRate = ""
                            },
                            onUpdateRate = { r ->
                                settings = settings.copy(defaultRate = r)
                                repo.saveSettings(settings)
                            },
                            onSaveWork = { w ->
                                workLogs = listOf(w) + workLogs
                                repo.saveWorkLogs(workLogs)
                            },
                            onUpdateWork = { updated ->
                                workLogs = workLogs.map { if (it.id == updated.id) updated else it }
                                repo.saveWorkLogs(workLogs)
                            },
                            onTogglePaid = { id ->
                                workLogs = workLogs.map { if (it.id == id) it.copy(isPaid = !it.isPaid) else it }
                                repo.saveWorkLogs(workLogs)
                            },
                            onDeleteWork = { id ->
                                workLogs = workLogs.filterNot { it.id == id }
                                repo.saveWorkLogs(workLogs)
                            },
                            onOpenSettings = { currentScreen = AppScreen.SETTINGS }
                        )

                        AppScreen.SCHEDULE -> ScheduleScreen(
                            schedules = schedules,
                            defaultRate = settings.defaultRate,
                            onAddSchedule = { item ->
                                schedules = (schedules + item).sortedWith(
                                    compareBy<ScheduledWork> { it.isCompleted }.thenBy { it.date }.thenBy { it.time }
                                )
                                repo.saveSchedules(schedules)
                            },
                            onToggleComplete = { id ->
                                schedules = schedules.map {
                                    if (it.id == id) it.copy(isCompleted = !it.isCompleted) else it
                                }.sortedWith(
                                    compareBy<ScheduledWork> { it.isCompleted }.thenBy { it.date }.thenBy { it.time }
                                )
                                repo.saveSchedules(schedules)
                            },
                            onDeleteSchedule = { id ->
                                schedules = schedules.filterNot { it.id == id }
                                repo.saveSchedules(schedules)
                            },
                            onStartFromSchedule = { s ->
                                prefillClient = s.clientName
                                prefillPhone = s.phone
                                prefillRate = s.ratePerHour.toInt().toString()
                                currentScreen = AppScreen.WORK
                            }
                        )

                        AppScreen.COSTS -> CostsScreen(
                            expenses = expenses,
                            fuelPrice = settings.fuelPrice,
                            onAddExpense = { item ->
                                expenses = listOf(item) + expenses
                                repo.saveExpenses(expenses)
                            },
                            onDeleteExpense = { id ->
                                expenses = expenses.filterNot { it.id == id }
                                repo.saveExpenses(expenses)
                            }
                        )

                        AppScreen.SUMMARY -> SummaryScreen(
                            settings = settings,
                            workLogs = workLogs,
                            expenses = expenses
                        )

                        AppScreen.SETTINGS -> SettingsScreen(
                            repo = repo,
                            settings = settings,
                            workLogs = workLogs,
                            onSaveSettings = {
                                settings = it
                                repo.saveSettings(it)
                            },
                            onResetAll = {
                                workLogs = emptyList()
                                schedules = emptyList()
                                expenses = emptyList()
                                timerState = TimerState()
                                repo.saveWorkLogs(workLogs)
                                repo.saveSchedules(schedules)
                                repo.saveExpenses(expenses)
                                repo.saveTimer(timerState)
                            }
                        )
                    }
                }
            }

            val navItems = listOf(AppScreen.WORK, AppScreen.SCHEDULE, AppScreen.COSTS, AppScreen.SUMMARY)
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = p.navBg,
                border = BorderStroke(1.dp, p.borderHi),
                shadowElevation = 14.dp
            ) {
                Row(
                    modifier = Modifier.padding(5.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    navItems.forEach { screen ->
                        val active = currentScreen == screen
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) p.accentBg else Color.Transparent)
                                .clickable { currentScreen = screen }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = screen.icon,
                                contentDescription = screen.label,
                                tint = if (active) p.accentHi else p.muted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = screen.label,
                                color = if (active) p.accentHi else p.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
