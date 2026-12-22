package com.example.focushydrate.ui.screens

import com.example.focushydrate.ui.theme.ActionButton
import com.example.focushydrate.ui.theme.ActionStyle
import com.example.focushydrate.ui.theme.MessageTone
import com.example.focushydrate.ui.theme.StatusMessage
import android.annotation.SuppressLint
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.view.ViewGroup
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.focushydrate.R
import com.example.focushydrate.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MapScreen(profile: AccountProfile) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val position = rememberMapPosition()
    val prefs = remember { context.getSharedPreferences("focushydrate_ui_prefs", 0) }
    val cameraKey = "map_" + profile.id
    val connectivity = remember(context) { context.getSystemService(ConnectivityManager::class.java) }
    fun hasInternet(): Boolean =
        connectivity?.getNetworkCapabilities(connectivity.activeNetwork)
            ?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true

    val store = remember { FirestoreWaterSpotStore() }
    var dataAttempt by remember { mutableIntStateOf(0) }
    var spotsReady by remember { mutableStateOf(false) }
    var feedbackReady by remember { mutableStateOf(false) }
    val loaded = spotsReady && feedbackReady
    var loadError by remember { mutableStateOf(false) }
    var spots by remember { mutableStateOf(emptyList<WaterSpot>()) }
    var reports by remember { mutableStateOf(emptyList<SpotFeedback>()) }

    LaunchedEffect(profile.id, dataAttempt) {
        loadError = false
        try {
            coroutineScope {
                launch {
                    store.observeSpots().collect { points ->
                        spots = points
                        spotsReady = true
                    }
                }
                launch {
                    store.observeFeedback().collect { feedback ->
                        reports = feedback
                        feedbackReady = true
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            loadError = true
        }
    }

    var feedbackSpot by remember { mutableStateOf<WaterSpot?>(null) }

    var message by remember { mutableStateOf<String?>(null) }
    var adding by rememberSaveable { mutableStateOf(false) }
    var selectedPoint by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var spotToDelete by remember { mutableStateOf<WaterSpot?>(null) }
    var pointName by rememberSaveable { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    var pendingVotes by remember { mutableStateOf(emptySet<Pair<String, String>>()) }
    var ready by remember { mutableStateOf(false) }
    var mapState by remember { mutableStateOf("loading") }
    var reload by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    var online by remember(connectivity) { mutableStateOf(hasInternet()) }
    val translations = remember(resources, resources.configuration.locales[0], online) {
        mapTranslations(resources, online)
    }
    LaunchedEffect(online) {
        if (online && message == resources.getString(R.string.error_offline)) message = null
        if (online && loadError) dataAttempt++
    }
    DisposableEffect(connectivity) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                scope.launch { online = hasInternet() }
            }

            override fun onLost(network: Network) {
                scope.launch { online = hasInternet() }
            }
        }
        connectivity?.registerDefaultNetworkCallback(callback)
        onDispose { connectivity?.unregisterNetworkCallback(callback) }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val hapticFeedback = LocalHapticFeedback.current
    val offlineBannerScale = remember { Animatable(1f) }
    var offlineTapCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(offlineTapCount, online) {
        offlineBannerScale.snapTo(1f)
        if (online) {
            offlineTapCount = 0
        } else if (offlineTapCount > 0) {
            offlineBannerScale.animateTo(1.06f, tween(durationMillis = 160))
            offlineBannerScale.animateTo(1f, tween(durationMillis = 340))
        }
    }
    var pointsJson by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(spotsReady, feedbackReady, spots, reports) {
        if (spotsReady || feedbackReady) {
            pointsJson = withContext(Dispatchers.Default) { WaterSpotStore.toJson(spots, reports) }
        }
    }

    fun requireInternet(): Boolean {
        val connected = hasInternet()
        message = if (connected) null else resources.getString(R.string.error_offline)
        if (!connected) hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
        return connected
    }

    suspend fun writeToMap(write: suspend () -> Unit): Boolean {
        return try {
            write()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            message = resources.getString(if (hasInternet()) R.string.error_storage else R.string.error_offline)
            hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
            false
        }
    }

    Column(Modifier.fillMaxSize()) {
        val offlineMessage = stringResource(R.string.error_offline)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.map_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(R.string.point_count, spots.size), style = MaterialTheme.typography.labelMedium)
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.rating_key), style = MaterialTheme.typography.labelMedium)
            RatingLabel(Color(0xFF15803D), "≥75%")
            RatingLabel(Color(0xFFCA8200), "50–<75%")
            RatingLabel(Color(0xFFC02635), "<50%")
            RatingLabel(Color(0xFF64748B), stringResource(R.string.unrated))
        }
        val messageInsets = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        if (loaded && spots.isEmpty() && !adding) {
            StatusMessage(stringResource(R.string.map_no_points), messageInsets, MessageTone.Info)
        }
        message?.takeUnless { !online && it == offlineMessage }?.let { StatusMessage(it, messageInsets) }
        if (loadError) {
            StatusMessage(stringResource(R.string.error_load), messageInsets) {
                ActionButton(onClick = { dataAttempt++ }) { Text(stringResource(R.string.retry)) }
            }
        }
        if (online && mapState == "error") {
            StatusMessage(stringResource(R.string.map_error), messageInsets) {
                ActionButton(onClick = { ready = false; mapState = "loading"; reload++ }) {
                    Text(stringResource(R.string.retry))
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            key(reload) {
                val generation = reload
                AndroidView(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp).clip(MaterialTheme.shapes.large),
                    factory = { viewContext ->
                        WebView(viewContext).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.javaScriptEnabled = true
                            settings.cacheMode = if (online) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_CACHE_ELSE_NETWORK
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.userAgentString = settings.userAgentString + " FocusHydrate/2.1 (MobileSystemProjectTeamB)"
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                    if (generation != reload) return true
                                    val url = request.url
                                    if (!request.isForMainFrame) return true
                                    if (url.scheme == "focushydrate") {
                                        when (url.host) {
                                            "ready" -> {
                                                val saved = prefs.getString(cameraKey, null)?.split(",")
                                                val lat = saved?.getOrNull(0)?.toDoubleOrNull()
                                                val lon = saved?.getOrNull(1)?.toDoubleOrNull()
                                                val zoom = saved?.getOrNull(2)?.toIntOrNull()
                                                if (lat != null && lon != null && validCoordinates(lat, lon) &&
                                                    zoom != null && zoom in 2..19) {
                                                    view.evaluateJavascript("window.restoreCamera($lat,$lon,$zoom)", null)
                                                }
                                                ready = true
                                            }
                                            "camera" -> {
                                                val lat = url.getQueryParameter("lat")?.toDoubleOrNull()
                                                val lon = url.getQueryParameter("lon")?.toDoubleOrNull()
                                                val zoom = url.getQueryParameter("zoom")?.toIntOrNull()
                                                if (lat != null && lon != null && validCoordinates(lat, lon) &&
                                                    zoom != null && zoom in 2..19) {
                                                    prefs.edit().putString(cameraKey, "$lat,$lon,$zoom").apply()
                                                }
                                            }
                                            "loaded" -> mapState = "loaded"
                                            "error" -> mapState = "error"
                                            "add" -> {
                                                val lat = url.getQueryParameter("latitude")?.toDoubleOrNull()
                                                val lon = url.getQueryParameter("longitude")?.toDoubleOrNull()
                                                if (adding && lat != null && lon != null && validCoordinates(lat, lon)) {
                                                    if (!requireInternet()) {
                                                        adding = false
                                                    } else if (hasNearbySpot(spots, lat, lon)) {
                                                        message = resources.getString(R.string.point_too_close)
                                                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                                                    } else {
                                                        message = null
                                                        pointName = ""
                                                        selectedPoint = lat to lon
                                                    }
                                                }
                                            }
                                            "delete" -> {
                                                message = null
                                                spotToDelete = spots.find {
                                                    it.id == url.getQueryParameter("id") && (it.ownerId == profile.id || it.ownerId.isBlank())
                                                }
                                            }
                                            "feedback" -> {
                                                message = null
                                                feedbackSpot = spots.find { it.id == url.getQueryParameter("id") }
                                            }
                                        }
                                        return true
                                    }
                                    if (url.scheme == "https" && url.host == "www.openstreetmap.org") {
                                        runCatching { viewContext.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                                    }
                                    return true
                                }
                            }
                            loadUrl("file:///android_asset/map/index.html")
                        }
                    },
                    update = { view ->
                        view.settings.cacheMode = if (online) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_CACHE_ELSE_NETWORK
                        val points = pointsJson
                        if (ready) {
                            val previous = view.tag as? MapRenderState
                            val state = MapRenderState(points, translations, adding, position)
                            if (previous?.position != position) {
                                val coordinates = position?.let { it.latitude.toString() + "," + it.longitude } ?: ""
                                view.evaluateJavascript("window.showPosition($coordinates)", null)
                            }
                            if (previous?.adding != adding || previous.translations != translations) {
                                view.evaluateJavascript("window.updateControls($adding, $translations)", null)
                            }
                            if (points != null && (previous == null || previous.points != points || previous.translations != translations)) {
                                view.evaluateJavascript("window.updateSpots($points, $translations, ${JSONObject.quote(profile.id)})", null)
                            }
                            view.tag = state
                        }
                    },
                    onRelease = { view -> view.stopLoading(); view.destroy() }
                )
            }
            if (!online) {
                StatusMessage(
                    text = offlineMessage,
                    modifier = Modifier.align(Alignment.TopCenter)
                        .padding(start = 80.dp, top = 12.dp, end = 24.dp)
                        .graphicsLayer {
                            scaleX = offlineBannerScale.value
                            scaleY = offlineBannerScale.value
                        },
                    iconOverride = Icons.Outlined.WifiOff
                )
            } else if (mapState == "loading") {
                Surface(Modifier.align(Alignment.TopCenter).padding(12.dp), shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(stringResource(R.string.map_loading), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (!adding) {
                val interactionSource = remember { MutableInteractionSource() }
                val pressed by interactionSource.collectIsPressedAsState()
                ActionButton(
                    enabled = !online || (loaded && ready),
                    style = if (online) ActionStyle.Primary else ActionStyle.Muted,
                    interactionSource = interactionSource,
                    onClick = {
                        if (!hasInternet()) {
                            online = false
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Reject)
                            offlineTapCount++
                        } else if (loaded && ready) {
                            online = true
                            message = null
                            adding = true
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomEnd)
                        .padding(end = 24.dp, bottom = 40.dp)
                        .scale(if (!online && pressed) 0.94f else 1f)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.add_point))
                }
            }
            if (adding) {
                StatusMessage(
                    text = stringResource(R.string.choose_point),
                    tone = MessageTone.Info,
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp, vertical = 24.dp)
                ) {
                    ActionButton(
                        style = ActionStyle.Secondary,
                        onClick = { adding = false; selectedPoint = null; message = null }
                    ) {
                        Text(stringResource(R.string.cancel))
                    }
                }
            }
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(start = 16.dp, end = 16.dp, bottom = 104.dp)
            ) { data ->
                StatusMessage(data.visuals.message, tone = MessageTone.Success)
            }
        }
    }

    selectedPoint?.let { point ->
        var street by remember(point) { mutableStateOf("") }
        var buildingNumber by remember(point) { mutableStateOf("") }
        var city by remember(point) { mutableStateOf("") }
        val address = remember(street, buildingNumber, city) { SpotAddress(street, buildingNumber, city) }
        val formatted = address.formatted
        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { if (!saving) selectedPoint = null },
            title = { Text(stringResource(R.string.new_point)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(stringResource(R.string.point_body), style = MaterialTheme.typography.bodySmall)
                    (if (online) message else stringResource(R.string.error_offline))?.let { StatusMessage(it) }
                    OutlinedTextField(
                        value = pointName,
                        onValueChange = { if (it.length <= 80) pointName = it },
                        colors = inputColors(),
                        readOnly = saving,
                        label = { Text(stringResource(R.string.point_name)) },
                        singleLine = true
                    )
                    AddressField(street, { street = it }, R.string.spot_street,
                        R.string.street_error, address.streetValid, saving)
                    AddressField(buildingNumber, { buildingNumber = it }, R.string.spot_number,
                        R.string.number_error, address.numberValid, saving)
                    AddressField(city, { city = it }, R.string.spot_city,
                        R.string.city_error, address.cityValid, saving)
                    if (formatted != null) {
                        Text(formatted, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                    Text(
                        java.lang.String.format(java.util.Locale.US, "%.5f, %.5f", point.first, point.second),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            },
            confirmButton = {
                ActionButton(
                    enabled = online && formatted != null && pointName.isNotBlank(),
                    busy = saving,
                    onClick = {
                        if (saving || !requireInternet()) return@ActionButton
                        val spot = WaterSpot(UUID.randomUUID().toString(), pointName.trim(), point.first, point.second, profile.id, formatted ?: return@ActionButton)
                        saving = true
                        scope.launch {
                            val ok = writeToMap { store.addSpot(spot) }
                            saving = false
                            if (ok) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                message = null
                                selectedPoint = null
                                adding = false
                            }
                        }
                    }
                ) { Text(stringResource(if (saving) R.string.saving else R.string.save)) }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, busy = saving, onClick = { selectedPoint = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    spotToDelete?.let { spot ->
        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { if (!saving) spotToDelete = null },
            title = { Text(stringResource(R.string.delete_point)) },
            text = {
                Column {
                    Text(spot.name)
                    (if (online) message else stringResource(R.string.error_offline))?.let { StatusMessage(it) }
                }
            },
            confirmButton = {
                ActionButton(
                    style = ActionStyle.Destructive,
                    enabled = online,
                    busy = saving,
                    onClick = {
                        if (saving || !requireInternet()) return@ActionButton
                        saving = true
                        scope.launch {
                            val ok = writeToMap { store.deleteSpot(spot.id) }
                            saving = false
                            if (ok) {
                                hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                spotToDelete = null
                            }
                        }
                    }
                ) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, busy = saving, onClick = { spotToDelete = null }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    feedbackSpot?.let { spot ->
        FeedbackDialog(
            spot, reports, profile, saving, if (online) message else stringResource(R.string.error_offline), pendingVotes, online,
            onSave = save@{ status, note ->
                if (saving || !requireInternet()) return@save
                saving = true
                val report = SpotFeedback(spot.id, profile.id, profile.username, status, note, System.currentTimeMillis())
                scope.launch {
                    val ok = writeToMap { store.saveFeedback(report) }
                    saving = false
                    if (ok) {
                        hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                        feedbackSpot = null
                        snackbarHostState.showSnackbar(
                            message = resources.getString(R.string.feedback_saved),
                            duration = SnackbarDuration.Short
                        )
                    }
                }
            },
            onVote = { report, vote ->
                val key = report.spotId to report.authorId
                if (key !in pendingVotes && requireInternet()) {
                    pendingVotes = pendingVotes + key
                    scope.launch {
                        try {
                            writeToMap { store.toggleFeedbackVote(report, profile.id, vote) }
                        } finally {
                            pendingVotes = pendingVotes - key
                        }
                    }
                }
            },
            onDelete = delete@{
                if (saving || !requireInternet()) return@delete
                saving = true
                scope.launch {
                    try {
                        if (writeToMap { store.deleteFeedback(spot.id, profile.id) }) {
                            hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                            feedbackSpot = null
                            message = resources.getString(R.string.feedback_deleted)
                        }
                    } finally {
                        saving = false
                    }
                }
            },
            onDismiss = { feedbackSpot = null; message = null }
        )
    }
}

@Composable
private fun AddressField(
    value: String, onChange: (String) -> Unit, label: Int, error: Int, valid: Boolean, readOnly: Boolean
) {
    var visited by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val showError = !valid && (value.isNotEmpty() || (visited && !focused))
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth().onFocusChanged {
            focused = it.isFocused
            if (focused) visited = true
        },
        label = { Text(stringResource(label)) },
        readOnly = readOnly,
        singleLine = true,
        colors = inputColors(),
        isError = showError,
        supportingText = if (showError) {
            { Text(stringResource(if (value.isBlank()) R.string.address_required else error)) }
        } else null
    )
}

@Composable
private fun RatingLabel(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(12.dp).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private fun mapTranslations(resources: android.content.res.Resources, online: Boolean): String = JSONObject().apply {
    put("online", online)
    put("unrated", resources.getString(R.string.unrated))
    put("zoomIn", resources.getString(R.string.zoom_in))
    put("zoomOut", resources.getString(R.string.zoom_out))
    put("language", resources.configuration.locales[0].language)
    put("mapLabel", resources.getString(R.string.map_title))
    put("pointNote", resources.getString(R.string.local_point_note))
    put("pointCount", resources.getString(R.string.point_count))
    put("remove", resources.getString(R.string.delete_point_button))
    put("feedback", resources.getString(R.string.feedback))
    put("WORKING", resources.getString(R.string.feedback_working))
    put("NOT_WORKING", resources.getString(R.string.feedback_broken))
    put("NO_WATER", resources.getString(R.string.feedback_no_water))
    put("WRONG_LOCATION", resources.getString(R.string.feedback_wrong_location))
}.toString()

private data class MapRenderState(
    val points: String?,
    val translations: String,
    val adding: Boolean,
    val position: android.location.Location?
)
