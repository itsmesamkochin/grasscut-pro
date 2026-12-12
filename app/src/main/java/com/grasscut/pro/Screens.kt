@file:OptIn(ExperimentalMaterial3Api::class)

package com.grasscut.pro

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalAppPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = p.card,
        border = BorderStroke(1.dp, p.border)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun CleanField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    val p = LocalAppPalette.current
    Column(modifier = modifier) {
        Text(
            text = label.uppercase(),
            color = p.muted,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp
        )
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(13.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = p.accent,
                unfocusedBorderColor = p.border,
                focusedTextColor = p.text,
                unfocusedTextColor = p.text,
                cursorColor = p.accentHi,
                focusedContainerColor = if (p.isGlass) Color(0x66040A16) else Color.Black,
                unfocusedContainerColor = if (p.isGlass) Color(0x52040A16) else Color.Black
            )
        )
    }
}

@Composable
fun SegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    val p = LocalAppPalette.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = p.card,
        border = BorderStroke(1.dp, p.border)
    ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            options.forEachIndexed { idx, label ->
                val sel = idx == selectedIndex
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(idx) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) p.accentBg else Color.Transparent,
                    border = if (sel) BorderStroke(1.dp, p.borderHi) else null
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            color = if (sel) p.accentHi else p.muted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun WorkScreen(
    repo: LocalRepository,
    settings: AppSettings,
    workLogs: List<WorkLog>,
    timerState: TimerState,
    onTimerChange: (TimerState) -> Unit,
    prefillClient: String,
    prefillPhone: String,
    prefillRate: String,
    onConsumePrefill: () -> Unit,
    onUpdateRate: (Double) -> Unit,
    onSaveWork: (WorkLog) -> Unit,
    onUpdateWork: (WorkLog) -> Unit,
    onTogglePaid: (Long) -> Unit,
    onDeleteWork: (Long) -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalAppPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isManual by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }

    var client by remember { mutableStateOf(timerState.client) }
    var phone by remember { mutableStateOf("") }
    var rateText by remember { mutableStateOf(settings.defaultRate.roundToInt().toString()) }
    var notes by remember { mutableStateOf("") }

    var mStart by remember { mutableStateOf("") }
    var mEnd by remember { mutableStateOf("") }
    var mPause by remember { mutableStateOf("") }
    var mDate by remember { mutableStateOf(LocalDate.now().toString()) }

    var activeBillId by remember { mutableStateOf<Long?>(null) }
    var editingWork by remember { mutableStateOf<WorkLog?>(null) }

    var nowTick by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(prefillClient, prefillPhone, prefillRate) {
        if (prefillClient.isNotEmpty()) {
            client = prefillClient
            if (prefillPhone.isNotEmpty()) {
                phone = prefillPhone
                showMore = true
            }
            if (prefillRate.isNotEmpty()) rateText = prefillRate
            onConsumePrefill()
        }
    }

    LaunchedEffect(timerState.isRunning, timerState.pausedAtMs) {
        while (timerState.isRunning || timerState.pausedAtMs > 0L) {
            nowTick = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val elapsedSec = if (timerState.isRunning && timerState.startEpochMs > 0L) {
        timerState.accumSec + max(0L, (nowTick - timerState.startEpochMs) / 1000L)
    } else {
        timerState.accumSec
    }
    val totalPauseSec = timerState.totalPauseSec + if (!timerState.isRunning && timerState.pausedAtMs > 0L) {
        max(0L, (nowTick - timerState.pausedAtMs) / 1000L)
    } else 0L

    val rate = rateText.toDoubleOrNull() ?: 0.0

    val manualNetMins = remember(mStart, mEnd, mPause) {
        val s = parseHHMMToMins(mStart)
        val e = parseHHMMToMins(mEnd)
        val pm = mPause.toIntOrNull()?.coerceAtLeast(0) ?: 0
        if (s == null || e == null) 0 else {
            var span = e - s
            if (span < 0) span += 1440
            max(0, span - pm)
        }
    }

    val liveCharge = if (isManual) {
        applyBillingRules(manualNetMins, rate, settings).second
    } else {
        val mins = (elapsedSec / 60L).toInt()
        if (mins > 0) applyBillingRules(mins, rate, settings).second else 0.0
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        item {
            SegmentedBar(
                options = listOf("Live Timer", "Manual Time"),
                selectedIndex = if (isManual) 1 else 0,
                onSelect = { isManual = it == 1 }
            )
        }

        item {
            GlassCard {
                if (!isManual) {
                    FlipClockDisplay(
                        elapsedSec = elapsedSec,
                        isRunning = timerState.isRunning,
                        isPaused = !timerState.isRunning && timerState.accumSec > 0L
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Charge  ", color = p.muted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(formatRs(liveCharge), color = p.text, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    val statusLine = when {
                        totalPauseSec > 0L || (!timerState.isRunning && timerState.pausedAtMs > 0L) ->
                            "${if (!timerState.isRunning && timerState.pausedAtMs > 0L) "PAUSED • " else ""}Pause ${totalPauseSec / 60}m ${String.format("%02d", totalPauseSec % 60)}s"
                        timerState.firstStartHHMM.isNotBlank() -> "Started ${timerState.firstStartHHMM}"
                        else -> ""
                    }
                    if (statusLine.isNotEmpty()) {
                        Text(
                            text = statusLine,
                            color = p.amber,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                val now = System.currentTimeMillis()
                                val fmt = DateTimeFormatter.ofPattern("HH:mm")
                                val next = if (!timerState.isRunning) {
                                    val first = timerState.firstStartHHMM.ifBlank { LocalTime.now().format(fmt) }
                                    val addedPause = if (timerState.pausedAtMs > 0L) max(0L, (now - timerState.pausedAtMs) / 1000L) else 0L
                                    timerState.copy(
                                        isRunning = true,
                                        startEpochMs = now,
                                        firstStartHHMM = first,
                                        pausedAtMs = 0L,
                                        totalPauseSec = timerState.totalPauseSec + addedPause,
                                        client = client
                                    )
                                } else {
                                    timerState.copy(
                                        isRunning = false,
                                        accumSec = elapsedSec,
                                        startEpochMs = 0L,
                                        pausedAtMs = now,
                                        client = client
                                    )
                                }
                                onTimerChange(next)
                            },
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (timerState.isRunning) p.amber else p.accent
                            )
                        ) {
                            Text(
                                text = when {
                                    timerState.isRunning -> "Pause"
                                    timerState.accumSec > 0L -> "Resume"
                                    else -> "Start"
                                },
                                color = if (timerState.isRunning) Color(0xFF1A1202) else p.onAccent,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        OutlinedButton(
                            onClick = { onTimerChange(TimerState()) },
                            modifier = Modifier.weight(0.45f).height(48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, p.border)
                        ) {
                            Text("Reset", color = p.text, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Start (HH:mm)", mStart, { mStart = it }, Modifier.weight(1f))
                        CleanField("End (HH:mm)", mEnd, { mEnd = it }, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Pause (Mins)", mPause, { mPause = it.filter(Char::isDigit) }, Modifier.weight(1f), KeyboardType.Number)
                        CleanField("Date (YYYY-MM-DD)", mDate, { mDate = it }, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (p.isGlass) Color(0x55040A16) else Color.Black,
                        border = BorderStroke(1.dp, p.border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Net ${formatDur(manualNetMins)}", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text(formatRs(liveCharge), color = p.accentHi, fontSize = 22.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanField(
                        label = "Client / Plot",
                        value = client,
                        onValueChange = {
                            client = it
                            if (timerState.isRunning || timerState.accumSec > 0L) {
                                onTimerChange(timerState.copy(client = it))
                            }
                        },
                        modifier = Modifier.weight(1.5f)
                    )
                    CleanField(
                        label = "₹ / Hour",
                        value = rateText,
                        onValueChange = {
                            rateText = it.filter { c -> c.isDigit() || c == '.' }
                            val r = rateText.toDoubleOrNull()
                            if (r != null && r > 0) onUpdateRate(r)
                        },
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number
                    )
                }

                TextButton(
                    onClick = { showMore = !showMore },
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (showMore) "− Hide WhatsApp & Notes" else "+ WhatsApp No. & Notes",
                        color = p.muted,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (showMore) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("WhatsApp No.", phone, { phone = it }, Modifier.weight(1f), KeyboardType.Phone)
                        CleanField("Notes", notes, { notes = it }, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                Button(
                    onClick = {
                        if (rate <= 0) return@Button
                        val rawMins: Int
                        val pauseMins: Int
                        val st: String
                        val en: String
                        val dt: String
                        val fmt = DateTimeFormatter.ofPattern("HH:mm")
                        if (!isManual) {
                            if (elapsedSec <= 0L) return@Button
                            rawMins = max(1, (elapsedSec / 60.0).roundToInt())
                            pauseMins = (totalPauseSec / 60.0).roundToInt()
                            val nowTime = LocalTime.now()
                            en = nowTime.format(fmt)
                            st = timerState.firstStartHHMM.ifBlank { nowTime.minusMinutes((rawMins + pauseMins).toLong()).format(fmt) }
                            dt = LocalDate.now().toString()
                        } else {
                            if (manualNetMins <= 0) return@Button
                            rawMins = manualNetMins
                            pauseMins = mPause.toIntOrNull()?.coerceAtLeast(0) ?: 0
                            st = mStart.trim()
                            en = mEnd.trim()
                            dt = mDate.ifBlank { LocalDate.now().toString() }
                        }
                        val (billedMins, totalAmt) = applyBillingRules(rawMins, rate, settings)
                        val entry = WorkLog(
                            id = System.currentTimeMillis(),
                            clientName = client.trim().ifBlank { "Grass Cutting" },
                            phone = phone.trim(),
                            date = dt,
                            startTime = st,
                            endTime = en,
                            pauseMinutes = pauseMins,
                            durationMinutes = billedMins,
                            ratePerHour = rate,
                            baseAmount = totalAmt,
                            totalAmount = totalAmt,
                            isPaid = false,
                            notes = notes.trim()
                        )
                        onSaveWork(entry)
                        onTimerChange(TimerState())
                        client = ""
                        phone = ""
                        notes = ""
                        mStart = ""
                        mEnd = ""
                        mPause = ""

                        if (settings.waWebhook.isNotBlank() && entry.phone.isNotBlank()) {
                            scope.launch {
                                val ok = sendWebhookReceipt(entry, settings)
                                Toast.makeText(context, if (ok) "Bill auto-sent via Webhook" else "Saved (Webhook error)", Toast.LENGTH_SHORT).show()
                            }
                        } else if (settings.autoWa && entry.phone.isNotBlank()) {
                            openWhatsAppBill(context, entry, settings)
                        } else {
                            Toast.makeText(context, "Work saved", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = rate > 0 && ((!isManual && elapsedSec > 0L) || (isManual && manualNetMins > 0)),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) {
                    Text("Save Work", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("RECENT JOBS", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Text("${workLogs.size}", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (workLogs.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp), contentAlignment = Alignment.Center) {
                    Text("No work logged yet", color = p.muted, fontSize = 13.sp)
                }
            }
        }

        items(workLogs, key = { it.id }) { w ->
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(w.clientName, color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        val pausePart = if (w.pauseMinutes > 0) " • -${w.pauseMinutes}m" else ""
                        Text(
                            "${w.date} • ${w.startTime}–${w.endTime}$pausePart • ${formatDur(w.durationMinutes)}",
                            color = p.muted,
                            fontSize = 12.sp
                        )
                        if (w.notes.isNotBlank()) {
                            Text(w.notes, color = p.muted, fontSize = 12.sp)
                        }
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(formatRs(w.totalAmount), color = p.accentHi, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${formatRs(w.ratePerHour)}/hr", color = p.muted, fontSize = 11.sp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = Color.White.copy(alpha = 0.06f))
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (w.isPaid) p.accentBg else p.amberBg,
                            modifier = Modifier.clickable { onTogglePaid(w.id) }
                        ) {
                            Text(
                                text = if (w.isPaid) "● Paid" else "○ Pending",
                                color = if (w.isPaid) p.accentHi else p.amber,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = p.card2,
                            border = BorderStroke(1.dp, p.borderHi),
                            modifier = Modifier.clickable { activeBillId = w.id }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = p.accentHi, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (w.isPaid) "Receipt" else "Bill", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = p.card2,
                            border = BorderStroke(1.dp, p.border),
                            modifier = Modifier.size(34.dp).clickable { editingWork = w }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = p.text, modifier = Modifier.size(16.dp))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = p.redBg,
                            modifier = Modifier.size(34.dp).clickable { onDeleteWork(w.id) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    val activeBill = workLogs.find { it.id == activeBillId }
    if (activeBill != null) {
        BillReceiptDialog(
            work = activeBill,
            settings = settings,
            onDismiss = { activeBillId = null },
            onTogglePaid = { onTogglePaid(activeBill.id) },
            onUpdateWork = onUpdateWork,
            onOpenSettings = {
                activeBillId = null
                onOpenSettings()
            }
        )
    }

    if (editingWork != null) {
        EditWorkDialog(
            work = editingWork!!,
            settings = settings,
            onDismiss = { editingWork = null },
            onSave = { updated ->
                onUpdateWork(updated)
                editingWork = null
                Toast.makeText(context, "Work updated", Toast.LENGTH_SHORT).show()
            }
        )
    }
}

@Composable
fun EditWorkDialog(
    work: WorkLog,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onSave: (WorkLog) -> Unit
) {
    val p = LocalAppPalette.current
    var modeIdx by remember { mutableStateOf(0) }
    var hrs by remember { mutableStateOf((work.durationMinutes / 60).toString()) }
    var mins by remember { mutableStateOf((work.durationMinutes % 60).toString()) }
    var startT by remember { mutableStateOf(work.startTime) }
    var endT by remember { mutableStateOf(work.endTime) }
    var pauseM by remember { mutableStateOf(if (work.pauseMinutes > 0) work.pauseMinutes.toString() else "") }
    var client by remember { mutableStateOf(work.clientName) }
    var phone by remember { mutableStateOf(work.phone) }
    var rateT by remember { mutableStateOf(work.ratePerHour.roundToInt().toString()) }
    var date by remember { mutableStateOf(work.date) }
    var notes by remember { mutableStateOf(work.notes) }

    val rate = rateT.toDoubleOrNull() ?: 0.0
    val rawMins = if (modeIdx == 0) {
        (hrs.toIntOrNull()?.coerceAtLeast(0) ?: 0) * 60 + (mins.toIntOrNull()?.coerceAtLeast(0) ?: 0)
    } else {
        val s = parseHHMMToMins(startT)
        val e = parseHHMMToMins(endT)
        val pm = pauseM.toIntOrNull()?.coerceAtLeast(0) ?: 0
        if (s == null || e == null) 0 else {
            var sp = e - s
            if (sp < 0) sp += 1440
            max(0, sp - pm)
        }
    }
    val (billedMins, baseAmt) = applyBillingRules(rawMins, rate, settings)
    val finalTotal = max(0.0, baseAmt + work.extraAmount - work.discountAmount)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(24.dp),
            color = p.sheetBg,
            border = BorderStroke(1.dp, p.borderHi)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Edit Hours & Details", color = p.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = null, tint = p.muted) }
                }

                SegmentedBar(listOf("Hours & Mins", "Start / End"), modeIdx) { modeIdx = it }

                if (modeIdx == 0) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Hours", hrs, { hrs = it.filter(Char::isDigit) }, Modifier.weight(1f), KeyboardType.Number)
                        CleanField("Minutes", mins, { mins = it.filter(Char::isDigit) }, Modifier.weight(1f), KeyboardType.Number)
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Start (HH:mm)", startT, { startT = it }, Modifier.weight(1f))
                        CleanField("End (HH:mm)", endT, { endT = it }, Modifier.weight(1f))
                    }
                    CleanField("Pause (Mins)", pauseM, { pauseM = it.filter(Char::isDigit) }, keyboardType = KeyboardType.Number)
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, p.border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Net ${formatDur(billedMins)}", color = p.text, fontWeight = FontWeight.Bold)
                        Text(formatRs(finalTotal), color = p.accentHi, fontSize = 20.sp, fontWeight = FontWeight.Black)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanField("Client / Plot", client, { client = it }, Modifier.weight(1.4f))
                    CleanField("₹ / Hr", rateT, { rateT = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.weight(1f), KeyboardType.Number)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanField("Date", date, { date = it }, Modifier.weight(1f))
                    CleanField("WhatsApp No.", phone, { phone = it }, Modifier.weight(1f), KeyboardType.Phone)
                }
                CleanField("Notes", notes, { notes = it })

                Button(
                    onClick = {
                        if (billedMins <= 0 || rate <= 0) return@Button
                        val pm = if (modeIdx == 1) (pauseM.toIntOrNull()?.coerceAtLeast(0) ?: 0) else work.pauseMinutes
                        val finalStart = if (modeIdx == 1) startT.ifBlank { work.startTime } else work.startTime
                        val finalEnd = if (modeIdx == 1) {
                            endT.ifBlank { work.endTime }
                        } else {
                            val sm = parseHHMMToMins(work.startTime)
                            if (sm != null) minsToHHMM(sm + billedMins + pm) else work.endTime
                        }
                        onSave(
                            work.copy(
                                clientName = client.trim().ifBlank { "Grass Cutting" },
                                phone = phone.trim(),
                                date = date.ifBlank { work.date },
                                notes = notes.trim(),
                                ratePerHour = rate,
                                startTime = finalStart,
                                endTime = finalEnd,
                                pauseMinutes = pm,
                                durationMinutes = billedMins,
                                baseAmount = baseAmt,
                                totalAmount = finalTotal
                            )
                        )
                    },
                    enabled = billedMins > 0 && rate > 0,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) {
                    Text("Save Changes", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}

@Composable
fun BillReceiptDialog(
    work: WorkLog,
    settings: AppSettings,
    onDismiss: () -> Unit,
    onTogglePaid: () -> Unit,
    onUpdateWork: (WorkLog) -> Unit,
    onOpenSettings: () -> Unit
) {
    val p = LocalAppPalette.current
    val context = LocalContext.current

    var showExtras by remember { mutableStateOf(false) }
    var extraLbl by remember(work.id) { mutableStateOf(work.extraLabel) }
    var extraAmt by remember(work.id) { mutableStateOf(if (work.extraAmount > 0) work.extraAmount.roundToInt().toString() else "") }
    var discAmt by remember(work.id) { mutableStateOf(if (work.discountAmount > 0) work.discountAmount.roundToInt().toString() else "") }

    val qrBitmap = remember(work.totalAmount, work.isPaid, settings.upiId, p.id) {
        if (settings.upiId.isNotBlank() && !work.isPaid) {
            generateQrBitmap(buildUpiUri(work, settings), 380, p.qrInkHex)
        } else null
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth(0.94f),
            shape = RoundedCornerShape(26.dp),
            color = p.sheetBg,
            border = BorderStroke(1.dp, p.borderHi)
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (work.isPaid) "Payment Receipt" else "Bill / Invoice",
                        color = p.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, contentDescription = null, tint = p.muted) }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = p.card,
                    border = BorderStroke(1.dp, p.borderHi)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(p.accentBg)
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(settings.bizName.ifBlank { "GrassCut Pro" }, color = p.text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                                val idLine = "${if (work.isPaid) "RECEIPT" else "BILL"} #GC-${work.id.toString().takeLast(4)}" +
                                    if (settings.phone.isNotBlank()) " • ${settings.phone}" else ""
                                Text(idLine, color = p.muted, fontSize = 11.sp)
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (work.isPaid) p.accentBg else p.amberBg,
                                border = BorderStroke(1.dp, if (work.isPaid) p.borderHi else p.amber.copy(alpha = 0.4f)),
                                modifier = Modifier.clickable { onTogglePaid() }
                            ) {
                                Text(
                                    text = if (work.isPaid) "● Paid" else "○ Unpaid",
                                    color = if (work.isPaid) p.accentHi else p.amber,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = if (work.isPaid) "AMOUNT PAID" else "BILL AMOUNT DUE",
                                color = p.muted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Text(
                                text = formatRs(work.totalAmount),
                                color = p.accentHi,
                                fontSize = 40.sp,
                                fontWeight = FontWeight.Black
                            )
                            if (work.isPaid) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = p.accentBg,
                                    border = BorderStroke(1.dp, p.borderHi)
                                ) {
                                    Text(
                                        "✓ PAYMENT RECEIVED",
                                        color = p.accentHi,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = p.borderHi, thickness = 1.dp)

                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BillRow("Payer / Plot", work.clientName)
                            BillRow("Date", work.date)
                            BillRow("Work Time", "${work.startTime} – ${work.endTime}")
                            if (work.pauseMinutes > 0) BillRow("Pause", "${work.pauseMinutes} mins")
                            BillRow("Duration", "${formatDur(work.durationMinutes)} @ ${formatRs(work.ratePerHour)}/hr")
                            if (work.extraAmount > 0 || work.discountAmount > 0) {
                                BillRow("Work Charge", formatRs(work.baseAmount))
                            }
                            if (work.extraAmount > 0) {
                                BillRow(work.extraLabel.ifBlank { "Extra Charge" }, "+${formatRs(work.extraAmount)}")
                            }
                            if (work.discountAmount > 0) {
                                BillRow("Discount", "-${formatRs(work.discountAmount)}")
                            }
                            if (work.notes.isNotBlank()) BillRow("Notes", work.notes)

                            TextButton(
                                onClick = { showExtras = !showExtras },
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    if (showExtras) "− Hide Extra / Discount" else "+ Add Extra Charge / Discount",
                                    color = p.accentHi,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            if (showExtras) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    CleanField("Extra Label", extraLbl, { extraLbl = it }, Modifier.weight(1f))
                                    CleanField("Extra (₹)", extraAmt, { extraAmt = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.weight(1f), KeyboardType.Number)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                                    CleanField("Discount (₹)", discAmt, { discAmt = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.weight(1f), KeyboardType.Number)
                                    Button(
                                        onClick = {
                                            val ex = extraAmt.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                            val dc = discAmt.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
                                            val newTot = max(0.0, work.baseAmount + ex - dc)
                                            onUpdateWork(
                                                work.copy(
                                                    extraLabel = extraLbl.trim(),
                                                    extraAmount = ex,
                                                    discountAmount = dc,
                                                    totalAmount = newTot
                                                )
                                            )
                                            showExtras = false
                                            Toast.makeText(context, "Bill updated", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.weight(1f).height(52.dp),
                                        shape = RoundedCornerShape(13.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                                    ) {
                                        Text("Update Bill", color = p.onAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }

                            if (qrBitmap != null) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Image(
                                            bitmap = qrBitmap.asImageBitmap(),
                                            contentDescription = "UPI QR",
                                            modifier = Modifier.size(180.dp)
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(settings.upiId, color = Color(p.qrInkHex), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                        Text("Scan to pay bill • GPay / PhonePe / Paytm", color = Color(0xFF4B5563), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            } else if (settings.upiId.isBlank()) {
                                OutlinedButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.align(Alignment.CenterHorizontally),
                                    border = BorderStroke(1.dp, p.border)
                                ) {
                                    Text("+ Set UPI ID in Settings for QR", color = p.accentHi, fontSize = 12.sp)
                                }
                            }

                            if (settings.footer.isNotBlank()) {
                                Text(
                                    text = settings.footer,
                                    color = p.muted,
                                    fontSize = 11.sp,
                                    fontStyle = FontStyle.Italic,
                                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (work.phone.isNotBlank()) {
                                openWhatsAppBill(context, work, settings)
                            } else {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, buildBillText(work, settings))
                                }
                                context.startActivity(Intent.createChooser(intent, "Send Bill via WhatsApp"))
                            }
                        },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                    ) {
                        Text("Send WhatsApp", color = p.onAccent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                    OutlinedButton(
                        onClick = { shareBillPng(context, work, settings, p) },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, p.border)
                    ) {
                        Text("Share Bill PNG", color = p.text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            val ok = saveBillPngToGallery(context, work, settings, p)
                            Toast.makeText(context, if (ok) "Saved to Pictures/GrassCutPro" else "Save failed", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.border)
                    ) {
                        Text("Save PNG", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            copyTextToClipboard(context, "GrassCut Bill", buildBillText(work, settings))
                            Toast.makeText(context, "Bill copied", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f).height(40.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, p.border)
                    ) {
                        Text("Copy Text", color = p.text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun BillRow(label: String, value: String) {
    val p = LocalAppPalette.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = p.muted, fontSize = 13.sp)
        Text(value, color = p.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ScheduleScreen(
    schedules: List<ScheduledWork>,
    defaultRate: Double,
    onAddSchedule: (ScheduledWork) -> Unit,
    onToggleComplete: (Long) -> Unit,
    onDeleteSchedule: (Long) -> Unit,
    onStartFromSchedule: (ScheduledWork) -> Unit
) {
    val p = LocalAppPalette.current
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }

    var client by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(LocalDate.now().toString()) }
    var time by remember { mutableStateOf("08:00") }
    var estHrs by remember { mutableStateOf("2") }
    var rate by remember { mutableStateOf(defaultRate.roundToInt().toString()) }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        item {
            Button(
                onClick = { showForm = !showForm },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent)
            ) {
                Text(if (showForm) "Close" else "+ Add Committed Work", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
            }
        }

        if (showForm) {
            item {
                GlassCard {
                    CleanField("Client Name", client, { client = it })
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Location", location, { location = it }, Modifier.weight(1f))
                        CleanField("Phone", phone, { phone = it }, Modifier.weight(1f), KeyboardType.Phone)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Date (YYYY-MM-DD)", date, { date = it }, Modifier.weight(1.2f))
                        CleanField("Time (HH:mm)", time, { time = it }, Modifier.weight(1f))
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CleanField("Est. Hours", estHrs, { estHrs = it }, Modifier.weight(1f), KeyboardType.Number)
                        CleanField("₹ / Hour", rate, { rate = it }, Modifier.weight(1f), KeyboardType.Number)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    CleanField("Notes", notes, { notes = it })
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (client.isBlank()) return@Button
                            onAddSchedule(
                                ScheduledWork(
                                    id = System.currentTimeMillis(),
                                    clientName = client.trim(),
                                    location = location.trim(),
                                    phone = phone.trim(),
                                    date = date.ifBlank { LocalDate.now().toString() },
                                    time = time.ifBlank { "08:00" },
                                    estimatedHours = estHrs.toDoubleOrNull() ?: 1.0,
                                    ratePerHour = rate.toDoubleOrNull() ?: defaultRate,
                                    notes = notes.trim()
                                )
                            )
                            client = ""; location = ""; phone = ""; notes = ""
                            showForm = false
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                    ) {
                        Text("Save Commitment", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("UPCOMING WORKS", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Text("${schedules.count { !it.isCompleted }}", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        items(schedules, key = { it.id }) { s ->
            GlassCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = s.clientName,
                            color = if (s.isCompleted) p.muted else p.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (s.isCompleted) TextDecoration.LineThrough else TextDecoration.None
                        )
                        if (s.location.isNotBlank()) Text(s.location, color = p.accentHi, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("${s.date} • ${s.time} • ${s.estimatedHours}h @ ${formatRs(s.ratePerHour)}/hr", color = p.muted, fontSize = 12.sp)
                        if (s.notes.isNotBlank()) Text(s.notes, color = p.muted, fontSize = 12.sp)
                    }
                    if (s.phone.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = p.accentBg,
                            border = BorderStroke(1.dp, p.borderHi),
                            modifier = Modifier.size(34.dp).clickable {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${s.phone}")))
                            }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Call, contentDescription = "Call", tint = p.accentHi, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!s.isCompleted) {
                            Button(
                                onClick = { onStartFromSchedule(s) },
                                colors = ButtonDefaults.buttonColors(containerColor = p.accent),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                            ) {
                                Text("Start", color = p.onAccent, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { onToggleComplete(s.id) },
                            border = BorderStroke(1.dp, p.border),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(if (s.isCompleted) "Done ✓" else "Mark Done", color = p.text, fontSize = 12.sp)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = p.redBg,
                        modifier = Modifier.size(34.dp).clickable { onDeleteSchedule(s.id) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.red, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CostsScreen(
    expenses: List<ExpenseItem>,
    fuelPrice: Double,
    onAddExpense: (ExpenseItem) -> Unit,
    onDeleteExpense: (Long) -> Unit
) {
    val p = LocalAppPalette.current
    val categories = listOf("Petrol", "2T Oil", "Line/Blade", "Service", "Transport", "Other")
    var cat by remember { mutableStateOf("Petrol") }
    var liters by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val fuelTotal = expenses.filter { it.category == "Petrol" || it.category == "2T Oil" }.sumOf { it.amount }
    val otherTotal = expenses.filter { it.category != "Petrol" && it.category != "2T Oil" }.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Text("FUEL & OIL", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(fuelTotal), color = p.red, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                GlassCard(Modifier.weight(1f)) {
                    Text("OTHER COSTS", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(otherTotal), color = p.amber, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        item {
            GlassCard {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(categories) { c ->
                        val sel = cat == c
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (sel) p.accentBg else Color.Black.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, if (sel) p.borderHi else p.border),
                            modifier = Modifier.clickable { cat = c }
                        ) {
                            Text(
                                text = c,
                                color = if (sel) p.accentHi else p.muted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (cat == "Petrol" || cat == "2T Oil") {
                        CleanField(
                            label = "Liters",
                            value = liters,
                            onValueChange = {
                                liters = it.filter { c -> c.isDigit() || c == '.' }
                                val l = liters.toDoubleOrNull()
                                if (cat == "Petrol" && fuelPrice > 0 && l != null && l > 0) {
                                    amount = (l * fuelPrice).roundToInt().toString()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            keyboardType = KeyboardType.Number
                        )
                    }
                    CleanField(
                        label = "Amount (₹)",
                        value = amount,
                        onValueChange = { amount = it.filter { c -> c.isDigit() || c == '.' } },
                        modifier = Modifier.weight(1f),
                        keyboardType = KeyboardType.Number
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                CleanField("Note", notes, { notes = it })
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val a = amount.toDoubleOrNull() ?: 0.0
                        if (a <= 0) return@Button
                        onAddExpense(
                            ExpenseItem(
                                id = System.currentTimeMillis(),
                                category = cat,
                                amount = a,
                                liters = liters.toDoubleOrNull() ?: 0.0,
                                date = LocalDate.now().toString(),
                                notes = notes.trim()
                            )
                        )
                        amount = ""; liters = ""; notes = ""
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.accent)
                ) {
                    Text("Add Expense", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("EXPENSES", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Text("${expenses.size}", color = p.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        items(expenses, key = { it.id }) { e ->
            GlassCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (e.liters > 0) "${e.category} • ${e.liters}L" else e.category,
                            color = p.text, fontSize = 15.sp, fontWeight = FontWeight.Bold
                        )
                        Text(
                            e.date + if (e.notes.isNotBlank()) " • ${e.notes}" else "",
                            color = p.muted, fontSize = 12.sp
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(formatRs(e.amount), color = p.red, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = p.redBg,
                            modifier = Modifier.size(34.dp).clickable { onDeleteExpense(e.id) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = p.red, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SummaryScreen(
    settings: AppSettings,
    workLogs: List<WorkLog>,
    expenses: List<ExpenseItem>
) {
    val p = LocalAppPalette.current
    val context = LocalContext.current
    var filterIdx by remember { mutableStateOf(0) }
    val modes = listOf("Today", "Month", "All")
    val today = LocalDate.now().toString()
    val ym = today.take(7)

    val fw = when (filterIdx) {
        0 -> workLogs.filter { it.date == today }
        1 -> workLogs.filter { it.date.startsWith(ym) }
        else -> workLogs
    }
    val fe = when (filterIdx) {
        0 -> expenses.filter { it.date == today }
        1 -> expenses.filter { it.date.startsWith(ym) }
        else -> expenses
    }

    val mins = fw.sumOf { it.durationMinutes }
    val earn = fw.sumOf { it.totalAmount }
    val paid = fw.filter { it.isPaid }.sumOf { it.totalAmount }
    val pend = earn - paid
    val cost = fe.sumOf { it.amount }
    val profit = earn - cost

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        item {
            SegmentedBar(modes, filterIdx) { filterIdx = it }
        }
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                color = p.accentBg,
                border = BorderStroke(1.dp, p.borderHi)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        "NET PROFIT • ${modes[filterIdx].uppercase()}",
                        color = p.accentHi,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.2.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(formatRs(profit), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Black)
                    Text("${formatDur(mins)} • ${fw.size} jobs", color = p.text.copy(alpha = 0.78f), fontSize = 13.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Text("EARNINGS", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(earn), color = p.accentHi, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                GlassCard(Modifier.weight(1f)) {
                    Text("COSTS", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(cost), color = p.red, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassCard(Modifier.weight(1f)) {
                    Text("RECEIVED", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(paid), color = p.text, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
                GlassCard(Modifier.weight(1f)) {
                    Text("PENDING", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(formatRs(pend), color = p.amber, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        item {
            Button(
                onClick = {
                    val txt = buildString {
                        appendLine("${settings.bizName} (${modes[filterIdx]})")
                        appendLine("Jobs: ${fw.size} | Time: ${formatDur(mins)}")
                        appendLine("Earnings: ${formatRs(earn)} (Paid ${formatRs(paid)}, Pending ${formatRs(pend)})")
                        appendLine("Costs: ${formatRs(cost)}")
                        appendLine("Net Profit: ${formatRs(profit)}")
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, txt)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Summary"))
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent)
            ) {
                Text("Share Summary", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
fun SettingsScreen(
    repo: LocalRepository,
    settings: AppSettings,
    workLogs: List<WorkLog>,
    onSaveSettings: (AppSettings) -> Unit,
    onResetAll: () -> Unit
) {
    val p = LocalAppPalette.current
    val context = LocalContext.current

    var bizName by remember(settings) { mutableStateOf(settings.bizName) }
    var phone by remember(settings) { mutableStateOf(settings.phone) }
    var upiId by remember(settings) { mutableStateOf(settings.upiId) }
    var footer by remember(settings) { mutableStateOf(settings.footer) }
    var rate by remember(settings) { mutableStateOf(settings.defaultRate.roundToInt().toString()) }
    var minCharge by remember(settings) { mutableStateOf(if (settings.minCharge > 0) settings.minCharge.roundToInt().toString() else "") }
    var rounding by remember(settings) { mutableStateOf(settings.rounding) }
    var fuelPrice by remember(settings) { mutableStateOf(settings.fuelPrice.toString()) }
    var wakeLock by remember(settings) { mutableStateOf(settings.wakeLock) }
    var autoWa by remember(settings) { mutableStateOf(settings.autoWa) }
    var webhook by remember(settings) { mutableStateOf(settings.waWebhook) }
    var showResetConfirm by remember { mutableStateOf(false) }

    val themeIds = listOf("glass", "red", "bw", "green")
    val themeLabels = listOf("Liquid", "Red", "B & W", "Green")

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp)
    ) {
        item {
            GlassCard {
                Text("APP THEME", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(10.dp))
                SegmentedBar(
                    options = themeLabels,
                    selectedIndex = themeIds.indexOf(settings.themeId).coerceAtLeast(0),
                    onSelect = { idx ->
                        onSaveSettings(settings.copy(themeId = themeIds[idx]))
                    }
                )
            }
        }

        item {
            GlassCard {
                Text("BUSINESS & PAYMENT", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(10.dp))
                CleanField("Business Name", bizName, { bizName = it })
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanField("Phone", phone, { phone = it }, Modifier.weight(1f), KeyboardType.Phone)
                    CleanField("UPI ID (for QR)", upiId, { upiId = it }, Modifier.weight(1f))
                }
                Spacer(modifier = Modifier.height(8.dp))
                CleanField("Receipt Footer", footer, { footer = it })
            }
        }

        item {
            GlassCard {
                Text("RATES & FUEL", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CleanField("Default ₹ / Hr", rate, { rate = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.weight(1f), KeyboardType.Number)
                    CleanField("Min. Visit (₹)", minCharge, { minCharge = it.filter { c -> c.isDigit() || c == '.' } }, Modifier.weight(1f), KeyboardType.Number)
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text("TIME ROUNDING", color = p.muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                val rOpts = listOf(1, 5, 15)
                SegmentedBar(
                    options = listOf("Exact", "Nearest 5m", "Nearest 15m"),
                    selectedIndex = rOpts.indexOf(rounding).coerceAtLeast(0),
                    onSelect = { rounding = rOpts[it] }
                )
                Spacer(modifier = Modifier.height(10.dp))
                CleanField("Petrol ₹ / Liter", fuelPrice, { fuelPrice = it.filter { c -> c.isDigit() || c == '.' } }, keyboardType = KeyboardType.Number)
            }
        }

        item {
            GlassCard {
                Text("FIELD & WHATSAPP", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Keep Screen Awake", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Stay on while live timer runs", color = p.muted, fontSize = 11.sp)
                    }
                    Switch(checked = wakeLock, onCheckedChange = { wakeLock = it })
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Auto-Open WhatsApp", color = p.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Open chat with bill on save", color = p.muted, fontSize = 11.sp)
                    }
                    Switch(checked = autoWa, onCheckedChange = { autoWa = it })
                }
                Spacer(modifier = Modifier.height(8.dp))
                CleanField("Webhook URL (Optional)", webhook, { webhook = it })
            }
        }

        item {
            Button(
                onClick = {
                    onSaveSettings(
                        settings.copy(
                            bizName = bizName.trim().ifBlank { "GrassCut Pro" },
                            phone = phone.trim(),
                            upiId = upiId.trim(),
                            footer = footer.trim(),
                            defaultRate = rate.toDoubleOrNull()?.takeIf { it > 0 } ?: settings.defaultRate,
                            minCharge = minCharge.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0,
                            rounding = rounding,
                            fuelPrice = fuelPrice.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 105.0,
                            wakeLock = wakeLock,
                            autoWa = autoWa,
                            waWebhook = webhook.trim()
                        )
                    )
                    Toast.makeText(context, "Settings saved", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = p.accent)
            ) {
                Text("Save Settings", color = p.onAccent, fontWeight = FontWeight.ExtraBold)
            }
        }

        item {
            GlassCard {
                Text("BACKUP & DATA", color = p.accentHi, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.9.sp)
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            shareFileText(context, "GrassCutPro_${LocalDate.now()}.json", repo.exportAllJson(), "application/json")
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, p.border),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Export JSON", color = p.text, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            shareFileText(context, "GrassCutPro_${LocalDate.now()}.csv", repo.exportLogsCsv(workLogs), "text/csv")
                        },
                        modifier = Modifier.weight(1f),
                        border = BorderStroke(1.dp, p.border),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Export CSV", color = p.text, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = p.redBg)
                ) {
                    Text("Reset All Data", color = p.red, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            containerColor = p.sheetBg,
            title = { Text("Reset All Data?", color = p.text, fontWeight = FontWeight.Bold) },
            text = { Text("This will delete all work logs, schedules, and expenses.", color = p.muted) },
            confirmButton = {
                TextButton(onClick = {
                    onResetAll()
                    showResetConfirm = false
                    Toast.makeText(context, "All data cleared", Toast.LENGTH_SHORT).show()
                }) { Text("Reset", color = p.red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Cancel", color = p.text) }
            }
        )
    }
}
