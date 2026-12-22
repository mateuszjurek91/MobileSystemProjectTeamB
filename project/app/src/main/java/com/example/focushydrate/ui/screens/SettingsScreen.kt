package com.example.focushydrate.ui.screens

import com.example.focushydrate.ui.theme.ActionButton
import com.example.focushydrate.ui.theme.ActionStyle
import com.example.focushydrate.ui.theme.MessageTone
import com.example.focushydrate.ui.theme.StatusMessage
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.focushydrate.R
import com.example.focushydrate.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(
    goal: Int,
    profile: AccountProfile,
    accounts: Accounts,
    language: String,
    onLanguage: (String) -> Unit,
    onProfile: (AccountProfile?) -> Unit,
    onDelete: (String) -> AccountResult,
    onResetData: () -> Unit,
    dataBusy: Boolean = false,
    onUnitChange: (VolumeUnit) -> Unit = {},
    onGoalChange: (Int) -> Unit = {}
) {
    val unit = LocalVolume.current
    var editing by remember { mutableStateOf<String?>(null) }
    var value by remember { mutableStateOf("") }
    var currentPassword by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }
    var confirmReset by remember { mutableStateOf(false) }
    var showGoalDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current

    val operationPending = busy || dataBusy

    fun edit(field: String) {
        editing = field
        value = when (field) {
            "username" -> profile.username
            "email" -> profile.email
            else -> ""
        }
        currentPassword = ""
        confirm = ""
        error = null
        notice = null
    }

    fun perform(action: () -> AccountResult) {
        if (operationPending) return
        busy = true
        error = null
        notice = null
        scope.launch {
            try {
                when (val result = withContext(Dispatchers.IO) { action() }) {
                    is AccountResult.Success -> {
                        editing = null
                        value = ""
                        currentPassword = ""
                        confirm = ""
                        notice = result.pendingEmail?.let { resources.getString(R.string.email_verification_sent, it) }
                            ?: resources.getString(R.string.profile_saved)
                        onProfile(result.profile)
                    }
                    is AccountResult.Failure -> error = resources.accountMessage(result.issue)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = resources.getString(R.string.error_storage)
            } finally {
                busy = false
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(stringResource(R.string.nav_settings), style = MaterialTheme.typography.titleLarge)
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.large)
                .clickable(enabled = !busy && !dataBusy) { showGoalDialog = true }
        ) {
            ListItem(
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0f)),
                headlineContent = {
                    Text(
                        text = stringResource(R.string.daily_goal),
                        fontWeight = FontWeight.SemiBold
                    )
                },
                supportingContent = { Text(stringResource(R.string.goal_tap_to_edit)) },
                trailingContent = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = unit.format(goal),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            )
        }
        Text(stringResource(R.string.volume_units), style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VolumeUnit.entries.forEach { option ->
                com.example.focushydrate.ui.theme.ChoiceChip(
                    selected = unit == option, enabled = !operationPending,
                    onClick = { onUnitChange(option) }, label = { Text(option.label) }
                )
            }
        }
        ReminderSettings(profile.id, blocked = operationPending)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium)
        LanguagePicker(language, onLanguage, busy = operationPending)
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(stringResource(R.string.account), style = MaterialTheme.typography.titleMedium)
        EditableAccountRow(
            label = stringResource(R.string.username),
            value = profile.username,
            action = stringResource(R.string.change_username),
            enabled = !busy && !dataBusy,
            onClick = { edit("username") }
        )
        EditableAccountRow(
            label = stringResource(R.string.email),
            value = profile.email,
            action = stringResource(R.string.change_email),
            enabled = !busy && !dataBusy,
            onClick = { edit("email") }
        )
        ActionButton(style = ActionStyle.Secondary, busy = operationPending, modifier = Modifier.fillMaxWidth(), onClick = { edit("password") }) {
            Text(stringResource(R.string.change_password))
        }
        Text(stringResource(R.string.cloud_account_note), style = MaterialTheme.typography.bodySmall)
        notice?.let { StatusMessage(it, tone = MessageTone.Success) }
        if (editing == null) error?.let { StatusMessage(it) }
        ActionButton(
            style = ActionStyle.Secondary,
            onClick = { perform { accounts.logout() } },
            busy = operationPending,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.sign_out))
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        ActionButton(
            style = ActionStyle.Secondary,
            onClick = { confirmReset = true },
            busy = operationPending,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.reset_today))
        }
        ActionButton(
            style = ActionStyle.Destructive,
            onClick = { edit("delete") },
            busy = operationPending,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(stringResource(R.string.delete_account))
        }
    }

    if (showGoalDialog) {
        var selectedGoal by remember(goal) { mutableIntStateOf(goal) }
        var showCalculator by remember { mutableStateOf(false) }
        var weight by remember { mutableStateOf("") }
        var height by remember { mutableStateOf("") }
        var activity by remember { mutableStateOf(ActivityLevel.MEDIUM) }

        fun recalculateIfValid(wText: String, hText: String, act: ActivityLevel) {
            val w = wText.toIntOrNull()
            val h = hText.toIntOrNull()
            if (w != null && h != null && w in 35..200 && h in 120..230) {
                selectedGoal = calculateWaterGoal(w, h, act)
            }
        }

        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { showGoalDialog = false },
            title = { Text(stringResource(R.string.daily_goal)) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ActionButton(
                            style = ActionStyle.Tonal,
                            modifier = Modifier.heightIn(min = 44.dp),
                            onClick = { selectedGoal = (selectedGoal - 250).coerceAtLeast(1000) }
                        ) { Text("-" + unit.number(250), fontWeight = FontWeight.Bold) }
                        Text(
                            text = unit.format(selectedGoal),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        ActionButton(
                            style = ActionStyle.Tonal,
                            modifier = Modifier.heightIn(min = 44.dp),
                            onClick = { selectedGoal = (selectedGoal + 250).coerceAtMost(5000) }
                        ) { Text("+" + unit.number(250), fontWeight = FontWeight.Bold) }
                    }
                    if (!showCalculator) {
                        ActionButton(
                            onClick = { showCalculator = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Calculate,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.goal_show_calculator),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        ActionButton(
                            style = ActionStyle.Secondary,
                            onClick = { showCalculator = false },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Calculate,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.goal_hide_calculator),
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = Icons.Outlined.KeyboardArrowUp,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    if (showCalculator) {
                        OutlinedTextField(
                            value = weight,
                            onValueChange = {
                                weight = it.filter(Char::isDigit).take(3)
                                recalculateIfValid(weight, height, activity)
                            },
                            colors = inputColors(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.goal_weight_kg)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = height,
                            onValueChange = {
                                height = it.filter(Char::isDigit).take(3)
                                recalculateIfValid(weight, height, activity)
                            },
                            colors = inputColors(),
                            singleLine = true,
                            label = { Text(stringResource(R.string.goal_height_cm)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = stringResource(R.string.goal_activity),
                            style = MaterialTheme.typography.labelLarge
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActivityLevel.entries.forEach { level ->
                                val labelRes = when (level) {
                                    ActivityLevel.LOW -> R.string.activity_low
                                    ActivityLevel.MEDIUM -> R.string.activity_medium
                                    ActivityLevel.HIGH -> R.string.activity_high
                                }
                                val descRes = when (level) {
                                    ActivityLevel.LOW -> R.string.activity_low_desc
                                    ActivityLevel.MEDIUM -> R.string.activity_medium_desc
                                    ActivityLevel.HIGH -> R.string.activity_high_desc
                                }
                                val isSelected = activity == level
                                val shortDesc = stringResource(descRes)
                                    .substringAfter(": ")
                                    .replaceFirstChar { it.uppercase() }

                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .selectable(
                                            selected = isSelected,
                                            role = Role.RadioButton,
                                            onClick = {
                                                activity = level
                                                recalculateIfValid(weight, height, activity)
                                            }
                                        )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = null
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = stringResource(labelRes),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = shortDesc,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider()
                        var expanded by remember { mutableStateOf(false) }
                        ActionButton(style = ActionStyle.Secondary, onClick = { expanded = !expanded }) {
                            Text(stringResource(R.string.research_title))
                            Text(if (expanded) "  −" else "  +")
                        }
                        if (expanded) Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(R.string.research_summary),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val efsaUrl = stringResource(R.string.research_efsa_url)
                            Text(
                                text = stringResource(R.string.research_efsa_label),
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { runCatching { uriHandler.openUri(efsaUrl) } }
                                    .padding(vertical = 2.dp)
                            )
                            val namUrl = stringResource(R.string.research_nam_url)
                            Text(
                                text = stringResource(R.string.research_nam_label),
                                style = MaterialTheme.typography.bodySmall.copy(textDecoration = TextDecoration.Underline),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clickable { runCatching { uriHandler.openUri(namUrl) } }
                                    .padding(vertical = 2.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                ActionButton(onClick = {
                    onGoalChange(selectedGoal)
                    showGoalDialog = false
                }) { Text(stringResource(R.string.save)) }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, onClick = { showGoalDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (confirmReset) {
        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = { confirmReset = false },
            title = { Text(stringResource(R.string.reset_title)) },
            text = { Text(stringResource(R.string.reset_body, unit.label)) },
            confirmButton = {
                ActionButton(style = ActionStyle.Destructive, onClick = { onResetData(); confirmReset = false }) {
                    Text(stringResource(R.string.reset))
                }
            },
            dismissButton = {
                ActionButton(style = ActionStyle.Secondary, onClick = { confirmReset = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    editing?.let { field ->
        AlertDialog(
            shape = MaterialTheme.shapes.large,
            onDismissRequest = {
                if (!operationPending) {
                    editing = null
                    currentPassword = ""
                    value = ""
                    confirm = ""
                }
            },
            title = {
                Text(
                    stringResource(
                        when (field) {
                            "username" -> R.string.change_username
                            "email" -> R.string.change_email
                            "password" -> R.string.change_password
                            else -> R.string.delete_account
                        }
                    )
                )
            },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (field == "delete") Text(stringResource(R.string.delete_account_body))
                    if (field == "username" || field == "email") {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { value = it },
                            colors = inputColors(),
                            readOnly = operationPending,
                            singleLine = true,
                            label = {
                                Text(
                                    stringResource(
                                        if (field == "email") R.string.email else R.string.username
                                    )
                                )
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (field == "email") KeyboardType.Email else KeyboardType.Text
                            )
                        )
                    }
                    if (field != "username") {
                        PasswordField(
                            currentPassword,
                            { currentPassword = it },
                            stringResource(R.string.current_password),
                            readOnly = operationPending
                        )
                    }
                    if (field == "password") {
                        PasswordField(value, { value = it }, stringResource(R.string.new_password), readOnly = operationPending)
                        PasswordField(confirm, { confirm = it }, stringResource(R.string.confirm_password), readOnly = operationPending)
                    }
                    error?.let { StatusMessage(it) }
                }
            },
            confirmButton = {
                ActionButton(
                    style = if (field == "delete") ActionStyle.Destructive else ActionStyle.Primary,
                    busy = operationPending,
                    onClick = {
                        if (field == "password" && value != confirm) {
                            error = resources.getString(R.string.error_confirm)
                        } else {
                            perform {
                                when (field) {
                                    "username" -> accounts.update(profile.id, username = value)
                                    "email" -> accounts.update(profile.id, email = value, currentPassword = currentPassword)
                                    "password" -> accounts.update(profile.id, newPassword = value, currentPassword = currentPassword)
                                    else -> onDelete(currentPassword)
                                }
                            }
                        }
                    }
                ) { Text(stringResource(if (field == "delete") R.string.delete else R.string.save)) }
            },
            dismissButton = {
                ActionButton(
                    style = ActionStyle.Secondary,
                    busy = operationPending,
                    onClick = {
                        editing = null
                        currentPassword = ""
                        value = ""
                        confirm = ""
                    }
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}


@Composable
private fun EditableAccountRow(
    label: String,
    value: String,
    action: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    ListItem(
        modifier = Modifier.clip(MaterialTheme.shapes.large)
            .clickable(enabled = enabled, onClickLabel = action, onClick = onClick),
        headlineContent = { Text(label) },
        supportingContent = { Text(value) },
        trailingContent = {
            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
        }
    )
}
