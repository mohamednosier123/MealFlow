package com.app.mealflow.feature.profile

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.app.mealflow.AppContainer
import com.app.mealflow.R
import com.app.mealflow.core.network.Session
import com.app.mealflow.core.network.FoodPreferencesRequest
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.SectionCard
import com.app.mealflow.core.ui.SectionTitle
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.StatusChip
import com.app.mealflow.core.ui.rememberActions
import com.app.mealflow.core.ui.rememberLoader
import java.util.Locale
import com.app.mealflow.core.ui.t

@Composable
fun ProfileScreen(container: AppContainer, session: Session) {
    val vm = rememberLoader("profile") { container.auth.me() }
    val actions = rememberActions()
    val prefsVm = rememberLoader("notification-preferences") { container.notifications.preferences() }
    val foodPrefsVm = rememberLoader("food-preferences") { container.nutrition.preferences() }
    val current = AppCompatDelegate.getApplicationLocales().toLanguageTags().ifBlank { Locale.getDefault().language }.take(2)

    ScreenScaffold(title = stringResource(R.string.profile_title)) { padding ->
        StateContent(vm, Modifier.padding(padding)) { me ->
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    SectionCard {
                        Text(me?.fullName ?: "-", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(me?.email.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SectionTitle(stringResource(R.string.roles_label))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            session.roles.sorted().forEach { StatusChip(it.lowercase().replace('_', ' '), MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
                item {
                    SectionCard {
                        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = current == "en", onClick = { setLanguage("en") }, label = { Text(stringResource(R.string.language_en)) })
                            FilterChip(selected = current == "ar", onClick = { setLanguage("ar") }, label = { Text(stringResource(R.string.language_ar)) })
                        }
                    }
                }
                if (!session.isDriver) {
                    item {
                        SectionCard {
                            Text(t("Food & nutrition preferences", "تفضيلات الأكل والتغذية"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                            StateContent(foodPrefsVm) { pref ->
                                var diets by remember(pref) { mutableStateOf(pref.dietaryTags.joinToString(", ")) }
                                var allergens by remember(pref) { mutableStateOf(pref.excludedAllergens.joinToString(", ")) }
                                var target by remember(pref) { mutableStateOf(pref.dailyCalorieTarget?.toString().orEmpty()) }
                                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(diets,{diets=it},label={Text(t("Dietary tags (e.g. vegetarian, halal)", "وسوم الأكل (نباتي، حلال)"))},modifier=Modifier.fillMaxWidth())
                                    OutlinedTextField(allergens,{allergens=it},label={Text(t("Avoid allergens (e.g. peanuts, dairy)", "تجنّب (مكسرات، ألبان)"))},modifier=Modifier.fillMaxWidth())
                                    OutlinedTextField(target,{target=it.filter(Char::isDigit)},label={Text(t("Daily calorie target (optional)", "هدف السعرات اليومي (اختياري)"))},modifier=Modifier.fillMaxWidth())
                                    Button(onClick={
                                        actions.run(onSuccess={foodPrefsVm.load()}) {
                                            container.nutrition.updatePreferences(FoodPreferencesRequest(
                                                diets.split(",").map{it.trim().lowercase()}.filter{it.isNotBlank()},
                                                allergens.split(",").map{it.trim().lowercase()}.filter{it.isNotBlank()},
                                                target.toIntOrNull()
                                            ))
                                        }
                                    },modifier=Modifier.fillMaxWidth()){Text(t("Save food preferences", "احفظ التفضيلات"))}
                                }
                            }
                        }
                    }
                    item {
                        SectionCard {
                            Text(t("Notification preferences", "تفضيلات الإشعارات"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                            StateContent(prefsVm) { preferences ->
                                preferences.forEach { pref ->
                                    var push by remember(pref.category) { mutableStateOf(pref.pushEnabled) }
                                    var inApp by remember(pref.category) { mutableStateOf(pref.inAppEnabled) }
                                    Text(pref.category.lowercase().replace('_',' '),style=MaterialTheme.typography.bodyMedium)
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                        Text(t("Push", "إشعارات الموبايل"))
                                        Switch(checked=push,onCheckedChange={enabled ->
                                            push=enabled
                                            actions.run(onSuccess={prefsVm.load()}) {
                                                container.notifications.updatePreference(pref.copy(pushEnabled=enabled,inAppEnabled=inApp))
                                            }
                                        })
                                    }
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                        Text(t("In-app", "داخل التطبيق"))
                                        Switch(checked=inApp,onCheckedChange={enabled ->
                                            inApp=enabled
                                            actions.run(onSuccess={prefsVm.load()}) {
                                                container.notifications.updatePreference(pref.copy(pushEnabled=push,inAppEnabled=enabled))
                                            }
                                        })
                                    }
                                }
                            }
                        }
                    }
                }
                // The Firebase token, visible so it can be copied out of the phone and used to send a test notification
                // from a server that the phone cannot reach. Nothing else in the app needs it, so it stays in debug builds.
                if (com.app.mealflow.BuildConfig.DEBUG) item {
                    var pushToken by remember { mutableStateOf<String?>(null) }
                    var copied by remember { mutableStateOf(false) }
                    val context = androidx.compose.ui.platform.LocalContext.current
                    androidx.compose.runtime.LaunchedEffect(Unit) {
                        runCatching {
                            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                                .addOnCompleteListener { task -> if (task.isSuccessful) pushToken = task.result }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        Text("رمز الإشعارات", style = MaterialTheme.typography.titleSmall)
                        Text(
                            pushToken ?: "غير متاح بعد",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pushToken != null) {
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("push token", pushToken))
                                copied = true
                            }) { Text(if (copied) "تم النسخ" else "نسخ الرمز") }
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { actions.run { container.auth.logout() } }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.sign_out)) }
                }
            }
        }
    }
}

/** Switches the whole app between English (LTR) and Arabic (RTL); Android recreates the screen. */
private fun setLanguage(tag: String) {
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
}
