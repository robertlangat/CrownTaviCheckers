package com.crowntave.checkers.core

import com.crowntave.checkers.core.view.PerspectiveCamera
import com.crowntave.checkers.core.view.Themes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GuideThemeViewTest {

    @Test fun everyGuideExampleMatchesTheEngine() {
        for (e in RulesGuide.examples) {
            val got = MoveGenerator.legalMoves(e.position()).map { it.notation(e.spec) }.toSet()
            assertEquals("${e.spec.shortName}: ${e.title}", e.expectedMoves, got)
        }
    }

    @Test fun guideCoversAllTwelveVariantsWithSourcesAndExamples() {
        assertEquals(VariantId.values().toSet(), RulesGuide.guides.map { it.variant }.toSet())
        for (g in RulesGuide.guides) {
            assertTrue(g.spec.shortName, g.sources.isNotEmpty())
            assertTrue(g.spec.shortName, g.examples.isNotEmpty())
            assertTrue(g.spec.shortName, g.sections.size >= 5)
        }
        // Damii and Drafts must flag what is unresolved rather than guess silently.
        assertTrue(Variants.GHANAIAN.unresolvedNotes.isNotEmpty())
        assertTrue(Variants.NIGERIAN.unresolvedNotes.isNotEmpty())
    }

    @Test fun guideSearch() {
        val hits = RulesGuide.guides.filter { it.matches("flying king") }.map { it.variant }
        assertTrue(VariantId.RUSSIAN in hits)
        assertTrue(VariantId.AMERICAN !in RulesGuide.guides.filter { it.matches("huffing") }.map { it.variant })
        assertTrue(RulesGuide.guide(VariantId.GHANAIAN).matches("single piece"))
        assertEquals(12, RulesGuide.guides.count { it.matches("") })
    }

    @Test fun sevenThemesKeepPiecesAndMarkersDistinguishable() {
        assertEquals(listOf("White", "Dark", "Light", "Grey", "Gold", "Art", "Black"), Themes.all.map { it.name })
        val report = StringBuilder()
        for (t in Themes.all) {
            fun best(fill: Long, rim: Long, bg: Long) = maxOf(Themes.contrast(fill, bg), Themes.contrast(rim, bg))
            val lp = best(t.lightPiece, t.lightPieceRim, t.squareDark)
            val dp = best(t.darkPiece, t.darkPieceRim, t.squareDark)
            val between = Themes.contrast(t.lightPiece, t.darkPiece)
            val dest = Themes.contrast(t.destination, t.squareDark)
            val last = Themes.contrast(t.lastMove, t.squareDark)
            val sel = Themes.contrast(t.selected, t.squareDark)
            val req = Themes.contrast(t.required, t.squareDark)
            report.append(String.format("%-6s light %.1f dark %.1f between %.1f dest %.1f last %.1f sel %.1f req %.1f\n", t.name, lp, dp, between, dest, last, sel, req))
            for ((label, value) in listOf("light piece" to lp, "dark piece" to dp, "pieces" to between, "destination" to dest, "last move" to last, "selected" to sel, "required" to req)) {
                assertTrue("${t.name} $label contrast $value", value >= 3.0)
            }
        }
        println(report)
    }

    @Test fun perspectiveRoundTripAndTouchMapping() {
        for (n in listOf(8, 10)) for ((w, h) in listOf(1920f to 1080f, 1080f to 700f, 800f to 480f)) {
            val cam = PerspectiveCamera(n, w, h)
            for (u in listOf(0.1f, 2.5f, n - 0.2f)) for (v in listOf(0.1f, n / 2f, n - 0.3f)) {
                val p = cam.project(u, v)
                val back = cam.unproject(p.x, p.y)
                assertNotNull(back)
                assertTrue(abs(back!!.x - u) < 1e-2f && abs(back.y - v) < 1e-2f)
                assertTrue(p.x in 0f..w && p.y in 0f..h)
            }
            // A tap on the centre of every square selects that square.
            for (r in 0 until n) for (c in 0 until n) {
                val p = cam.project(c + 0.5f, r + 0.5f)
                assertEquals(c to r, cam.cellAt(p.x, p.y, 0.25f) { _, _ -> false })
                // Tapping the top of a piece standing there also selects it.
                val top = cam.project(c + 0.5f, r + 0.5f, 0.25f)
                assertEquals(c to r, cam.cellAt(top.x, top.y, 0.25f) { cc, rr -> cc == c && rr == r })
            }
            // Far squares are drawn smaller than near squares.
            assertTrue(cam.depthScale(n.toFloat()) < cam.depthScale(0f))
        }
    }
}
