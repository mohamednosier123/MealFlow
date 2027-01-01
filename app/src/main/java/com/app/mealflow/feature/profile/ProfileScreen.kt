package com.app.mealflow.feature.profile

import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.app.mealflow.core.ui.notificationCategoryLabel
import com.app.mealflow.core.ui.t

@Composable
fun ProfileScreen(container: AppContainer, session: Session) {
    val vm = rememberLoader("profile") { container.auth.me() }
    val actions = rememberActions()
    val prefsVm = rememberLoader("notification-preferences") { container.notifications.preferences() }
    val foodPrefsVm = rememberLoader("food-preferences") { container.nutrition.preferences() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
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
                            session.roles.sorted().forEach { StatusChip(com.app.mealflow.core.ui.roleLabel(it), MaterialTheme.colorScheme.primary) }
                        }
                    }
                }
                item {
                    SectionCard {
                        Text(stringResource(R.string.language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = current == "en", onClick = { setLanguage("en", ctx) }, label = { Text(stringResource(R.string.language_en)) })
                            FilterChip(selected = current == "ar", onClick = { setLanguage("ar", ctx) }, label = { Text(stringResource(R.string.language_ar)) })
                        }
                    }
                }
                if (!session.isDriver) {
                    item {
                        SectionCard {
                            Text(t("Food & nutrition preferences", "تفضيلات الأكل والتغذية"),style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.SemiBold)
                            StateContent(foodPrefsVm) { pref ->
                                var diets by remember(pref) { mutableStateOf(pref.dietaryTags.map { it.lowercase() }.toSet()) }
                                var allergens by remember(pref) { mutableStateOf(pref.excludedAllergens.map { it.lowercase() }.toSet()) }
                                var target by remember(pref) { mutableStateOf(pref.dailyCalorieTarget?.toString().orEmpty()) }
                                Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
                                    // Fixed choices, because the menu's tags are a fixed vocabulary: free text only ever
                                    // produced typos that matched nothing, so the person thought they were protected.
                                    Text(t("What you eat", "بتاكل إيه"), style=MaterialTheme.typography.labelLarge)
                                    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                        DIET_CHOICES.forEach { choice ->
                                            FilterChip(
                                                selected = choice.tag in diets,
                                                onClick = { diets = if (choice.tag in diets) diets - choice.tag else diets + choice.tag },
                                                label = { Text(t(choice.en, choice.ar)) },
                                            )
                                        }
                                    }
                                    Text(t("What you avoid", "بتتجنب إيه"), style=MaterialTheme.typography.labelLarge)
                                    androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement=Arrangement.spacedBy(8.dp), verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                        ALLERGEN_CHOICES.forEach { choice ->
                                            FilterChip(
                                                selected = choice.tag in allergens,
                                                onClick = { allergens = if (choice.tag in allergens) allergens - choice.tag else allergens + choice.tag },
                                                label = { Text(t(choice.en, choice.ar)) },
                                            )
                                        }
                                    }
                                    com.app.mealflow.core.ui.NumberField(target,{target=it},t("Daily calorie target (optional)", "هدف السعرات اليومي (اختياري)"),decimals=false)
                                    Button(onClick={
                                        actions.run(onSuccess={foodPrefsVm.load()}) {
                                            container.nutrition.updatePreferences(FoodPreferencesRequest(
                                                diets.toList().sorted(),
                                                allergens.toList().sorted(),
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
                                    Text(notificationCategoryLabel(pref.category),style=MaterialTheme.typography.bodyMedium)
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
                        Text(t("Notification token", "رمز الإشعارات"), style = MaterialTheme.typography.titleSmall)
                        Text(
                            pushToken ?: t("Not available yet", "غير متاح بعد"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (pushToken != null) {
                            OutlinedButton(onClick = {
                                val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                clipboard.setPrimaryClip(android.content.ClipData.newPlainText("push token", pushToken))
                                copied = true
                            }) { Text(if (copied) t("Copied", "تم النسخ") else t("Copy the code", "نسخ الرمز")) }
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
private fun setLanguage(tag: String, context: android.content.Context) {
    com.app.mealflow.core.ui.AppLanguage.arabic = tag.startsWith("ar")
    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    context.getSharedPreferences("mealflow", android.content.Context.MODE_PRIVATE)
        .edit().putString("language_tag", tag).apply()
    // the person made a choice: the app keeps it and stops applying the Arabic default
    context.getSharedPreferences("mealflow", android.content.Context.MODE_PRIVATE)
        .edit().putBoolean("language_chosen", true).apply()
}

/** One fixed choice: the tag the menu uses, and what to call it on screen. */
private data class DietChoice(val tag: String, val en: String, val ar: String)

// The same vocabulary the nutrition data uses (vegetarian, vegan, high-fiber; gluten, egg, dairy) plus the common
// allergens a person would look for. Anything not in the data simply never matches, which is honest.
private val DIET_CHOICES = listOf(
    DietChoice("vegetarian", "Vegetarian", "نباتي"),
    DietChoice("vegan", "Vegan", "نباتي صرف"),
    DietChoice("high-fiber", "High fiber", "ألياف عالية"),
    DietChoice("halal", "Halal", "حلال"),
)

private val ALLERGEN_CHOICES = listOf(
    DietChoice("gluten", "Gluten", "جلوتين"),
    DietChoice("dairy", "Dairy", "ألبان"),
    DietChoice("egg", "Egg", "بيض"),
    DietChoice("peanut", "Peanut", "فول سوداني"),
    DietChoice("nuts", "Tree nuts", "مكسرات"),
    DietChoice("sesame", "Sesame", "سمسم"),
    DietChoice("soy", "Soy", "صويا"),
    DietChoice("fish", "Fish", "سمك"),
    DietChoice("shellfish", "Shellfish", "قشريات"),
)
