package com.app.mealflow

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Numbers and dates go through core/ui/Format.kt, and nowhere else. Formatting a number with the ambient locale
 * turns 320 into ٣٢٠ on an Arabic screen, and formatting one inline is how that happened in the first place.
 * This check fails the build when someone does it again.
 */
class NoRawNumberFormattingTest {

    private val sourceRoot = File("src/main/java/com/app/mealflow")
    private val allowed = setOf("core/ui/Format.kt")

    private val forbidden = listOf(
        Regex("""String\.format\(""") to "String.format (use latin()/money() from core/ui/Format.kt)",
        Regex("""NumberFormat\.get""") to "NumberFormat (use latin()/money())",
        Regex("""%1\$\d*d""") to "%d in a string resource (pass a pre-formatted string instead)",
    )

    @Test
    fun `no screen formats a number itself`() {
        val offenders = mutableListOf<String>()
        sourceRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.forEach { file ->
            val relative = file.relativeTo(sourceRoot).invariantSeparatorsPath
            if (relative in allowed) return@forEach
            val text = file.readText()
            forbidden.forEach { (pattern, why) ->
                text.lines().forEachIndexed { index, line ->
                    if (pattern.containsMatchIn(line) && !line.trimStart().startsWith("//")) {
                        offenders += "$relative:${index + 1} $why"
                    }
                }
            }
        }
        assertTrue("Numbers must be formatted in one place:\n" + offenders.joinToString("\n"), offenders.isEmpty())
    }
}
