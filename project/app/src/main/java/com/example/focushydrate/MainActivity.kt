package com.example.focushydrate

import com.example.focushydrate.ui.theme.ActionButton
import com.example.focushydrate.ui.theme.ActionStyle
import com.example.focushydrate.ui.theme.ChoiceChip
import com.example.focushydrate.ui.theme.StatusMessage
import android.Manifest
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.focushydrate.data.*
import com.example.focushydrate.localization.AppLanguage
import com.example.focushydrate.reminders.DrinkReminders
import com.example.focushydrate.reminders.ReminderStore
import com.example.focushydrate.ui.navigation.Screen
import com.example.focushydrate.ui.screens.*
import com.example.focushydrate.ui.theme.FocusHydrateTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var trackerRequest by mutableIntStateOf(0)
    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("open_tracker", false)) {
            trackerRequest++
            intent.removeExtra("open_tracker")
        }
    }
    override fun attachBaseContext(newBase: Context) { super.attachBaseContext(AppLanguage.wrap(newBase)) }
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_FocusHydrate)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent.getBooleanExtra("open_tracker", false)) {
            trackerRequest++
            intent.removeExtra("open_tracker")
        }
        setContent { FocusHydrateTheme { Surface { com.example.focushydrate.ui.theme.WithSounds { HydrationApp(trackerRequest) } } } }
    }
}

@Composable
fun HydrationApp(trackerRequest: Int = 0) {
    val context = LocalContext.current
    val accounts = remember {
        if (BuildConfig.FIREBASE_ACCOUNTS) FirebaseAccounts()
        else LocalAccounts(FirestoreAccountStorage(context.applicationContext))
    }
    val launchPrefs = remember {
        context.applicationContext.getSharedPreferences("app_launch_prefs", Context.MODE_PRIVATE)
    }
    var profile by remember { mutableStateOf<AccountProfile?>(null) }
    var loading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var notificationPromptFinished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    var locationPromptFinished by remember { mutableStateOf(false) }
    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { locationPromptFinished = true }

    LaunchedEffect(notificationPromptFinished) {
        if (!notificationPromptFinished) return@LaunchedEffect
        if (!launchPrefs.getBoolean("asked_location", false) && !hasLocationPermission(context)) {
            launchPrefs.edit().putBoolean("asked_location", true).apply()
            locationLauncher.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.ACCESS_FINE_LOCATION))
        } else locationPromptFinished = true
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationPromptFinished = true
        if (granted) {
            launchPrefs.edit().putBoolean("auto_enable_reminders", true).apply()
            scope.launch(Dispatchers.IO) {
                val activeId = profile?.id
                if (activeId != null) {
                    val reminderStore = ReminderStore(context.applicationContext)
                    val currentPlan = reminderStore.load(activeId)
                    if (!currentPlan.enabled && currentPlan.enabledAt == 0L) {
                        DrinkReminders.update(
                            context.applicationContext,
                            activeId,
                            currentPlan.copy(enabled = true, enabledAt = System.currentTimeMillis())
                        )
                    }
                    launchPrefs.edit().putBoolean("auto_enable_reminders", false).apply()
                } else {
                    DrinkReminders.refresh(context.applicationContext)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            DrinkReminders.createChannel(context.applicationContext)
        }
        val alreadyAsked = launchPrefs.getBoolean("asked_notification_permission", false)
        if (!alreadyAsked) {
            launchPrefs.edit().putBoolean("asked_notification_permission", true).apply()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notificationPromptFinished = true
            }
        } else {
            notificationPromptFinished = true
        }
    }

    LaunchedEffect(attempt) {
        loading = true; loadError = false
        try { profile = withContext(Dispatchers.IO) { accounts.current() } }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { loadError = true }
        finally { loading = false }
    }

    LaunchedEffect(loading, profile?.id) {
        if (!loading) {
            withContext(Dispatchers.IO) {
                val activeId = profile?.id
                if (activeId != null &&
                    launchPrefs.getBoolean("auto_enable_reminders", false) &&
                    DrinkReminders.allowed(context.applicationContext)
                ) {
                    val reminderStore = ReminderStore(context.applicationContext)
                    val currentPlan = reminderStore.load(activeId)
                    if (!currentPlan.enabled && currentPlan.enabledAt == 0L) {
                        DrinkReminders.update(
                            context.applicationContext,
                            activeId,
                            currentPlan.copy(enabled = true, enabledAt = System.currentTimeMillis())
                        )
                    }
                    launchPrefs.edit().putBoolean("auto_enable_reminders", false).apply()
                }
                DrinkReminders.refresh(context.applicationContext)
            }
        }
    }

    val language = AppLanguage.current(context)
    val onLanguage: (String) -> Unit = { next ->
        if (next != language) scope.launch {
            if (withContext(Dispatchers.IO) { AppLanguage.set(context, next) }) (context as? MainActivity)?.recreate()
        }
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding()) {
        when {
            loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
            loadError -> Column(Modifier.align(Alignment.Center).padding(24.dp)) {
                StatusMessage(stringResource(R.string.error_load))
                ActionButton(onClick = { attempt++ }) { Text(stringResource(R.string.retry)) }
            }
            profile == null -> AuthScreen(accounts, language, onLanguage) { profile = it }
            else -> profile?.let { active ->
                key(active.id) {
                    AccountHome(
                        profile = active,
                        accounts = accounts,
                        language = language,
                        onLanguage = onLanguage,
                        trackerRequest = trackerRequest,
                        canPromptMetrics = locationPromptFinished,
                        onProfile = { profile = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountHome(
    profile: AccountProfile,
    accounts: Accounts,
    language: String,
    onLanguage: (String) -> Unit,
    trackerRequest: Int,
    canPromptMetrics: Boolean,
    onProfile: (AccountProfile?) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val haptics = LocalHapticFeedback.current
    val sounds = com.example.focushydrate.ui.theme.LocalSounds.current
    val store = remember { HydrationStore(context.applicationContext) }
    val prefs = remember { context.applicationContext.getSharedPreferences("focushydrate_ui_prefs", Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf<List<DailyIntake>>(emptyList()) }
    var goal by remember { mutableIntStateOf(2000) }
    var defaultAmount by remember {
        mutableIntStateOf(prefs.getInt("default_amount_${profile.id}", 250).coerceIn(1, 5000))
    }
    var loaded by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var retry by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var currentScreen by rememberSaveable { mutableStateOf(Screen.Tracker) }
    var statistics by rememberSaveable { mutableStateOf(false) }
    var undoStack by remember { mutableStateOf<List<Int>>(emptyList()) }
    var shortUndoAttempts by remember(profile.id) { mutableIntStateOf(0) }
    var showBodyMetricsDialog by rememberSaveable(profile.id) { mutableStateOf(false) }

    val isPolish = resources.configuration.locales[0].language.equals("pl", ignoreCase = true)

    LaunchedEffect(trackerRequest) {
        if (trackerRequest > 0) {
            currentScreen = Screen.Tracker
            statistics = false
        }
    }
    var today by remember { mutableStateOf(Days.key()) }
    val scope = rememberCoroutineScope()
    var confirmed by remember(profile.id) { mutableStateOf<List<DailyIntake>?>(null) }
    fun undoPortions(day: String, entries: List<DailyIntake>): List<Int> =
        store.loadUndoPortions(profile.id, day, entries.find { it.day == day }?.millilitres ?: 0)

    LaunchedEffect(profile.id, retry) {
        loaded = false; error = null; undoStack = emptyList()
        try {
            history = withContext(Dispatchers.IO) { store.load(profile.id) }
            goal = withContext(Dispatchers.IO) { store.loadGoal(profile.id) }
            confirmed = withContext(Dispatchers.IO) { store.loadConfirmedBackup(profile.id) }
            today = Days.key()
            undoStack = undoPortions(today, history)
            loaded = true
        }
        catch (e: CancellationException) { throw e }
        catch (e: Exception) { error = resources.getString(R.string.error_load) }
    }

    var goalChecked by remember { mutableStateOf(false) }
    LaunchedEffect(loaded, busy, goal) {
        if (!loaded || busy || (goalChecked && !store.pendingGoal(profile.id))) return@LaunchedEffect
        while (isActive) {
            try {
                val local = goal.takeIf { store.hasGoal(profile.id) }
                val result = HydrationBackup(profile.id).reconcileGoal(local, store.pendingGoal(profile.id))
                if (busy) return@LaunchedEffect
                if (result != null) {
                    history = updateGoalForDay(history, today, result)
                    store.confirmGoal(profile.id, result, history)
                    goal = result
                    showBodyMetricsDialog = false
                }
                goalChecked = true
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("HydrationSync", "Goal sync failed", e)
                delay(30_000)
            }
        }
    }

    var rootReady by remember(profile.id) { mutableStateOf(false) }
    LaunchedEffect(profile.id, loaded, history, busy) {
        if (!loaded || busy || (confirmed == history && rootReady)) return@LaunchedEffect
        while (isActive) {
            var stage = "auth"
            try {
                val backup = HydrationBackup(profile.id)
                stage = "profiles/reconcile"
                val local = history
                val synced = backup.reconcile(local, confirmed)
                val merged = if (store.hasGoal(profile.id)) updateGoalForDay(synced, today, goal) else synced
                if (busy || history != local) return@LaunchedEffect
                store.saveConfirmedBackup(profile.id, synced)
                if (merged != synced) store.save(profile.id, merged, async = true)
                confirmed = synced
                history = merged
                undoStack = undoPortions(today, merged)
                // Independent of the actual backup so older rules cannot block it.
                if (!rootReady) {
                    stage = "hydration/set"
                    backup.markRoot()
                    rootReady = true
                }
                Log.i("HydrationSync", "Firestore: profile confirmed")
                break
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val code = (e as? FirebaseFirestoreException)?.code?.name ?: e.javaClass.simpleName
                Log.w("HydrationSync", "$stage $code")
                delay(30_000)
            }
        }
    }

    // Oddzielne pytanie o wzrost i wagę po pierwszym zalogowaniu/uruchomieniu
    LaunchedEffect(loaded, canPromptMetrics, profile.id, goalChecked) {
        if (!goalChecked || store.hasGoal(profile.id)) return@LaunchedEffect
        if (loaded && canPromptMetrics && !prefs.getBoolean("asked_body_metrics_${profile.id}", false)) {
            showBodyMetricsDialog = true
        }
    }

    LaunchedEffect(Unit) {
        while (isActive) {
            val currentDay = Days.key()
            if (currentDay != today && !busy) {
                today = currentDay
                undoStack = undoPortions(currentDay, history)
            }
            delay(15_000)
        }
    }
    fun updateDefaultAmount(newAmount: Int) {
        val valid = newAmount.coerceIn(1, 5000)
        defaultAmount = valid
        prefs.edit().putInt("default_amount_${profile.id}", valid).apply()
    }
    fun addWater(amount: Int) {
        if (busy || !loaded || amount <= 0) return
        busy = true
        scope.launch {
            try {
                val day = Days.key()
                if (day != today) {
                    today = day
                    undoStack = undoPortions(day, history)
                }
                val next = logWater(history, day, amount, goal)
                val previous = history.find { it.day == day }?.millilitres ?: 0
                val added = next.first { it.day == day }.millilitres - previous
                if (added == 0) return@launch
                val portions = undoStack + added
                val saved = withContext(Dispatchers.IO) {
                    store.saveWithUndoPortions(profile.id, next, day, portions, System.currentTimeMillis())
                }
                if (saved) {
                    history = next
                    if (previous < goal && previous + added >= goal) sounds?.celebrate()
                    if (today == day) undoStack = portions
                    error = null
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    withContext(Dispatchers.IO) { DrinkReminders.refresh(context.applicationContext) }
                } else {
                    error = resources.getString(R.string.error_storage)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = resources.getString(R.string.error_storage) }
            finally { busy = false }
        }
    }
    fun undoLastWater() {
        if (busy || !loaded) return
        busy = true
        scope.launch {
            try {
                val day = Days.key()
                if (day != today) {
                    today = day
                    undoStack = undoPortions(day, history)
                }
                val lastAmount = undoStack.lastOrNull() ?: return@launch
                val portions = undoStack.dropLast(1)
                val next = logWater(history, day, -lastAmount, goal)
                val saved = withContext(Dispatchers.IO) {
                    store.saveWithUndoPortions(profile.id, next, day, portions)
                }
                if (saved) {
                    history = next
                    if (today == day) undoStack = portions
                    shortUndoAttempts = 0
                    error = null
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    withContext(Dispatchers.IO) { DrinkReminders.refresh(context.applicationContext) }
                } else {
                    error = resources.getString(R.string.error_storage)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = resources.getString(R.string.error_storage) }
            finally { busy = false }
        }
    }
    fun resetTodayWater() {
        if (busy || !loaded) return
        busy = true
        scope.launch {
            try {
                val day = Days.key(); today = day
                val previous = history.find { it.day == day }?.millilitres ?: 0
                val next = logWater(history, day, -previous, goal)
                val saved = withContext(Dispatchers.IO) {
                    store.saveWithUndoPortions(profile.id, next, day, emptyList())
                }
                if (saved) {
                    history = next
                    if (today == day) undoStack = emptyList()
                    error = null
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                    withContext(Dispatchers.IO) { DrinkReminders.refresh(context.applicationContext) }
                } else {
                    error = resources.getString(R.string.error_storage)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = resources.getString(R.string.error_storage) }
            finally { busy = false }
        }
    }
    fun changeGoal(newGoal: Int) {
        if (busy || !loaded || (newGoal == goal && store.hasGoal(profile.id))) return
        busy = true
        scope.launch {
            try {
                val day = Days.key(); today = day
                val updatedHistory = updateGoalForDay(history, day, newGoal)
                val saved = withContext(Dispatchers.IO) {
                    store.saveGoal(profile.id, newGoal, updatedHistory)
                }
                if (saved) {
                    goalChecked = false
                    goal = newGoal
                    history = updatedHistory
                    error = null
                    haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                } else {
                    error = resources.getString(R.string.error_storage)
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = resources.getString(R.string.error_storage) }
            finally { busy = false }
        }
    }
    val unitKey = "volume_unit_${profile.id}"
    var unit by remember {
        mutableStateOf(VolumeUnit.entries.find { it.name == prefs.getString(unitKey, null) } ?: VolumeUnit.ML)
    }
    CompositionLocalProvider(LocalVolume provides unit) {
    Column(Modifier.fillMaxSize()) {
        error?.let { StatusMessage(it, Modifier.padding(12.dp)) }
        if (!loaded) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (error == null) CircularProgressIndicator()
                else ActionButton(onClick = { retry++ }) { Text(stringResource(R.string.retry)) }
            }
        } else Box(Modifier.weight(1f).fillMaxWidth()) {
            val intake = history.find { it.day == today }?.millilitres ?: 0
            when (currentScreen) {
                Screen.Map -> MapScreen(profile)
                Screen.Tracker -> if (statistics) StatisticsScreen(history, today) { statistics = false }
                else TrackerScreen(
                    intake = intake,
                    goal = goal,
                    defaultAmount = defaultAmount,
                    canUndo = undoStack.isNotEmpty() && intake > 0,
                    lastAddedAmount = undoStack.lastOrNull(),
                    onAddWater = { amount -> addWater(amount) },
                    onDefaultAmountChange = { updateDefaultAmount(it) },
                    onUndoWater = { undoLastWater() },
                    onResetData = { resetTodayWater() },
                    onStatistics = { statistics = true },
                    busy = busy,
                    showUndoHint = shortUndoAttempts >= 3,
                    onShortUndoPress = { shortUndoAttempts = (shortUndoAttempts + 1).coerceAtMost(3) }
                )
                Screen.Settings -> SettingsScreen(goal, profile, accounts, language, onLanguage, onProfile,
                    onUnitChange = {
                        unit = it
                        prefs.edit().putString(unitKey, it.name).apply()
                    },
                    onGoalChange = { changeGoal(it) },
                    onDelete = { password ->
                        when {
                            !accounts.verifyPassword(profile.id, password) ->
                                AccountResult.Failure(AccountIssue.CURRENT_PASSWORD)
                            !FirestoreWaterSpotStore().deleteAccountDataBlocking(profile.id) ->
                                AccountResult.Failure(AccountIssue.STORAGE)
                            else -> {
                                val result = accounts.delete(profile.id, password)
                                if (result is AccountResult.Success) {
                                    val historyCleared = store.delete(profile.id)
                                    val mapCleared = WaterSpotStore(context.applicationContext).deleteAccountData(profile.id)
                                    val remindersCleared = ReminderStore(context.applicationContext).delete(profile.id)
                                    val preferencesCleared = prefs.edit()
                                        .remove(unitKey)
                                        .remove("map_${profile.id}")
                                        .remove("default_amount_${profile.id}")
                                        .remove("asked_body_metrics_${profile.id}")
                                        .remove("weight_${profile.id}")
                                        .remove("height_${profile.id}")
                                        .commit()
                                    if (!(historyCleared && mapCleared && remindersCleared && preferencesCleared)) {
                                        Log.w("AccountDeletion", "Could not clear all local account data")
                                    }
                                    DrinkReminders.refresh(context.applicationContext)
                                }
                                result
                            }
                        }
                    }, onResetData = { resetTodayWater() }, dataBusy = busy)
            }
        }
        HydrationNavigation(currentScreen) {
            if (it == Screen.Tracker) statistics = false
            currentScreen = it
        }
    }

    }

    if (showBodyMetricsDialog) {
        var weightText by rememberSaveable { mutableStateOf("") }
        var heightText by rememberSaveable { mutableStateOf("") }
        var activity by rememberSaveable { mutableStateOf(ActivityLevel.MEDIUM) }

        val validWeight = weightText.toIntOrNull()?.takeIf { it in 35..200 }
        val validHeight = heightText.toIntOrNull()?.takeIf { it in 120..230 }
        val calculatedGoal = if (validWeight != null && validHeight != null) {
            calculateWaterGoal(validWeight, validHeight, activity)
        } else {
            null
        }

        fun dismissMetricsPrompt() {
            prefs.edit().putBoolean("asked_body_metrics_${profile.id}", true).apply()
            showBodyMetricsDialog = false
        }

        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { dismissMetricsPrompt() },
            title = {
                Text(
                    if (isPolish) "Dopasuj dzienny cel wody"
                    else "Personalize your daily water goal"
                )
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isPolish) {
                            "Podaj swoją wagę i wzrost, aby obliczyć zalecaną ilość wody na dzień."
                        } else {
                            "Enter your weight and height to calculate your recommended daily water intake."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedTextField(
                        value = weightText,
                        onValueChange = { weightText = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = inputColors(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.goal_weight_kg)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = heightText,
                        onValueChange = { heightText = it.filter(Char::isDigit).take(3) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = inputColors(),
                        singleLine = true,
                        label = { Text(stringResource(R.string.goal_height_cm)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    Text(
                        text = stringResource(R.string.goal_activity),
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityLevel.entries.forEach { level ->
                            val labelRes = when (level) {
                                ActivityLevel.LOW -> R.string.activity_low
                                ActivityLevel.MEDIUM -> R.string.activity_medium
                                ActivityLevel.HIGH -> R.string.activity_high
                            }
                            ChoiceChip(
                                selected = activity == level,
                                onClick = { activity = level },
                                label = { Text(stringResource(labelRes)) }
                            )
                        }
                    }
                    if (calculatedGoal != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (isPolish) {
                                    "Sugerowany cel dzienny: ${unit.format(calculatedGoal)}"
                                } else {
                                    "Suggested daily goal: ${unit.format(calculatedGoal)}"
                                },
                                modifier = Modifier.padding(12.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    } else if (weightText.isNotEmpty() || heightText.isNotEmpty()) {
                        Text(
                            text = if (isPolish) {
                                "Wpisz poprawną wagę (35–200 kg) i wzrost (120–230 cm)."
                            } else {
                                "Enter a valid weight (35–200 kg) and height (120–230 cm)."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                ActionButton(
                    enabled = calculatedGoal != null,
                    busy = busy,
                    onClick = {
                        val nextGoal = calculatedGoal ?: return@ActionButton
                        prefs.edit()
                            .putBoolean("asked_body_metrics_${profile.id}", true)
                            .putInt("weight_${profile.id}", validWeight!!)
                            .putInt("height_${profile.id}", validHeight!!)
                            .apply()
                        showBodyMetricsDialog = false
                        changeGoal(nextGoal)
                    }
                ) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, onClick = { dismissMetricsPrompt() }) {
                    Text(if (isPolish) "Pomiń" else "Skip")
                }
            }
        )
    }
}

@Composable
private fun HydrationNavigation(currentScreen: Screen, onSelect: (Screen) -> Unit) {
    androidx.compose.material3.NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Screen.entries.forEach { screen ->
            NavigationBarItem(
                selected = currentScreen == screen,
                onClick = com.example.focushydrate.ui.theme.audible { onSelect(screen) },
                icon = { Icon(screen.icon, contentDescription = null) },
                label = { Text(stringResource(screen.titleRes)) },
                colors = NavigationBarItemDefaults.colors(
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
