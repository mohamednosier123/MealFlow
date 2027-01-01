package com.app.mealflow.feature.auth

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.app.mealflow.R
import kotlinx.coroutines.flow.first
import com.app.mealflow.core.network.userMessage
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.t

/** The account the backend seeds for demos. Public on purpose: it only exists in the demo data. */
private const val DEMO_EMAIL = "employee@demo.local"
private const val DEMO_PASSWORD = "ChangeMe-123!"

/**
 * Whether this build is the one handed to someone to try: the server box and the one-tap accounts are on, and the
 * customer build has neither. The test build is produced with -PtestBuild=true; a debug build counts too, because that
 * is a developer's own build and never the one that ships.
 */
private val testing: Boolean = com.app.mealflow.BuildConfig.TEST_BUILD || com.app.mealflow.BuildConfig.DEBUG

@Composable
fun LoginScreen(container: com.app.mealflow.AppContainer) {
    val auth = container.auth
    // The demo employee account, already typed in so the app can be tried with one tap. Both fields stay editable, and the
    // server field below still accepts any other address.
    var email by rememberSaveable { mutableStateOf(if (testing) DEMO_EMAIL else "") }
    var password by rememberSaveable { mutableStateOf(if (testing) DEMO_PASSWORD else "") }
    var loading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val actions = rememberActions()
    // In a test build the address is the first thing that has to be right, so it is open instead of hidden behind a link.
    var showServer by rememberSaveable { mutableStateOf(testing) }
    var showForgot by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var resetEmail by rememberSaveable { mutableStateOf("") }
    var resetToken by rememberSaveable { mutableStateOf("") }
    var resetPassword by rememberSaveable { mutableStateOf("") }
    // The address the build ships with is already in the box, so nobody has to type it to get in. It stays editable:
    // typing another address and saving still switches the app to it.
    var server by rememberSaveable { mutableStateOf(com.app.mealflow.BuildConfig.API_BASE_URL) }
    val serverSaved = stringResource(R.string.server_saved)
    // The server this install is talking to right now: the saved one if there is one, otherwise the build's default.
    var currentServer by rememberSaveable { mutableStateOf(com.app.mealflow.BuildConfig.API_BASE_URL) }
    var serverError by rememberSaveable { mutableStateOf<String?>(null) }
    val sessionExpired by container.sessionStore.expired.collectAsStateWithLifecycle()
    androidx.compose.runtime.LaunchedEffect(Unit) {
        currentServer = container.sessionStore.serverUrl.first().orEmpty().ifBlank { com.app.mealflow.BuildConfig.API_BASE_URL }
        // Keep the field showing the address actually in use unless the person has typed something of their own.
        if (server.isBlank()) server = currentServer
    }

    /**
     * Signing in as one of the demo people with one tap. It goes through the same login call as the form, so what the
     * person is testing is the real sign-in, not a shortcut around it.
     */
    fun signInAs(account: DemoAccount) {
        if (loading) return
        email = account.email
        password = account.password
        error = null
        loading = true
        actions.run(onSuccess = { loading = false }) {
            try {
                auth.login(account.email, account.password)
            } catch (e: Exception) {
                loading = false
                error = e.userMessage(context)
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }

    fun submit() {
        if (loading || email.isBlank() || password.isBlank()) return
        loading = true
        error = null
        actions.run(onSuccess = { loading = false }) {
            try {
                auth.login(email, password)
            } catch (e: Exception) {
                loading = false
                error = e.userMessage(context)
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.sign_in_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (sessionExpired) {
            Spacer(Modifier.height(12.dp))
            Text(
                t("Your session ended. Sign in again to continue.", "الجلسة انتهت. سجّل الدخول تاني تكمل."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
        Spacer(Modifier.height(32.dp))

        if (testing) {
            // One tap signs in: the point of this screen is to move between roles quickly, not to type a password ten times.
            DemoAccountsStrip(onPick = { account -> signInAs(account) })
            Spacer(Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = email, onValueChange = { email = it; error = null }, label = { Text(stringResource(R.string.email)) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = password, onValueChange = { password = it; error = null }, label = { Text(stringResource(R.string.password)) },
            singleLine = true, visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 12.dp)) }
        Spacer(Modifier.height(24.dp))
        Button(onClick = ::submit, enabled = !loading && email.isNotBlank() && password.isNotBlank(), modifier = Modifier.fillMaxWidth().height(52.dp)) {
            if (loading) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) else Text(stringResource(R.string.sign_in))
        }
        androidx.compose.material3.TextButton(onClick = { resetEmail=email; showForgot=true }) { Text(t("Forgot password?", "نسيت كلمة السر؟")) }
        androidx.compose.material3.TextButton(onClick = { showReset=true }) { Text(t("I have a reset code", "معايا كود إعادة التعيين")) }

        // For testing from a phone: choose which backend to talk to without building the app again.
        if (testing) androidx.compose.material3.TextButton(onClick = { showServer = !showServer }, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.server_address))
        }
        if (showServer) {
            Text(stringResource(R.string.server_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            val serverField = androidx.compose.runtime.remember { BringIntoViewRequester() }
            val fieldScope = androidx.compose.runtime.rememberCoroutineScope()
            OutlinedTextField(
                value = server, onValueChange = { server = it.trim(); serverError = null }, label = { Text(stringResource(R.string.server_address)) }, singleLine = true,
                isError = serverError != null,
                placeholder = { Text(currentServer) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                // The keyboard opens over the field on a short screen, so the form scrolls it up when it takes focus.
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                    .bringIntoViewRequester(serverField)
                    .onFocusChanged { if (it.isFocused) fieldScope.launch { serverField.bringIntoView() } },
            )
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val typed = server.trim()
                    // An empty field means "use the address the app was built with"; anything else has to look like a URL.
                    val bad = typed.isNotEmpty() && (typed.contains(" ") || !Regex("^https?://[A-Za-z0-9._-]+(:[0-9]+)?(/.*)?$").matches(typed))
                    if (bad) {
                        serverError = context.getString(R.string.err_server_invalid)
                    } else {
                    val clean = typed.let { s ->
                        if (s.isEmpty()) ""
                        else if (!s.startsWith("http://") && !s.startsWith("https://")) {
                            if (s.startsWith("10.") || s.startsWith("192.168.") || s.startsWith("172.") || s.startsWith("localhost") || s.contains(":")) "http://$s" else "https://$s"
                        } else s
                    }
                    actions.run(onSuccess = { server = clean; android.widget.Toast.makeText(context, serverSaved, android.widget.Toast.LENGTH_SHORT).show() }) {
                        container.sessionStore.setServerUrl(clean)
                    }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text(stringResource(R.string.save)) }
            serverError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            if (server.isBlank()) Text(stringResource(R.string.server_default, currentServer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (showForgot) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest={showForgot=false},
            title={Text(t("Reset password", "إعادة تعيين كلمة السر"))},
            text={OutlinedTextField(value=resetEmail,onValueChange={resetEmail=it},label={Text(t("Account email", "إيميل الحساب"))},singleLine=true)},
            confirmButton={androidx.compose.material3.TextButton(enabled=resetEmail.contains("@"),onClick={
                actions.run(onSuccess={
                    showForgot=false
                    android.widget.Toast.makeText(context,"If the account exists, reset instructions will be sent.",android.widget.Toast.LENGTH_LONG).show()
                }) { auth.forgotPassword(resetEmail) }
            }){Text(t("Send reset email", "ابعت إيميل إعادة التعيين"))}},
            dismissButton={androidx.compose.material3.TextButton(onClick={showForgot=false}){Text(t("Cancel", "إلغاء"))}}
        )
    }
    if (showReset) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest={showReset=false},
            title={Text(t("Choose a new password", "اختار كلمة سر جديدة"))},
            text={
                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value=resetToken,onValueChange={resetToken=it},label={Text(t("Reset code", "كود إعادة التعيين"))})
                    OutlinedTextField(value=resetPassword,onValueChange={resetPassword=it},label={Text(t("New password", "كلمة السر الجديدة"))},visualTransformation=PasswordVisualTransformation())
                }
            },
            confirmButton={androidx.compose.material3.TextButton(enabled=resetToken.isNotBlank()&&resetPassword.length>=10,onClick={
                actions.run(onSuccess={
                    showReset=false; resetToken="";resetPassword=""
                    android.widget.Toast.makeText(context,"Password reset. Please sign in.",android.widget.Toast.LENGTH_LONG).show()
                }) { auth.resetPassword(resetToken,resetPassword) }
            }){Text(t("Update password", "حدّث كلمة السر"))}},
            dismissButton={androidx.compose.material3.TextButton(onClick={showReset=false}){Text(t("Cancel", "إلغاء"))}}
        )
    }
}

/**
 * The demo people of a test build, on one line above the sign-in fields: the role first, the name under it. Tapping one
 * fills the email and the password. The badge sits next to the heading, so the whole strip reads as one block and can
 * never be mistaken for part of the customer build.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun DemoAccountsStrip(onPick: (DemoAccount) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.demo_accounts_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            com.app.mealflow.core.ui.SoftPill(stringResource(R.string.demo_build_badge), MaterialTheme.colorScheme.error)
        }
        // Wrapped, not scrolled: a row of chips that runs off the edge hides the last role behind a gesture nobody is
        // told about, and a chip cut in half reads as a broken screen on the very first thing a person sees.
        androidx.compose.foundation.layout.FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DEMO_ACCOUNTS.forEach { account ->
                androidx.compose.material3.Surface(
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    onClick = { onPick(account) },
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t(account.roleEn, account.roleAr), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
                        Text(t(account.nameEn, account.nameAr), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
