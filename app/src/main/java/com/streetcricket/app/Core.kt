package com.streetcricket.app

/** One-time opening statistics typed in from the notebook; never editable afterwards. */
data class Opening(
    val m: Int = 0, val inns: Int = 0, val outs: Int = 0, val runs: Int = 0, val balls: Int = 0, val hs: Int = 0,
    val f: Int = 0, val x: Int = 0, val wk: Int = 0, val bruns: Int = 0, val bw: Int = 0, val br: Int = 0
)
data class Player(val id: String, var name: String, var common: Boolean = false, var op: Opening? = null)
class Team(val id: String, var name: String, val ids: MutableList<String> = mutableListOf())

/** k: "r" run, "wd" wide, "w" wicket, "sw" change batter, "mv" reorder yet-to-bat player */
data class Ev(
    val k: String, val r: Int = 0, val b: String = "", val t: String = "",
    val f: String = "", val p: String = "", val d: Int = 0
)

class Match(
    val id: String, val date: Long, var overs: Int, var maxW: Int,
    val tn: MutableList<String>, val teams: MutableList<MutableList<String>>,
    val commons: MutableList<String>, val first: Int,
    val lineup: MutableList<MutableList<String>>
) {
    var inn = 0
    val ev: MutableList<MutableList<Ev>> = mutableListOf(mutableListOf(), mutableListOf())
    var bowler = ""
    var status = "live"
}

val DT = linkedMapOf("catch" to "Catch", "bowled" to "Bowled", "hit" to "Hit Wicket", "oog" to "Out of Ground")

fun bt(first: Int, n: Int) = (first + n) % 2
fun bt(m: Match, n: Int) = bt(m.first, n)
fun ovs(l: Int) = "${l / 6}.${l % 6}"

class Out(val t: String, val b: String, val f: String)
class Bat(val id: String) {
    var runs = 0; var balls = 0; var fours = 0; var sixes = 0
    var out: Out? = null
}
class Chip(val lab: String, val c: String)
class LogRow(val k: Int, val o: String, val bat: String, val bn: String, val lab: String, val c: String,
          val t: String = "", val sw: Boolean = false)
class Inn(
    val P: List<Bat>, val i: Int, val legal: Int, val runs: Int, val w: Int, val ex: Int, val done: Boolean,
    val over: List<Chip>, val log: List<LogRow>, val bw: Map<String, Int>, val br: Map<String, Int>,
    val bb: Map<String, Int>, val tg: Int, val mw: Int, val lim: Int
)

/** Replays the ball events of one innings. One-end batting: the batter at index i faces every ball. */
fun calc(m: Match, n: Int, nm: (String) -> String): Inn {
    val P = m.lineup[n].map { Bat(it) }.toMutableList()
    val mw = minOf(m.maxW, P.size)
    val tg = if (n == 1) calc(m, 0, nm).runs + 1 else 0
    val lim = m.overs * 6
    var i = 0; var legal = 0; var runs = 0; var w = 0; var ex = 0
    var over = mutableListOf<Chip>()
    val log = mutableListOf<LogRow>()
    val bw = HashMap<String, Int>(); val br = HashMap<String, Int>(); val bb = HashMap<String, Int>()
    fun fin() = legal >= lim || w >= mw || i >= P.size || (n == 1 && runs >= tg)
    val ev = m.ev[n]
    for (k in ev.indices) {
        if (fin()) break
        val e = ev[k]
        if (e.k == "sw") {
            val q = (i + 1 until P.size).firstOrNull { P[it].id == e.p }
            if (q != null) {
                val t = P[i]; P[i] = P[q]; P[q] = t
                log.add(LogRow(k, ovs(legal), nm(P[i].id), "", "⇄", "", sw = true))
            }
            continue
        }
        if (e.k == "mv") {
            val q = (i + 1 until P.size).firstOrNull { P[it].id == e.p }
            if (q != null) {
                val t = q + e.d
                if (t > i && t < P.size) { val x = P[q]; P[q] = P[t]; P[t] = x }
            }
            continue
        }
        val b = P[i]
        val bn = nm(e.b)
        val o = (legal / 6).toString() + "." + (legal % 6 + 1)
        when (e.k) {
            "wd" -> {
                runs++; ex++
                br[e.b] = (br[e.b] ?: 0) + 1
                log.add(LogRow(k, o, nm(b.id), bn, "Wd", "wd")); over.add(Chip("Wd", "wd"))
            }
            "r" -> {
                b.runs += e.r; b.balls++
                if (e.r == 4) b.fours++
                if (e.r == 6) b.sixes++
                runs += e.r; legal++
                br[e.b] = (br[e.b] ?: 0) + e.r
                bb[e.b] = (bb[e.b] ?: 0) + 1
                val c = if (e.r >= 4) "f" else ""
                log.add(LogRow(k, o, nm(b.id), bn, e.r.toString(), c)); over.add(Chip(e.r.toString(), c))
            }
            else -> {
                b.balls++; legal++
                b.out = Out(e.t, e.b, e.f)
                bb[e.b] = (bb[e.b] ?: 0) + 1
                bw[e.b] = (bw[e.b] ?: 0) + 1
                w++; i++
                log.add(LogRow(k, o, nm(b.id), bn, "W", "w", e.t)); over.add(Chip("W", "w"))
            }
        }
        if (e.k != "wd" && legal % 6 == 0) over = mutableListOf()
    }
    return Inn(P, i, legal, runs, w, ex, fin(), over, log, bw, br, bb, tg, mw, lim)
}

fun dis(o: Out, nm: (String) -> String): String = when (o.t) {
    "catch" -> "c " + (if (o.f.isEmpty()) "—" else nm(o.f)) + " b " + nm(o.b)
    "bowled" -> "b " + nm(o.b)
    "hit" -> "hit wicket b " + nm(o.b)
    else -> "out of ground b " + nm(o.b)
}

fun result(m: Match, nm: (String) -> String): String {
    val a = calc(m, 0, nm); val b = calc(m, 1, nm)
    val t0 = m.tn[bt(m, 0)]; val t1 = m.tn[bt(m, 1)]
    return if (b.runs > a.runs) {
        val l = b.mw - b.w
        "$t1 won by $l wicket" + (if (l == 1) "" else "s")
    } else if (a.runs > b.runs) "$t0 won by ${a.runs - b.runs} runs" else "Match tied"
}

fun margin(m: Match, nm: (String) -> String): String = result(m, nm)

/* ---------- statistics ---------- */
class HistRow(val date: Long, val title: String, val runs: Int, val balls: Int, val out: String, val wk: Int, val br: Int)
class PStat(val id: String) {
    var m = 0; var inns = 0; var outs = 0; var runs = 0; var balls = 0; var fours = 0; var sixes = 0
    var hs = 0; var wk = 0; var bruns = 0; var bballs = 0; var bestW = -1; var bestR = 0
    val hist = mutableListOf<HistRow>()
}

fun hasBalls(m: Match) = m.ev[0].isNotEmpty() || m.ev[1].isNotEmpty()

fun careerStats(ms: List<Match>, nm: (String) -> String, ops: Map<String, Opening> = emptyMap()): Map<String, PStat> {
    val out = HashMap<String, PStat>()
    for ((id, q) in ops) {
        val s = out.getOrPut(id) { PStat(id) }
        s.m += q.m; s.inns += q.inns; s.outs += q.outs; s.runs += q.runs; s.balls += q.balls
        s.fours += q.f; s.sixes += q.x; s.hs = maxOf(s.hs, q.hs); s.wk += q.wk; s.bruns += q.bruns
        if (q.bw > 0) { s.bestW = q.bw; s.bestR = q.br }
        s.hist.add(HistRow(0L, "Opening stats (notebook)", q.runs, q.balls, "", q.wk, q.bruns))
    }
    for (m in ms.sortedBy { it.date }) {
        if (!hasBalls(m)) continue
        val innsL = listOf(calc(m, 0, nm), calc(m, 1, nm))
        for (id in (m.lineup[0] + m.lineup[1]).toSet()) {
            val s = out.getOrPut(id) { PStat(id) }
            s.m++
            var r = 0; var b = 0; var wk = 0; var br = 0; var o = ""
            // A common player plays for both sides: only the best batting innings and the best bowling innings count.
            val isC = id in m.commons
            class Rec(val p: Bat?, val w: Int, val x: Int, val bl: Int)
            val recs = innsL.map { inn -> Rec(inn.P.firstOrNull { it.id == id }, inn.bw[id] ?: 0, inn.br[id] ?: 0, inn.bb[id] ?: 0) }
            val batted = recs.filter { val q = it.p; q != null && (q.balls > 0 || q.out != null) }
            val bowled = recs.filter { it.bl > 0 || it.w > 0 }
            val useB = if (isC) listOfNotNull(batted.maxByOrNull { it.p!!.runs }) else recs.filter { it.p != null }
            val useW = if (isC) listOfNotNull(bowled.sortedWith(compareByDescending<Rec> { it.w }.thenBy { it.x }).firstOrNull()) else recs
            for (rc in useB) {
                val p = rc.p!!
                val po = p.out
                if (p.balls > 0 || po != null) { s.inns++; if (p.runs > s.hs) s.hs = p.runs }
                if (po != null) { s.outs++; o = dis(po, nm) }
                s.runs += p.runs; s.balls += p.balls; s.fours += p.fours; s.sixes += p.sixes
                r += p.runs; b += p.balls
            }
            for (rc in useW) {
                s.wk += rc.w; s.bruns += rc.x; s.bballs += rc.bl; wk += rc.w; br += rc.x
                if (rc.bl > 0 || rc.w > 0) {
                    if (rc.w > s.bestW || (rc.w == s.bestW && rc.x < s.bestR)) { s.bestW = rc.w; s.bestR = rc.x }
                }
            }
            s.hist.add(HistRow(m.date, m.tn[0] + " vs " + m.tn[1], r, b, o, wk, br))
        }
    }
    return out
}

class Agg {
    var matches = 0; var runs = 0; var wk = 0; var wides = 0; var fours = 0; var sixes = 0
    var hsR = 0; var hsN = "—"; var bw = -1; var bR = 0; var bN = "—"
}

fun agg(ms: List<Match>, nm: (String) -> String): Agg {
    val a = Agg()
    for (m in ms) {
        if (!hasBalls(m)) continue
        a.matches++
        for (n in 0..1) {
            val i = calc(m, n, nm)
            a.runs += i.runs; a.wk += i.w; a.wides += i.ex
            for (p in i.P) {
                a.fours += p.fours; a.sixes += p.sixes
                if (p.runs > a.hsR) { a.hsR = p.runs; a.hsN = nm(p.id) }
            }
            for ((id, w) in i.bw) {
                val r = i.br[id] ?: 0
                if (w > a.bw || (w == a.bw && r < a.bR)) { a.bw = w; a.bR = r; a.bN = nm(id) }
            }
        }
    }
    return a
}

/* ---------- leaderboards & overall totals ---------- */
class RankRow(val rank: Int, val s: PStat)

private fun ranked(sorted: List<PStat>, same: (PStat, PStat) -> Boolean): List<RankRow> {
    val out = ArrayList<RankRow>(sorted.size)
    for ((i, s) in sorted.withIndex()) out.add(RankRow(if (i > 0 && same(sorted[i - 1], s)) out[i - 1].rank else i + 1, s))
    return out
}

/** All players ranked by total career runs (opening notebook runs + every recorded match). Equal runs share a rank. */
fun battingBoard(ids: List<String>, cs: Map<String, PStat>, nm: (String) -> String): List<RankRow> =
    ranked(
        ids.map { cs[it] ?: PStat(it) }
            .sortedWith(compareByDescending<PStat> { it.runs }.thenBy { nm(it.id).lowercase() })
    ) { a, b -> a.runs == b.runs }

private fun hasBowled(s: PStat) = s.bballs > 0 || s.wk > 0 || s.bruns > 0

/** All players ranked by total wickets; ties broken by fewer runs conceded (players who never bowled come last). */
fun bowlingBoard(ids: List<String>, cs: Map<String, PStat>, nm: (String) -> String): List<RankRow> =
    ranked(
        ids.map { cs[it] ?: PStat(it) }
            .sortedWith(
                compareByDescending<PStat> { it.wk }
                    .thenByDescending { hasBowled(it) }
                    .thenBy { it.bruns }
                    .thenBy { nm(it.id).lowercase() }
            )
    ) { a, b -> a.wk == b.wk && hasBowled(a) == hasBowled(b) && a.bruns == b.bruns }

/**
 * Overall totals built from the per-player career records, so a common player is never counted twice
 * and the tiles always agree with the leaderboards. Wides and match count come from the scorecards
 * (plus the legacy one-time overall totals, if they were entered in an earlier version).
 */
fun overallAgg(ms: List<Match>, nm: (String) -> String, ops: Map<String, Opening>, gop: Pair<Int, Int>?): Agg {
    val a = agg(ms, nm)
    val r = Agg()
    r.matches = a.matches + (gop?.first ?: 0)
    r.wides = a.wides + (gop?.second ?: 0)
    for (s in careerStats(ms, nm, ops).values) {
        r.runs += s.runs; r.wk += s.wk; r.fours += s.fours; r.sixes += s.sixes
        if (s.hs > r.hsR) { r.hsR = s.hs; r.hsN = nm(s.id) }
        if (s.bestW > 0 && (s.bestW > r.bw || (s.bestW == r.bw && s.bestR < r.bR))) { r.bw = s.bestW; r.bR = s.bestR; r.bN = nm(s.id) }
    }
    return r
}
