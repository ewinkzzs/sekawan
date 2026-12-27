package com.museai.container.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test

class ContrastTest {
    private fun ratio(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }

    @After fun reset() { MuseColors.isDark = false }

    @Test fun textMeetsWcagAaInBothThemes() {
        val failures = mutableListOf<String>()
        for (dark in listOf(false, true)) {
            MuseColors.isDark = dark
            val c = MuseColors
            val surfaces = mapOf("canvas" to c.CanvasBg, "surface" to c.SurfaceWhite, "soft" to c.SurfaceSoft)
            val texts = mapOf("primary" to c.TextPrimary, "secondary" to c.TextSecondary, "muted" to c.TextMuted)
            val pairs = surfaces.flatMap { (sn, s) -> texts.map { (tn, t) -> Triple("$tn/$sn", t, s) } } + listOf(
                Triple("onAccent", c.InkOnAccent, c.Accent),
                Triple("onDanger", c.InkOnDanger, c.StatusDanger),
                Triple("accentText/soft", c.AccentText, c.AccentSoft),
                Triple("primary/accentSoft", c.TextPrimary, c.AccentSoft),
                Triple("secondary/accentSoft", c.TextSecondary, c.AccentSoft),
                Triple("warnText/warnBg", c.StatusWarnText, c.StatusWarnBg),
                Triple("warnText/soft", c.StatusWarnText, c.SurfaceSoft),
                Triple("warn/surface", c.StatusWarn, c.SurfaceWhite),
                Triple("danger/surface", c.StatusDanger, c.SurfaceWhite),
                Triple("danger/soft", c.StatusDanger, c.SurfaceSoft),
                Triple("bubbleMeta", c.UserBubbleMeta, c.UserBubble),
                Triple("onBubble", Color.White, c.UserBubble),
                Triple("onHero", c.OnHero, c.Hero),
                Triple("onHeroSoft", c.OnHeroSoft, c.Hero),
                Triple("danger/accentSoft", c.StatusDanger, c.AccentSoft),
                Triple("warnText/surface", c.StatusWarnText, c.SurfaceWhite),
                Triple("secondary/segment", c.TextSecondary, if (dark) c.SurfaceWhite else c.SurfaceMuted),
                Triple("primary/officeFloor", c.TextPrimary, if (dark) Color(0xFF1B1E23) else Color(0xFFEFE7DB)),
                Triple("secondary/officeFloor", c.TextSecondary, if (dark) Color(0xFF1B1E23) else Color(0xFFEFE7DB))
            ) + AccentPreset.entries.map { Triple("white/${it.label}", Color.White, it.color) }
            pairs.forEach { (name, fg, bg) ->
                val r = ratio(fg, bg)
                if (r < 4.5f) failures += "$name dark=$dark %.2f".format(r)
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }
}
