package com.streetcricket.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

private fun JSONArray.strs(): List<String> = (0 until length()).map { getString(it) }
fun uid(): String = UUID.randomUUID().toString().take(8)
fun isToday(ms: Long): Boolean =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate() == LocalDate.now()

/**
 * All data lives in one JSON file in the app's private storage (filesDir/cricket.json).
 * It is rewritten after every change, so it survives closing / restarting the app.
 */
class Store(ctx: Context) {
    val players = mutableListOf<Player>()
    val teams = mutableListOf<Team>()          // the 2 "current" teams
    val commons = mutableListOf<String>()      // current common players (ids)
    val matches = mutableListOf<Match>()
    var gop: Pair<Int, Int>? = null            // one-time overall opening totals: matches, wides
    var tick by mutableIntStateOf(0)
    private val file = File(ctx.filesDir, "cricket.json")
    val nmf: (String) -> String = { name(it) }

    init { load() }

    fun name(id: String): String = players.firstOrNull { it.id == id }?.name ?: "?"
    fun player(id: String): Player? = players.firstOrNull { it.id == id }
    fun commit() { save(); tick++ }
    fun ops(): Map<String, Opening> = players.filter { it.op != null }.associate { it.id to it.op!! }
    fun setOpening(id: String, q: Opening) { val p = player(id) ?: return; if (p.op != null) return; p.op = q; commit() }
    fun setGop(m: Int, wd: Int) { if (gop == null) { gop = Pair(m, wd); commit() } }
    fun withOpening(a: Agg): Agg {
        for (p in players) {
            val q = p.op ?: continue
            a.runs += q.runs; a.wk += q.wk; a.fours += q.f; a.sixes += q.x
            if (q.hs > a.hsR) { a.hsR = q.hs; a.hsN = p.name }
            if (q.bw > 0 && (q.bw > a.bw || (q.bw == a.bw && q.br < a.bR))) { a.bw = q.bw; a.bR = q.br; a.bN = p.name }
        }
        val g = gop
        if (g != null) { a.matches += g.first; a.wides += g.second }
        return a
    }

    /* ---------- player database ---------- */
    fun addPlayer(n: String, common: Boolean): Player {
        val t = n.trim()
        val e = players.firstOrNull { it.name.equals(t, true) }
        if (e != null) { if (common) e.common = true; commit(); return e }
        val p = Player(uid(), t, common)
        players.add(p); commit(); return p
    }
    fun used(id: String) = teams.any { id in it.ids } || id in commons || matches.any { m -> m.lineup.any { id in it } }
    fun deletePlayer(id: String) { if (!used(id)) { players.removeAll { it.id == id }; commit() } }
    fun setCommon(id: String, c: Boolean) { player(id)?.common = c; commit() }
    fun newTeams() {
        teams.clear(); teams.add(Team(uid(), "Team A")); teams.add(Team(uid(), "Team B")); commons.clear(); commit()
    }

    /* ---------- matches ---------- */
    fun startMatch(overs: Int, maxW: Int, first: Int): Match {
        val m = Match(
            uid(), System.currentTimeMillis(), overs, maxW,
            mutableListOf(teams[0].name, teams[1].name),
            mutableListOf(teams[0].ids.toMutableList(), teams[1].ids.toMutableList()),
            commons.toMutableList(), first,
            mutableListOf(
                (teams[bt(first, 0)].ids + commons).toMutableList(),
                (teams[bt(first, 1)].ids + commons).toMutableList()
            )
        )
        matches.add(m); commit(); return m
    }
    fun deleteMatch(id: String) { matches.removeAll { it.id == id }; commit() }

    fun push(m: Match, e: Ev) {
        val n = m.inn
        if (calc(m, n, nmf).done || m.bowler.isEmpty()) return
        m.ev[n].add(e.copy(b = m.bowler))
        val s = calc(m, n, nmf)
        if (s.done) { if (n == 1) m.status = "done" }
        else if (e.k != "wd" && s.legal % 6 == 0) m.bowler = ""
        commit()
    }
    fun undo(m: Match) {
        if (m.inn == 1 && m.ev[1].none { it.k != "mv" }) m.inn = 0
        val a = m.ev[m.inn]
        val x = a.indexOfLast { it.k != "mv" }
        if (x < 0) return
        val e = a.removeAt(x)
        m.bowler = e.b; m.status = "live"; commit()
    }
    fun fix(m: Match) {
        if (m.inn == 1 && !calc(m, 0, nmf).done) m.inn = 0
        m.status = if (m.inn == 1 && calc(m, 1, nmf).done) "done" else "live"
        commit()
    }
    fun edit(m: Match, vi: Int, i: Int, kind: String, v: String = "", r: Int = 0) {
        val a = m.ev[vi]; val e = a[i]
        when (kind) {
            "r" -> a[i] = Ev("r", r, e.b)
            "wd" -> a[i] = Ev("wd", b = e.b)
            "w" -> a[i] = Ev("w", b = e.b, t = v, f = e.f)
            else -> a.removeAt(i)
        }
        fix(m)
    }
    fun swap(m: Match, id: String) {
        if (calc(m, m.inn, nmf).done) return
        m.ev[m.inn].add(Ev("sw", p = id, b = m.bowler)); commit()
    }
    fun mvB(m: Match, id: String, d: Int) {
        if (calc(m, m.inn, nmf).done) return
        m.ev[m.inn].add(Ev("mv", p = id, d = d, b = m.bowler)); commit()
    }
    fun start2(m: Match) { m.inn = 1; m.bowler = ""; commit() }

    /** Add a player (already in the database) to a running match. t: 0/1 team, 2 common. */
    fun addToMatch(m: Match, pid: String, t: Int): Boolean {
        if (m.teams.any { pid in it } || pid in m.commons) return false
        if (t < 2 && m.teams[t].size >= 11) return false
        val el = (0..1).map { n -> (t == 2 || bt(m, n) == t) && n >= m.inn && !(n == m.inn && calc(m, n, nmf).done) }
        if (t == 2) m.commons.add(pid) else m.teams[t].add(pid)
        for (n in 0..1) if (el[n] && pid !in m.lineup[n]) m.lineup[n].add(pid)
        commit(); return true
    }

    /** Imports data exported by the web app. Players are merged by name; matches already present are skipped. */
    fun importJson(text: String): Int {
        val o = JSONObject(text.trim())
        val map = HashMap<String, String>()
        val pa = o.getJSONArray("players")
        for (i in 0 until pa.length()) {
            val p = pa.getJSONObject(i)
            val id = p.getString("id"); val n = p.getString("n").trim(); val c = p.getBoolean("c")
            val op = p.optJSONObject("op")?.let { opFrom(it) }
            val e = players.firstOrNull { it.name.equals(n, true) }
            if (e != null) { if (c) e.common = true; if (e.op == null && op != null) e.op = op; map[id] = e.id }
            else { val np = Player(uid(), n, c, op); players.add(np); map[id] = np.id }
        }
        fun r(x: String) = if (x.isEmpty()) "" else (map[x] ?: x)
        o.optJSONObject("gop")?.let { if (gop == null) gop = Pair(it.getInt("m"), it.getInt("wd")) }
        val ta = o.optJSONArray("teams")
        if (teams.isEmpty() && ta != null && ta.length() == 2) {
            for (i in 0 until 2) {
                val tj = ta.getJSONObject(i)
                teams.add(Team(uid(), tj.getString("n"), tj.getJSONArray("p").strs().map { r(it) }.toMutableList()))
            }
            o.optJSONArray("commons")?.let { ca -> commons.addAll(ca.strs().map { r(it) }) }
        }
        var added = 0
        val ma = o.getJSONArray("matches")
        for (i in 0 until ma.length()) {
            val j = ma.getJSONObject(i)
            if (matches.any { it.id == j.getString("id") }) continue
            val m = parseMatch(j)
            for (l in m.teams) for (k in l.indices) l[k] = r(l[k])
            for (l in m.lineup) for (k in l.indices) l[k] = r(l[k])
            for (k in m.commons.indices) m.commons[k] = r(m.commons[k])
            for (l in m.ev) for (k in l.indices) { val e = l[k]; l[k] = e.copy(b = r(e.b), f = r(e.f), p = r(e.p)) }
            m.bowler = r(m.bowler)
            matches.add(m); added++
        }
        commit()
        return added
    }

    /* ---------- persistence ---------- */
    private fun load() {
        try {
            if (!file.exists()) return
            val o = JSONObject(file.readText())
            val pa = o.getJSONArray("players")
            for (i in 0 until pa.length()) {
                val p = pa.getJSONObject(i)
                players.add(Player(p.getString("id"), p.getString("n"), p.getBoolean("c"), p.optJSONObject("op")?.let { opFrom(it) }))
            }
            val ta = o.getJSONArray("teams")
            for (i in 0 until ta.length()) {
                val t = ta.getJSONObject(i)
                teams.add(Team(t.getString("id"), t.getString("n"), t.getJSONArray("p").strs().toMutableList()))
            }
            commons.addAll(o.getJSONArray("commons").strs())
            o.optJSONObject("gop")?.let { gop = Pair(it.getInt("m"), it.getInt("wd")) }
            val ma = o.getJSONArray("matches")
            for (i in 0 until ma.length()) matches.add(parseMatch(ma.getJSONObject(i)))
        } catch (e: Exception) { }
    }

    fun backupText(): String = buildJson().toString()

    private fun buildJson(): JSONObject {
        val o = JSONObject()
            o.put("players", JSONArray(players.map { p ->
                val j = JSONObject().put("id", p.id).put("n", p.name).put("c", p.common)
                p.op?.let { q -> j.put("op", opJson(q)) }
                j
            }))
            gop?.let { g -> o.put("gop", JSONObject().put("m", g.first).put("wd", g.second)) }
            o.put("teams", JSONArray(teams.map { JSONObject().put("id", it.id).put("n", it.name).put("p", JSONArray(it.ids)) }))
            o.put("commons", JSONArray(commons))
            o.put("matches", JSONArray(matches.map { matchJson(it) }))
        return o
    }

    private fun save() {
        try {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(buildJson().toString())
            tmp.renameTo(file)
        } catch (e: Exception) { }
    }

    private fun opJson(q: Opening) = JSONObject().put("m", q.m).put("inns", q.inns).put("outs", q.outs).put("runs", q.runs)
        .put("balls", q.balls).put("hs", q.hs).put("f", q.f).put("x", q.x).put("wk", q.wk).put("bruns", q.bruns)
        .put("bw", q.bw).put("br", q.br)
    private fun opFrom(j: JSONObject) = Opening(j.getInt("m"), j.getInt("inns"), j.getInt("outs"), j.getInt("runs"), j.getInt("balls"),
        j.getInt("hs"), j.getInt("f"), j.getInt("x"), j.getInt("wk"), j.getInt("bruns"), j.getInt("bw"), j.getInt("br"))

    private fun matchJson(m: Match): JSONObject = JSONObject().apply {
        put("id", m.id); put("date", m.date); put("overs", m.overs); put("maxW", m.maxW)
        put("tn", JSONArray(m.tn)); put("teams", JSONArray(m.teams.map { JSONArray(it) }))
        put("commons", JSONArray(m.commons)); put("first", m.first); put("inn", m.inn)
        put("lineup", JSONArray(m.lineup.map { JSONArray(it) }))
        put("bowler", m.bowler); put("status", m.status)
        put("ev", JSONArray(m.ev.map { l ->
            JSONArray(l.map { e ->
                JSONObject().put("k", e.k).put("r", e.r).put("b", e.b).put("t", e.t)
                    .put("f", e.f).put("p", e.p).put("d", e.d)
            })
        }))
    }

    private fun parseMatch(o: JSONObject): Match {
        val ta = o.getJSONArray("teams"); val la = o.getJSONArray("lineup")
        val m = Match(
            o.getString("id"), o.getLong("date"), o.getInt("overs"), o.getInt("maxW"),
            o.getJSONArray("tn").strs().toMutableList(),
            (0 until ta.length()).map { ta.getJSONArray(it).strs().toMutableList() }.toMutableList(),
            o.getJSONArray("commons").strs().toMutableList(), o.getInt("first"),
            (0 until la.length()).map { la.getJSONArray(it).strs().toMutableList() }.toMutableList()
        )
        m.inn = o.getInt("inn"); m.bowler = o.getString("bowler"); m.status = o.getString("status")
        val ea = o.getJSONArray("ev")
        for (n in 0..1) {
            val l = ea.getJSONArray(n)
            for (j in 0 until l.length()) {
                val e = l.getJSONObject(j)
                m.ev[n].add(Ev(e.getString("k"), e.getInt("r"), e.getString("b"), e.getString("t"),
                    e.getString("f"), e.getString("p"), e.getInt("d")))
            }
        }
        return m
    }
}
