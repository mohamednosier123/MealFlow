package com.app.mealflow.core.ui

import androidx.compose.foundation.background
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.text.KeyboardOptions
import com.app.mealflow.R
import com.app.mealflow.core.network.MoneyDto
import com.app.mealflow.core.network.userMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Any amount as money reads on a phone: two decimals, Latin digits, and the currency in the reader's language. */
@Composable
fun egp(amount: String?): String {
    val raw = amount?.trim().orEmpty()
    if (raw.isEmpty()) return "-"
    return com.app.mealflow.core.ui.money(raw) + " " + stringResource(R.string.currency_egp)
}

/** "74.00 EGP" or its Arabic form. The amount comes from the server as text and is shown as is. */
@Composable
fun MoneyDto?.label(): String = if (this == null) "-" else "${com.app.mealflow.core.ui.money(amount)} ${stringResource(R.string.currency_egp)}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    val scroll = androidx.compose.material3.TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(Modifier.background(MaterialTheme.colorScheme.background)) {
            TopAppBar(
                scrollBehavior = scroll,
                colors = androidx.compose.material3.TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                    navigationIconContentColor = MaterialTheme.colorScheme.onSurface,
                    actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                title = { Text(title, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back)) }
                    }
                },
                actions = { actions() },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
        },
        bottomBar = bottomBar,
        // The scaffold's padding (under the top bar, above the bottom bar) is applied here once for every screen. Screens receive zero padding,
        // so a screen that forgot to use it no longer slides under the bar, and one that used it is not padded twice.
        content = { padding -> Box(Modifier.fillMaxSize().padding(padding)) { content(PaddingValues(0.dp)) } },
    )
}

/** Renders loading, error (with retry) or the content of a LoadViewModel. */
@Composable
fun <T> StateContent(vm: LoadViewModel<T>, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    when (val s = state) {
        UiState.Loading -> SkeletonList(3, modifier)
        is UiState.Error -> ErrorView(s.error.userMessage(LocalContext.current), onRetry = vm::load, modifier = modifier, network = s.error.isNetworkProblem())
        is UiState.Success -> content(s.data)
    }
}

/**
 * Set at the root to the action that drops the stored session and returns to the login screen. A screen that cannot
 * reach the server shows it, so a wrong address is never a dead end: the person can always get back to the field.
 */
val LocalSessionEscape = androidx.compose.runtime.staticCompositionLocalOf<(() -> Unit)?> { null }

/**
 * True only when the phone really could not reach the server. A 500 or a 503 is the server answering, and telling
 * somebody "your connection dropped" then sends them to fix the wrong thing.
 */
fun Throwable.isNetworkProblem(): Boolean {
    var cause: Throwable? = this
    while (cause != null) {
        if (cause is java.io.IOException) return true
        cause = cause.cause
    }
    return false
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier, network: Boolean = false) {
    val escape = LocalSessionEscape.current
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        StatePanel(
            icon = Icons.Default.CloudOff,
            title = message,
            // The connection line belongs under a connection problem only: everywhere else it is a guess printed as fact.
            body = if (network) stringResource(R.string.state_error_body) else null,
            actionText = stringResource(R.string.retry),
            onAction = onRetry,
            tone = MaterialTheme.colorScheme.error,
        )
        if (escape != null) {
            androidx.compose.material3.TextButton(onClick = escape, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.err_logout_change_server)) }
        }
    }
}

@Composable
fun EmptyView(message: String, modifier: Modifier = Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector = Icons.Outlined.Inbox) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        StatePanel(icon = icon, title = message)
    }
}

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(Dimens.cardBorder, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) { Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) { content() } }
}

/** A rounded progress bar in the theme's colours. */
@Composable
fun SoftProgress(progress: Float, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.primary) {
    androidx.compose.material3.LinearProgressIndicator(
        progress = { progress.coerceIn(0f, 1f) },
        modifier = modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
        color = color, trackColor = MaterialTheme.colorScheme.surfaceVariant,
    )
}

/** A number with a small caption under it; several sit side by side in a row. */
@Composable
fun Stat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = MaterialTheme.colorScheme.onSurface, labelLines: Int = 1) {
    Column(modifier) {
        // minLines keeps the values of side-by-side stats on one line even when one caption needs two
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = labelLines, minLines = labelLines)
        Text(value, style = MaterialTheme.typography.titleMedium, color = valueColor, maxLines = 1)
    }
}

/** The main card of a screen: tinted with the brand colour so it reads as the first thing to look at. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) { Column(Modifier.padding(Spacing.md + Spacing.xxs), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() } }
}

/** One entry of a list (a dish, a cart line): a bordered card with the text on the start side and the control on the end side. */
@Composable
fun ItemCard(modifier: Modifier = Modifier, content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(Dimens.cardBorder, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = Spacing.md, vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

/** A round "+" while the quantity is zero, then a compact "- 2 +" pill. The same control in the menu, the cart and shared orders. */
@Composable
fun QuantityStepper(quantity: Int, onAdd: () -> Unit, onRemove: () -> Unit, modifier: Modifier = Modifier, canAdd: Boolean = true, canRemove: Boolean = true) {
    if (quantity <= 0) {
        androidx.compose.material3.FilledIconButton(onClick = onAdd, enabled = canAdd, modifier = modifier.size(Dimens.minTouch - Spacing.xxs)) {
            Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add))
        }
    } else {
        Surface(modifier, shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onRemove, enabled = canRemove, modifier = Modifier.size(Dimens.minTouch - Spacing.xxs)) {
                    Icon(Icons.Filled.Remove, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(quantity.toString(), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(horizontal = Spacing.xxs))
                IconButton(onClick = onAdd, enabled = canAdd, modifier = Modifier.size(Dimens.minTouch - Spacing.xxs)) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

/** A small coloured label for a status such as DRAFT or PAID. */
@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) = StatusChip(text, color, modifier)

@Composable
fun LabeledRow(label: String, value: String, emphasized: Boolean = false, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (emphasized) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = if (emphasized) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            fontWeight = if (emphasized) FontWeight.Bold else FontWeight.Medium)
    }
}

/** A status label: a soft tint of [color] behind text mixed toward the normal text colour so it stays readable in light and dark. */
@Composable
fun StatusChip(text: String, color: Color, modifier: Modifier = Modifier) {
    val textColor = androidx.compose.ui.graphics.lerp(color, MaterialTheme.colorScheme.onSurface, 0.45f)
    Surface(modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.16f)) {
        Text(text, Modifier.padding(horizontal = Spacing.sm, vertical = Spacing.xxs), style = MaterialTheme.typography.labelMedium, color = textColor, maxLines = 1, softWrap = false)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = Spacing.lg, bottom = Spacing.xs), style = MaterialTheme.typography.titleMedium)
}

@Composable fun Divider() = HorizontalDivider(Modifier.padding(vertical = Spacing.xs), color = MaterialTheme.colorScheme.outlineVariant)

@Composable
fun FormField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboard: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    placeholder: String? = null,
) {
    // A number field reads its digits the way the screen's language writes them, while the value it holds stays Latin
    // so every parse below it keeps working. One place, so no field can print Latin digits next to an Arabic price.
    val numeric = keyboard == KeyboardType.Decimal || keyboard == KeyboardType.Number
    OutlinedTextField(
        value = if (numeric) numberText(value) else value,
        onValueChange = { typed -> if (numeric) onChange(toLatinDigits(typed)) else onChange(typed) },
        label = { Text(label) }, singleLine = singleLine, shape = MaterialTheme.shapes.small,
        placeholder = placeholder?.let { { Text(it) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), modifier = modifier.fillMaxWidth(),
    )
}

/**
 * A number field for the screens that build their own text field instead of using [FormField]: it shows the digits the
 * screen writes and hands back Latin digits only, so a price, a quantity or a capacity is always parseable.
 */
@Composable
fun NumberField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    decimals: Boolean = true,
) {
    OutlinedTextField(
        value = numberText(value),
        onValueChange = { typed ->
            val latin = toLatinDigits(typed)
            onChange(latin.filter { c -> c.isDigit() || (decimals && c == '.') })
        },
        label = { Text(label) }, singleLine = true, shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimals) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun FormColumn(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
}

/** Runs a suspend action (create, update, cancel ...) and shows a failure as a short message in the user's language. */
class Actions(private val context: android.content.Context, private val scope: CoroutineScope) {
    fun run(onSuccess: () -> Unit = {}, block: suspend () -> Unit) {
        scope.launch {
            try {
                block()
                onSuccess()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Toast.makeText(context, e.userMessage(context), Toast.LENGTH_LONG).show()
            }
        }
    }

    /**
     * The same call, but the failure comes back to the caller instead of a toast. A dialog uses this: it keeps its
     * buttons quiet until the server answers, and a refusal is written inside the dialog where the person is looking.
     */
    suspend fun attempt(block: suspend () -> Unit): String? =
        try {
            block()
            null
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            e.userMessage(context)
        }
}

@Composable
fun rememberActions(): Actions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope) { Actions(context, scope) }
}

/**
 * One snackbar for the whole app. Screens ask for a message and the app shows it, in the app's own styling, instead of
 * each screen raising a system toast that ignores the theme, the language and the edge-to-edge layout.
 */
val LocalSnackbar = androidx.compose.runtime.staticCompositionLocalOf<((String, String?, (() -> Unit)?) -> Unit)?> { null }

@Composable
fun rememberSnackbarHost(): androidx.compose.material3.SnackbarHostState =
    remember { androidx.compose.material3.SnackbarHostState() }

/** Puts the snackbar host above the content and lets every screen reach it through [toastOf]. */
@Composable
fun SnackbarProvider(hostState: androidx.compose.material3.SnackbarHostState, content: @Composable () -> Unit) {
    val scope = rememberCoroutineScope()
    val show: (String, String?, (() -> Unit)?) -> Unit = remember(hostState, scope) {
        { text, action, onAction ->
            scope.launch {
                hostState.currentSnackbarData?.dismiss()
                val result = hostState.showSnackbar(
                    message = text,
                    actionLabel = action,
                    withDismissAction = action == null,
                    duration = androidx.compose.material3.SnackbarDuration.Short,
                )
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) onAction?.invoke()
            }
        }
    }
    androidx.compose.runtime.CompositionLocalProvider(LocalSnackbar provides show) {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
            content()
            androidx.compose.material3.SnackbarHost(
                hostState,
                modifier = androidx.compose.ui.Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = 80.dp),
            )
        }
    }
}

/** A message for the person, in the app's own snackbar. Falls back to a system toast only where no provider is present. */
@Composable
fun toastOf(): (String) -> Unit {
    val snackbar = LocalSnackbar.current
    val context = LocalContext.current
    return remember(snackbar, context) {
        { text: String ->
            if (snackbar != null) snackbar(text, null, null) else Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }
}

@Composable
fun SmallSpacer() = Spacer(Modifier.size(8.dp))

/**
 * Words one line of the subsidy explanation in the app's language. The server sends the policy and the money; the
 * sentence, the word order and the digits are ours. A policy name the company typed is shown exactly as entered.
 */
@Composable
fun subsidyNoteText(n: com.app.mealflow.core.network.SubsidyNoteDto): String {
    val amount = n.amount.label()
    // The company writes the policy in its own language; Arabic app, Arabic wording when the server has it.
    val policy = t(n.policyName.orEmpty(), n.policyNameAr?.takeIf { it.isNotBlank() } ?: n.policyName.orEmpty())
    return when (n.kind) {
        "LIMIT_CAP" -> stringResource(R.string.subsidy_note_limit, amount)
        "DELIVERY_FEE_PERCENTAGE" -> stringResource(R.string.subsidy_note_delivery, policy, percent(n.value), amount)
        "FIXED_AMOUNT" -> stringResource(R.string.subsidy_note_fixed, policy, money(n.value?.toString() ?: ""), amount)
        else -> stringResource(R.string.subsidy_note_percent, policy, percent(n.value), amount)
    }
}

/** A policy percentage the way it should read: 20, not 20.0000. */
private fun percent(v: Double?): String = if (v == null) "" else money(v.toString()).removeSuffix(".00")
