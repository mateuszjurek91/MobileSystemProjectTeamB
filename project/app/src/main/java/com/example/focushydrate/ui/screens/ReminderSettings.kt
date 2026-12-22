package com.example.focushydrate.ui.screens

import com.example.focushydrate.ui.theme.ActionButton
import com.example.focushydrate.ui.theme.ActionStyle
import com.example.focushydrate.ui.theme.ChoiceChip
import com.example.focushydrate.ui.theme.MessageTone
import com.example.focushydrate.ui.theme.StatusMessage
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.util.Calendar
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.focushydrate.R
import com.example.focushydrate.data.HydrationStore
import com.example.focushydrate.reminders.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReminderSettings(accountId: String, blocked: Boolean = false) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val store = remember { ReminderStore(context.applicationContext) }
    val hydrationStore = remember { HydrationStore(context.applicationContext) }

    var plan by remember(accountId) { mutableStateOf<ReminderPlan?>(null) }
    var lastDrinkAt by remember(accountId) { mutableLongStateOf(0L) }
    var busy by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }
    var statusNotice by remember { mutableStateOf<String?>(null) }
    var permitted by remember { mutableStateOf(DrinkReminders.allowed(context)) }
    var pickingStart by remember(accountId) { mutableStateOf<Boolean?>(null) }
    var lastSavedTimeField by remember(accountId) { mutableStateOf<Boolean?>(null) }

    val locale = resources.configuration.locales[0]

    fun refreshState() {
        scope.launch {
            withContext(Dispatchers.IO) {
                DrinkReminders.refresh(context.applicationContext)
                lastDrinkAt = hydrationStore.lastDrink(accountId)
            }
            permitted = DrinkReminders.allowed(context)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { refreshState() }

    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshState()
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(accountId, attempt) {
        try {
            val loaded = withContext(Dispatchers.IO) { store.load(accountId) }
            lastDrinkAt = withContext(Dispatchers.IO) { hydrationStore.lastDrink(accountId) }
            plan = loaded.copy(weekdays = (1..7).toSet())
            error = null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            error = resources.getString(R.string.error_load)
        }
    }

    fun applyPlan(
        next: ReminderPlan,
        askPermissionIfNeeded: Boolean = false,
        editedStart: Boolean? = null
    ) {
        val previous = plan ?: return
        if (busy || blocked) return
        val dailyPlan = next.copy(weekdays = (1..7).toSet())
        busy = true
        plan = dailyPlan
        error = null
        statusNotice = null
        scope.launch {
            try {
                val ok = withContext(Dispatchers.IO) {
                    DrinkReminders.update(context.applicationContext, accountId, dailyPlan)
                }
                if (ok) {
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    if (editedStart != null) lastSavedTimeField = editedStart
                    permitted = DrinkReminders.allowed(context)
                    if (askPermissionIfNeeded && dailyPlan.enabled && !permitted && Build.VERSION.SDK_INT >= 33) {
                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                } else {
                    plan = previous
                    error = resources.getString(R.string.error_storage)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                plan = previous
                error = resources.getString(R.string.error_storage)
            } finally {
                busy = false
            }
        }
    }

    Card(shape = RoundedCornerShape(16.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val current = plan
            if (current == null) {
                Text(stringResource(R.string.drink_reminders), style = MaterialTheme.typography.titleMedium)
                val loadError = error
                if (loadError == null) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                } else {
                    StatusMessage(loadError) {
                        ActionButton(onClick = { error = null; attempt++ }) {
                            Text(stringResource(R.string.retry))
                        }
                    }
                }
            } else {
                val nextTimestamp = remember(current, lastDrinkAt, permitted) {
                    if (!current.enabled || !permitted) null
                    else nextReminder(current, System.currentTimeMillis(), lastDrinkAt)
                }

                // Nagłówek + główny przełącznik
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .toggleable(
                            value = current.enabled,
                            enabled = !blocked,
                            role = Role.Switch,
                            onValueChange = { turnOn ->
                                val next = current.copy(
                                    enabled = turnOn,
                                    enabledAt = if (turnOn && !current.enabled) System.currentTimeMillis() else current.enabledAt
                                )
                                applyPlan(next, askPermissionIfNeeded = turnOn && !current.enabled)
                            }
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = if (current.enabled) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsOff,
                        contentDescription = null,
                        tint = if (current.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.drink_reminders),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = formatNextStatus(resources, nextTimestamp, current.enabled, permitted, locale),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = current.enabled, onCheckedChange = null)
                }

                AnimatedVisibility(visible = current.enabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        if (!permitted) {
                            StatusMessage(stringResource(R.string.reminders_blocked)) {
                                ActionButton(
                                    style = ActionStyle.Secondary,
                                    busy = blocked,
                                    onClick = {
                                        val intent = if (Build.VERSION.SDK_INT >= 26) {
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                        } else {
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                        }
                                        runCatching { context.startActivity(intent) }
                                            .onFailure { error = resources.getString(R.string.error_storage) }
                                    }
                                ) {
                                    Text(stringResource(R.string.reminder_system_settings))
                                }
                            }
                        }

                        // 1. Częstotliwość z wyraźnym wyróżnieniem aktywnego interwału
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = stringResource(R.string.reminder_interval),
                                style = MaterialTheme.typography.labelLarge
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(30, 60, 120, 180).forEach { minutes ->
                                    val selected = current.intervalMinutes == minutes
                                    ChoiceChip(
                                        selected = selected,

                                        onClick = {
                                            if (!selected) applyPlan(current.copy(intervalMinutes = minutes))
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                        leadingIcon = if (selected) {
                                            {
                                                Icon(
                                                    Icons.Filled.Check,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(FilterChipDefaults.IconSize)
                                                )
                                            }
                                        } else null,
                                        label = {
                                            Text(
                                                text = if (minutes % 60 == 0) {
                                                    stringResource(R.string.reminder_hours_short, minutes / 60)
                                                } else {
                                                    stringResource(R.string.reminder_minutes, minutes)
                                                },
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                maxLines = 1
                                            )
                                        }
                                    )
                                }
                            }
                        }

                        // 2. Zakres godzin
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TimeBox(
                                label = stringResource(R.string.reminder_start),
                                minutes = current.startMinute,
                                active = (pickingStart ?: lastSavedTimeField) == true,
                                enabled = !blocked,
                                modifier = Modifier.weight(1f),
                                onClick = { if (!busy) pickingStart = true }
                            )
                            TimeBox(
                                label = stringResource(R.string.reminder_end),
                                minutes = current.endMinute,
                                active = (pickingStart ?: lastSavedTimeField) == false,
                                enabled = !blocked,
                                modifier = Modifier.weight(1f),
                                onClick = { if (!busy) pickingStart = false }
                            )
                        }

                        // 3. Przycisk testu powiadomień
                        ActionButton(
                            style = ActionStyle.Secondary,
                            enabled = permitted,
                            busy = blocked,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val sent = DrinkReminders.sendTest(context.applicationContext)
                                statusNotice = if (sent) {
                                    resources.getString(R.string.reminder_test_sent)
                                } else {
                                    resources.getString(R.string.error_storage)
                                }
                            }
                        ) {
                            Text(stringResource(R.string.reminder_test_send))
                        }
                    }
                }

                statusNotice?.let {
                    StatusMessage(it, tone = MessageTone.Info)
                }
                error?.let {
                    StatusMessage(it)
                }
            }
        }
    }

    val isStartDialog = pickingStart
    val currentPlan = plan
    if (isStartDialog != null && currentPlan != null) {
        val initialMinutes = if (isStartDialog) currentPlan.startMinute else (currentPlan.endMinute % 1440)
        var hour by remember { mutableIntStateOf(initialMinutes / 60) }
        var minute by remember { mutableIntStateOf(initialMinutes % 60) }
        val picked = hour * 60 + minute
        val end = if (picked == 0) 1440 else picked
        val valid = if (isStartDialog) picked < currentPlan.endMinute else end > currentPlan.startMinute
        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { pickingStart = null },
            title = {
                Text(
                    stringResource(
                        if (isStartDialog) R.string.reminder_start else R.string.reminder_end
                    )
                )
            },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically) {
                        TimeWheel(23, hour, R.string.hours) { hour = it }
                        Text(":", style = MaterialTheme.typography.headlineMedium)
                        TimeWheel(59, minute, R.string.minutes) { minute = it }
                    }
                    if (!valid) {
                        StatusMessage(stringResource(R.string.reminder_time_order))
                    }
                }
            },
            confirmButton = {
                ActionButton(enabled = valid, onClick = {
                    val nextPlan = if (isStartDialog) currentPlan.copy(startMinute = picked)
                    else currentPlan.copy(endMinute = end)
                    pickingStart = null
                    applyPlan(nextPlan, editedStart = isStartDialog)
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, onClick = { pickingStart = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
private fun TimeWheel(max: Int, initial: Int, label: Int, change: (Int) -> Unit) {
    val description = stringResource(label)
    androidx.compose.ui.viewinterop.AndroidView(
        modifier = Modifier.width(100.dp).height(160.dp),
        factory = { context ->
            android.widget.NumberPicker(context).apply {
                contentDescription = description
                descendantFocusability = android.view.ViewGroup.FOCUS_BLOCK_DESCENDANTS
                minValue = 0
                maxValue = max
                displayedValues = Array(max + 1) { it.toString().padStart(2, '0') }
                value = initial
                wrapSelectorWheel = true
                setOnValueChangedListener { _, _, next -> change(next) }
            }
        }
    )
}

@Composable
private fun TimeBox(
    label: String,
    minutes: Int,
    active: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = com.example.focushydrate.ui.theme.audible(onClick),
        enabled = enabled,
        modifier = modifier.semantics { selected = active },
        shape = RoundedCornerShape(12.dp),
        border = if (active) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant),
        color = if (active) colors.primaryContainer else colors.surface,
        contentColor = if (active) colors.onPrimaryContainer else colors.onSurface
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (active) colors.onPrimaryContainer else colors.onSurfaceVariant
                )
                Text(
                    text = formatMinuteOfDay(minutes),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Icon(
                imageVector = if (active) Icons.Filled.Check else Icons.Outlined.AccessTime,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = if (active) colors.onPrimaryContainer else colors.primary
            )
        }
    }
}

private fun formatMinuteOfDay(minutes: Int): String =
    if (minutes >= 1440) "24:00"
    else String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

private fun formatNextStatus(
    resources: android.content.res.Resources,
    nextMillis: Long?,
    enabled: Boolean,
    permitted: Boolean,
    locale: Locale
): String {
    if (!enabled) return resources.getString(R.string.reminder_status_off)
    if (!permitted) return resources.getString(R.string.reminder_status_permission)
    if (nextMillis == null) return resources.getString(R.string.reminder_status_unscheduled)

    val today = Calendar.getInstance()
    val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val next = Calendar.getInstance().apply { timeInMillis = nextMillis }
    val time = DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(Date(nextMillis))
    return when {
        next.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            next.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) ->
            resources.getString(R.string.reminder_status_today, time)
        next.get(Calendar.YEAR) == tomorrow.get(Calendar.YEAR) &&
            next.get(Calendar.DAY_OF_YEAR) == tomorrow.get(Calendar.DAY_OF_YEAR) ->
            resources.getString(R.string.reminder_status_tomorrow, time)
        else -> resources.getString(
            R.string.reminder_status_date,
            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale).format(Date(nextMillis))
        )
    }
}
