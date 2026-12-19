package com.example.focushydrate.ui.screens

import com.example.focushydrate.ui.theme.ActionButton
import com.example.focushydrate.ui.theme.ActionStyle
import com.example.focushydrate.ui.theme.StatusMessage
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.focushydrate.R
import com.example.focushydrate.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(accounts: Accounts, language: String, onLanguage: (String) -> Unit, onAuthenticated: (AccountProfile) -> Unit) {
    var registration by rememberSaveable { mutableStateOf(true) }
    var email by rememberSaveable { mutableStateOf("") }
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var issue by remember { mutableStateOf<AccountIssue?>(null) }
    var mismatch by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.WaterDrop, null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleMedium)
        }
        LanguagePicker(language, onLanguage, busy = busy)
        Text(stringResource(if (registration) R.string.create_account else R.string.sign_in), style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(email, { email = it; if (issue in listOf(AccountIssue.EMAIL, AccountIssue.EXISTS)) issue = null }, Modifier.fillMaxWidth(), readOnly = busy,
            shape = MaterialTheme.shapes.medium,
            colors = inputColors(),
            label = { Text(stringResource(R.string.email)) }, singleLine = true,
            isError = issue == AccountIssue.EMAIL || issue == AccountIssue.EXISTS,
            supportingText = issue?.takeIf { it == AccountIssue.EMAIL || it == AccountIssue.EXISTS }?.let {
                { Text(resources.accountMessage(it)) }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
        if (registration) OutlinedTextField(username, { if (it.length <= 30) { username = it; if (issue == AccountIssue.USERNAME) issue = null } }, Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = inputColors(),
            readOnly = busy, label = { Text(stringResource(R.string.username)) }, singleLine = true,
            isError = issue == AccountIssue.USERNAME,
            supportingText = if (issue == AccountIssue.USERNAME) {
                { Text(stringResource(R.string.error_username)) }
            } else null)
        PasswordField(
            password, { password = it; mismatch = false; if (issue == AccountIssue.PASSWORD) issue = null },
            stringResource(R.string.password), readOnly = busy,
            error = if (issue == AccountIssue.PASSWORD) stringResource(R.string.error_password) else null,
            hint = if (registration) stringResource(R.string.error_password) else null
        )
        if (registration) {
            PasswordField(
                confirm, { confirm = it; mismatch = false }, stringResource(R.string.confirm_password), readOnly = busy,
                error = if (mismatch) stringResource(R.string.error_confirm) else null
            )
            Text(stringResource(R.string.cloud_account_note), style = MaterialTheme.typography.bodySmall)
        }
        issue?.takeIf { it == AccountIssue.CREDENTIALS || it == AccountIssue.STORAGE }?.let {
            StatusMessage(resources.accountMessage(it))
        }
        ActionButton(busy = busy, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), onClick = {
            if (busy) return@ActionButton
            issue = null
            mismatch = registration && password != confirm
            if (!mismatch) {
                busy = true
                scope.launch {
                    try {
                        val result = withContext(Dispatchers.IO) {
                            if (registration) accounts.register(email, username, password, false) else accounts.login(email, password)
                        }
                        when (result) {
                            is AccountResult.Success -> result.profile?.let { password = ""; confirm = ""; onAuthenticated(it) }
                            is AccountResult.Failure -> issue = result.issue
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { issue = AccountIssue.STORAGE }
                    finally { busy = false }
                }
            }
        }) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(if (registration) R.string.create_account else R.string.sign_in),
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
                if (busy) CircularProgressIndicator(
                    Modifier.align(Alignment.CenterEnd).size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            }
        }
        ActionButton(style = ActionStyle.Secondary, busy = busy, onClick = { registration = !registration; issue = null; mismatch = false; password = ""; confirm = "" }) {
            Text(stringResource(if (registration) R.string.have_account else R.string.need_account))
        }
    }
}
