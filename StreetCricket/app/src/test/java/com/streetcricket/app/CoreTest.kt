package com.streetcricket.app

import org.junit.Assert.assertEquals
import org.junit.Test

class CoreTest {
    private val names = mapOf("a" to "Asha", "b" to "Bala", "c" to "Charan", "d" to "Dev", "x" to "Xavi")
    private val nm: (String) -> String = { names[it] ?: "?" }

    /** x is a common player: batting 3 in innings 1 and 6 in innings 2; bowling 0 wkts, then 2 wkts for 9. */
    private fun match(): Match {
        val m = Match(
            "m1", 1_000L, 6, 3, mutableListOf("A", "B"),
            mutableListOf(mutableListOf("a", "b"), mutableListOf("c", "d")),
            mutableListOf("x"), 0,
            mutableListOf(mutableListOf("a", "b", "x"), mutableListOf("c", "d", "x"))
        )
        m.ev[0].addAll(listOf(
            Ev("r", 6, "c"), Ev("w", b = "c", t = "bowled"),
            Ev("r", 2, "d"), Ev("w", b = "d", t = "bowled"),
            Ev("r", 3, "c"), Ev("w", b = "d", t = "bowled")
        ))
        m.ev[1].addAll(listOf(
            Ev("r", 4, "x"), Ev("w", b = "x", t = "bowled"),
            Ev("r", 5, "x"), Ev("w", b = "x", t = "bowled"),
            Ev("r", 6, "a")
        ))
        m.inn = 1; m.status = "done"
        return m
    }

    @Test fun commonPlayerCountsOnlyBestInnings() {
        val x = careerStats(listOf(match()), nm)["x"]!!
        assertEquals(1, x.m)
        assertEquals(6, x.runs)      // best of 3 and 6, not 9
        assertEquals(1, x.inns)
        assertEquals(2, x.wk)
        assertEquals(9, x.bruns)
    }

    @Test fun openingTotalIsKeptAndMatchRunsAreAdded() {
        val cs = careerStats(listOf(match()), nm, mapOf("a" to Opening(m = 20, inns = 18, runs = 405)))
        assertEquals(405 + 6, cs["a"]!!.runs)
        assertEquals(21, cs["a"]!!.m)
    }

    @Test fun battingLeaderboardRanksByTotalRuns() {
        val cs = careerStats(listOf(match()), nm, mapOf("a" to Opening(runs = 405)))
        val rows = battingBoard(listOf("a", "b", "c", "d", "x", "e"), cs, nm)
        assertEquals(listOf("a", "x", "d", "c", "b", "e"), rows.map { it.s.id })
        assertEquals(listOf(1, 2, 3, 4, 5, 6), rows.map { it.rank })
    }

    @Test fun bowlingLeaderboardRanksByWicketsThenRuns() {
        val cs = careerStats(listOf(match()), nm)
        val rows = bowlingBoard(listOf("a", "b", "c", "d", "x"), cs, nm)
        assertEquals(listOf("d", "x", "c", "a", "b"), rows.map { it.s.id })
    }

    @Test fun overallTotalsMatchLeaderboardSum() {
        val a = overallAgg(listOf(match()), nm, emptyMap(), null)
        assertEquals(23, a.runs)     // 6+2+4+5+6, common player not double counted
        assertEquals(5, a.wk)        // c1 + d2 + x2
    }
}
