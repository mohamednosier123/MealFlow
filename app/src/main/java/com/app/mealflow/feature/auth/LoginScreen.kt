package com.app.mealflow.feature.auth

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

@Composable
fun LoginScreen(container: com.app.mealflow.AppContainer) {
    val auth = container.auth
    // The demo employee account, already typed in so the app can be tried with one tap. Both fields stay editable, and the
    // server field below still accepts any other address.
    var email by rememberSaveable { mutableStateOf(DEMO_EMAIL) }
    var password by rememberSaveable { mutableStateOf(DEMO_PASSWORD) }
    var loading by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val actions = rememberActions()
    var showServer by rememberSaveable { mutableStateOf(false) }
    var showForgot by rememberSaveable { mutableStateOf(false) }
    var showReset by rememberSaveable { mutableStateOf(false) }
    var resetEmail by rememberSaveable { mutableStateOf("") }
    var resetToken by rememberSaveable { mutableStateOf("") }
    var resetPassword by rememberSaveable { mutableStateOf("") }
    var server by rememberSaveable { mutableStateOf("") }
    val serverSaved = stringResource(R.string.server_saved)
    androidx.compose.runtime.LaunchedEffect(Unit) { server = container.sessionStore.serverUrl.first().orEmpty()
        // Show the address the app was built with, so the field is never blank and can still be changed.
        if (server.isBlank()) server = com.app.mealflow.BuildConfig.API_BASE_URL }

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
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        Text(stringResource(R.string.sign_in_subtitle), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(32.dp))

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
        androidx.compose.material3.TextButton(onClick = { showServer = !showServer }, modifier = Modifier.padding(top = 8.dp)) {
            Text(stringResource(R.string.server_address))
        }
        if (showServer) {
            Text(stringResource(R.string.server_help), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = server, onValueChange = { server = it.trim() }, label = { Text(stringResource(R.string.server_address)) }, singleLine = true,
                placeholder = { Text("https://my-server.example.com") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri), modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
            androidx.compose.material3.OutlinedButton(
                onClick = {
                    val clean = server.trim().let { s ->
                        if (s.isEmpty()) ""
                        else if (!s.startsWith("http://") && !s.startsWith("https://")) {
                            if (s.startsWith("10.") || s.startsWith("192.168.") || s.startsWith("172.") || s.startsWith("localhost") || s.contains(":")) "http://$s" else "https://$s"
                        } else s
                    }
                    actions.run(onSuccess = { server = clean; android.widget.Toast.makeText(context, serverSaved, android.widget.Toast.LENGTH_SHORT).show() }) {
                        container.sessionStore.setServerUrl(clean)
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            ) { Text(stringResource(R.string.save)) }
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
