package com.app.mealflow.feature.gifts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.app.mealflow.AppContainer
import com.app.mealflow.core.network.GiftMineDto
import com.app.mealflow.core.ui.EmptyView
import com.app.mealflow.core.ui.absoluteImageUrl
import com.app.mealflow.core.ui.formatDay
import com.app.mealflow.core.ui.ScreenScaffold
import com.app.mealflow.core.ui.Spacing
import com.app.mealflow.core.ui.StateContent
import com.app.mealflow.core.ui.bidi
import com.app.mealflow.core.ui.rememberLoader
import com.app.mealflow.core.ui.t
import java.time.LocalDate

/**
 * The gifts the company prepared for this person. It is meant to feel like opening something: the photo of the gift
 * leads, the occasion and the day sit under it, and one glance says whether it has arrived or is still on its way.
 */
@Composable
fun MyGiftsScreen(container: AppContainer, onBack: () -> Unit) {
    ScreenScaffold(title = t("My gifts", "هداياي"), onBack = onBack) { padding ->
        MyGiftsContent(container, Modifier.padding(padding))
    }
}

/** The same list without its own scaffold, so it can live as a tab inside the gifts screen. */
@Composable
fun MyGiftsContent(container: AppContainer, modifier: Modifier = Modifier) {
    val vm = rememberLoader("my-gifts") { container.gifts.mine() }
    run {
        StateContent(vm, modifier) { gifts: List<GiftMineDto> ->
            if (gifts.isEmpty()) {
                GiftEmptyState(Modifier.fillMaxSize().padding(Spacing.lg))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(Spacing.md),
                    verticalArrangement = Arrangement.spacedBy(Spacing.md),
                ) {
                    item {
                        Text(
                            t("A little something from the company", "حاجة صغيرة من الشركة ليك"),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(gifts, key = { it.campaignId.ifBlank { it.itemName } }) { gift -> GiftCard(gift) }
                }
            }
        }
    }
}

@Composable
private fun GiftCard(gift: GiftMineDto) {
    val received = gift.handedOut || gift.status == "RECEIVED" || gift.status == "COMPLETED"
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(Modifier.fillMaxWidth().height(190.dp)) {
            val photo = absoluteImageUrl(gift.imageUrl)
            if (photo != null) {
                coil.compose.SubcomposeAsyncImage(
                    model = photo,
                    contentDescription = gift.itemName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    loading = { GiftPhotoFallback(gift.itemName, pulsing = true) },
                    error = { GiftPhotoFallback(gift.itemName, pulsing = false) },
                )
            } else {
                GiftPhotoFallback(gift.itemName, pulsing = false)
            }
            // the occasion sits on the photo, like a tag on the wrapping
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.92f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(occasionText(gift), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }

        Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    gift.itemName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                if (gift.quantity > 1) {
                    Text(
                        bidi("×" + gift.quantity),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            gift.itemDescription?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    if (received) Icons.Default.CheckCircle else Icons.Default.Schedule,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (received) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                Text(
                    if (received) t("Received, enjoy it", "وصلت، بالهنا والشفا") else t("On its way", "في الطريق إليك"),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (received) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                )
                Text("·", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(dayText(gift), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * What the card shows while the photo is loading, and whenever there is no photo to show. It keeps the shape and the
 * colour of the card instead of a blank block, and it is never taller than the photo it stands in for.
 */
@Composable
private fun GiftPhotoFallback(name: String, pulsing: Boolean) {
    val alpha = if (pulsing) 0.14f else 0.22f
    Box(
        Modifier.fillMaxSize().background(
            Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = alpha),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = alpha + 0.10f),
                )
            )
        ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Default.CardGiftcard,
            contentDescription = name,
            modifier = Modifier.size(56.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
        )
    }
}

@Composable
internal fun GiftEmptyState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(120.dp)
                .clip(RoundedCornerShape(60.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Default.CardGiftcard,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
            )
        }
        Text(
            t("Nothing here yet", "لسه مفيش هدايا"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 18.dp),
        )
        Text(
            t(
                "When the company prepares a gift for an occasion, it lands here with its photo and the day it arrives.",
                "لما الشركة تجهّز هدية لمناسبة، هتلاقيها هنا بصورتها واليوم اللي توصل فيه.",
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, start = 24.dp, end = 24.dp),
        )
    }
}

private val arabicLetters = Regex("[\\u0600-\\u06FF]")

/**
 * The occasion as the reader's language has it. The campaign may carry its own wording, but an Arabic screen never
 * shows an English badge next to an Arabic title, so a label that is not Arabic is replaced by the occasion's name.
 */
@Composable
private fun occasionText(gift: GiftMineDto): String {
    val known = when (gift.occasion) {
        "RAMADAN" -> t("Ramadan", "رمضان")
        "EID" -> t("Eid", "العيد")
        "SHAM_EL_NESSIM" -> t("Sham El-Nessim", "شم النسيم")
        "BIRTHDAY" -> t("Birthday", "عيد ميلاد")
        else -> t("A gift", "هدية")
    }
    val label = gift.occasionLabel?.takeIf { it.isNotBlank() } ?: return known
    val labelIsArabic = arabicLetters.containsMatchIn(label)
    val readerIsArabic = t("en", "ar") == "ar"
    return if (readerIsArabic && !labelIsArabic) known else label
}

/** The delivery day in the reader's language ("4 يناير 2027"), isolated so an Arabic line cannot reorder it. */
private fun dayText(gift: GiftMineDto): String {
    val raw = (gift.handedOutAt?.take(10) ?: gift.deliveryDate).take(10)
    return try {
        formatDay(LocalDate.parse(raw))
    } catch (e: Exception) {
        bidi(raw)
    }
}
