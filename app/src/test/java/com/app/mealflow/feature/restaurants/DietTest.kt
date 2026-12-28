package com.app.mealflow.feature.restaurants

import com.app.mealflow.core.network.MenuItemDietDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The menu's dietary rules: which items the filter keeps, and which items carry something the person cannot eat.
 * Plain JVM tests, no device, because a wrong answer here could hurt someone who is allergic.
 */
class DietTest {

    @Test
    fun `no filter keeps every item and a tag keeps only the items that carry it`() {
        val vegan = listOf("vegetarian", "vegan")
        val vegetarianOnly = listOf("vegetarian")
        val meat = emptyList<String>()

        assertTrue(matchesDietFilter(meat, null))
        assertTrue(matchesDietFilter(vegan, null))

        assertTrue(matchesDietFilter(vegan, "vegan"))
        assertFalse(matchesDietFilter(vegetarianOnly, "vegan"))
        assertFalse(matchesDietFilter(meat, "vegetarian"))
        assertTrue(matchesDietFilter(vegan, "vegetarian"))
    }

    @Test
    fun `an excluded allergen is found on the item whatever its case`() {
        assertEquals(listOf("dairy"), allergenHits(listOf("gluten", "dairy"), listOf("Dairy")))
        assertEquals(listOf("gluten", "dairy", "egg"), allergenHits(listOf("gluten", "dairy", "egg"), listOf("egg", "gluten", "dairy")))
        assertEquals(emptyList<String>(), allergenHits(listOf("gluten"), listOf("nuts")))
        assertEquals(emptyList<String>(), allergenHits(emptyList(), listOf("dairy")))
    }

    @Test
    fun `a filter is offered only when the menu can answer it`() {
        val menu = listOf(
            MenuItemDietDto("foul", listOf("vegetarian", "vegan"), emptyList(), 320),
            MenuItemDietDto("koshary", listOf("vegetarian"), listOf("gluten"), 480),
        )
        assertEquals(listOf("vegetarian", "vegan"), offeredDietTags(menu))

        val allVegetarian = listOf(MenuItemDietDto("koshary", listOf("vegetarian"), listOf("gluten"), 480))
        assertEquals(listOf("vegetarian"), offeredDietTags(allVegetarian))

        assertEquals(emptyList<String>(), offeredDietTags(emptyList()))
    }
}
