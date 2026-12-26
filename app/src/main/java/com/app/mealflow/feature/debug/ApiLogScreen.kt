package com.app.mealflow.feature.debug

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.mealflow.core.network.ApiLog
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.extra
import com.app.mealflow.feature.office.t
import java.text.SimpleDateFormat
import java.util.Locale

/** Every API call this app made, newest first, with its status and time. Tap one for the request and the response. (Debug builds only.) */
@Composable
fun ApiLogScreen(onBack: () -> Unit) {
    val entries by ApiLog.entries.collectAsStateWithLifecycle()
    var onlyFailed by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<ApiLog.Entry?>(null) }
    val context = LocalContext.current
    val clock = remember { SimpleDateFormat("HH:mm:ss", Locale.ENGLISH) }
    val shown = entries.filter { (!onlyFailed || it.failed) && (query.isBlank() || it.path.contains(query.trim(), ignoreCase = true)) }

    fun share(text: String) {
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null))
    }

    ScreenScaffold(title = t("API log", "سجل الـ API"), onBack = onBack, actions = {
        TextButton(onClick = { share(ApiLog.asText()) }, enabled = entries.isNotEmpty()) { Text(t("Share", "مشاركة")) }
        TextButton(onClick = { ApiLog.clear() }, enabled = entries.isNotEmpty()) { Text(t("Clear", "مسح")) }
    }) { padding ->
        Column(Modifier.padding(padding)) {
            Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(t("Server: ", "السيرفر: ") + ApiLog.serverUrl.ifBlank { "—" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(value = query, onValueChange = { query = it }, singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth(), placeholder = { Text(t("Filter by path", "فلتر بالمسار")) })
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    FilterChip(selected = !onlyFailed, onClick = { onlyFailed = false }, label = { Text(t("All (${entries.size})", "الكل (${entries.size})")) })
                    FilterChip(selected = onlyFailed, onClick = { onlyFailed = true }, label = { Text(t("Errors only", "الأخطاء فقط")) })
                }
            }
            if (shown.isEmpty()) EmptyView(t("No calls yet. Use the app and they appear here.", "مفيش طلبات لسه. استخدم التطبيق وهتظهر هنا."))
            else LazyColumn(contentPadding = PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                items(shown, key = { it.id }) { e ->
                    SectionCard(modifier = Modifier.clickable { open = e }) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(e.method + " " + e.path, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f), overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            StatusChip(
                                e.status?.toString() ?: "ERR",
                                when { e.status == null -> MaterialTheme.colorScheme.error; e.status >= 500 -> MaterialTheme.colorScheme.error; e.status >= 400 -> MaterialTheme.extra.warning; else -> MaterialTheme.extra.success },
                            )
                        }
                        Text(clock.format(e.time) + " · " + e.ms + " ms" + (e.error?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }

    open?.let { e ->
        AlertDialog(
            onDismissRequest = { open = null },
            title = { Text(e.method + " " + e.path) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    Text(e.url, style = MaterialTheme.typography.bodySmall)
                    Text("${e.status ?: "NO RESPONSE"} · ${e.ms} ms" + (e.error?.let { "\n$it" } ?: ""), style = MaterialTheme.typography.titleSmall)
                    if (e.request.isNotBlank()) { Text(t("Request", "الطلب"), style = MaterialTheme.typography.labelLarge); Text(e.request, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                    if (e.response.isNotBlank()) { Text(t("Response", "الرد"), style = MaterialTheme.typography.labelLarge); Text(e.response, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace) }
                }
            },
            confirmButton = { TextButton(onClick = { share(ApiLog.asText().split("\n\n").firstOrNull { it.contains(e.url) && it.contains("${e.ms} ms") } ?: e.url) }) { Text(t("Share", "مشاركة")) } },
            dismissButton = { TextButton(onClick = { open = null }) { Text(t("Close", "إغلاق")) } },
        )
    }
}
