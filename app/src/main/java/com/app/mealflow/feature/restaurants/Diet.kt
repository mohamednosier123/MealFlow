package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.network.MenuItemDietDto

/**
 * The menu's dietary rules, kept out of the screen so they can be checked without a device.
 */

/** Whether an item survives the chosen filter. No filter means everything survives. */
internal fun matchesDietFilter(tags: List<String>, filter: String?): Boolean =
    filter == null || tags.contains(filter)

/** The allergens on this item that the person said they cannot eat. Matched without regard to case. */
internal fun allergenHits(allergens: List<String>, excluded: List<String>): List<String> =
    allergens.filter { allergen -> excluded.any { it.equals(allergen, ignoreCase = true) } }

/**
 * The filters worth showing for this menu: the fixed order, and only tags that at least one item carries,
 * so a chip never filters the whole menu away.
 */
internal fun offeredDietTags(diets: Collection<MenuItemDietDto>): List<String> =
    listOf("vegetarian", "vegan").filter { tag -> diets.any { it.dietaryTags.contains(tag) } }
