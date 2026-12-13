@file:OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)

package com.streetcricket.app

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val BG = Color(0xFF0A110E); val CARD = Color(0xFF121D18); val LINE = Color(0xFF21352C)
val G = Color(0xFF22C55E); val G2 = Color(0xFF15803D); val TX = Color(0xFFE9F5EE)
val MUT = Color(0xFF86A094); val RED = Color(0xFFEF4444); val AMB = Color(0xFFF59E0B)
val BTN = Color(0xFF1A2B24); val DK = Color(0xFF04170C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val st = Store(applicationContext)
        setContent { App(st) }
    }
}

/* ---------- small building blocks ---------- */
@Composable
fun Tx(s: String, size: Int = 15, c: Color = TX, b: Boolean = false, mod: Modifier = Modifier, align: TextAlign? = null) =
    Text(s, modifier = mod, color = c, fontSize = size.sp,
        fontWeight = if (b) FontWeight.Bold else FontWeight.Normal, textAlign = align)

@Composable
fun Pane(mod: Modifier = Modifier, c: @Composable ColumnScope.() -> Unit) {
    Column(
        mod.fillMaxWidth().background(CARD, RoundedCornerShape(16.dp))
            .border(1.dp, LINE, RoundedCornerShape(16.dp)).padding(14.dp),
        content = c
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
fun Btn(t: String, mod: Modifier = Modifier, color: Color = BTN, fg: Color = TX, en: Boolean = true, p: Int = 12, on: () -> Unit) =
    Button(
        on, mod, enabled = en, shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = color, contentColor = fg,
            disabledContainerColor = color.copy(alpha = 0.35f), disabledContentColor = fg.copy(alpha = 0.5f)
        ),
        contentPadding = PaddingValues(horizontal = (p + 2).dp, vertical = p.dp)
    ) { Text(t, fontWeight = FontWeight.Bold, fontSize = if (t.length <= 2) 28.sp else 16.sp) }

@Composable
fun Bubble(lab: String, c: String) {
    val bg = when (c) { "f" -> G2; "w" -> RED; "wd" -> AMB; else -> BTN }
    val fg = if (c == "wd") Color.Black else Color.White
    Box(
        Modifier.defaultMinSize(34.dp, 34.dp).background(bg, RoundedCornerShape(50)).padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) { Tx(lab, 14, fg, true) }
}

@Composable
fun Page(pad: PaddingValues, c: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().padding(pad).verticalScroll(rememberScrollState()).padding(14.dp), content = c)
}

@Composable
fun PRow(label: String, tag: String = "", onLong: () -> Unit = {}, onTap: () -> Unit = {}, tr: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().combinedClickable(onClick = onTap, onLongClick = onLong).padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Tx(label, 17, mod = Modifier.weight(1f))
        if (tag.isNotEmpty()) {
            Tx(tag, 11, Color.Black, true, Modifier.background(AMB, RoundedCornerShape(6.dp)).padding(horizontal = 6.dp))
            Spacer(Modifier.width(6.dp))
        }
        tr()
    }
}

@Composable
fun Pick(label: String, items: List<Pair<String, String>>, mod: Modifier = Modifier, onPick: (String) -> Unit) {
    var x by remember { mutableStateOf(false) }
    Box(mod) {
        Btn("$label ▾", Modifier.fillMaxWidth()) { x = true }
        DropdownMenu(expanded = x, onDismissRequest = { x = false }) {
            items.forEach { (id, n) -> DropdownMenuItem(text = { Text(n) }, onClick = { onPick(id); x = false }) }
        }
    }
}

@Composable
fun Tiles(items: List<Pair<String, String>>) {
    items.chunked(2).forEach { r ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            r.forEach { (l, v) ->
                Column(
                    Modifier.weight(1f).background(CARD, RoundedCornerShape(14.dp))
                        .border(1.dp, LINE, RoundedCornerShape(14.dp)).padding(12.dp)
                ) { Tx(l, 12, MUT); Tx(v, 20, G, true) }
            }
            if (r.size == 1) Spacer(Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
    }
}

fun toast(c: Context, s: String) = Toast.makeText(c, s, Toast.LENGTH_SHORT).show()
fun fmtDate(ms: Long): String = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(ms))

/* ---------- app / navigation ---------- */
@Composable
fun App(st: Store) {
    st.tick
    var tab by remember { mutableIntStateOf(0) }
    var stack by remember { mutableStateOf(listOf<String>()) }
    var mid by remember { mutableStateOf("") }
    var pid by remember { mutableStateOf("") }
    BackHandler(enabled = stack.isNotEmpty()) { stack = stack.dropLast(1) }
    val top = stack.lastOrNull()
    val openMatch = { id: String -> mid = id; stack = listOf("match") }
    val openProfile = { id: String -> pid = id; stack = stack + "profile" }
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = G, onPrimary = DK, background = BG, onBackground = TX, surface = CARD, onSurface = TX,
            surfaceVariant = BTN, onSurfaceVariant = MUT, outline = LINE, secondaryContainer = G2
        )
    ) {
        Scaffold(
            containerColor = BG,
            bottomBar = {
                if (top == null) NavigationBar(containerColor = Color(0xFF0D1612)) {
                    listOf("🏏" to "Play", "👥" to "Players", "📊" to "Stats", "📜" to "History").forEachIndexed { i, (ic, l) ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Text(ic, fontSize = 20.sp) }, label = { Text(l) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedTextColor = G, unselectedTextColor = MUT, indicatorColor = G2
                            )
                        )
                    }
                }
            }
        ) { pad ->
            Crossfade(top ?: "tab$tab", label = "nav") { k ->
                when (k) {
                    "tab0" -> HomeScr(st, pad, openMatch) {
                        if (st.teams.size == 2) stack = listOf("choose") else { st.newTeams(); stack = listOf("teams") }
                    }
                    "tab1" -> PlayersScr(st, pad, openProfile)
                    "tab2" -> StatsScr(st, pad, openProfile)
                    "tab3" -> HistScr(st, pad, openMatch)
                    "choose" -> ChooseScr(st, pad,
                        onContinue = { stack = stack + "setup" },
                        onNew = { st.newTeams(); stack = stack + "teams" },
                        onEdit = { stack = stack + "teams" })
                    "teams" -> TeamsScr(st, pad) { stack = stack + "setup" }
                    "setup" -> SetupScr(st, pad) { openMatch(it) }
                    "profile" -> ProfileScr(st, pad, pid)
                    "match" -> {
                        val m = st.matches.firstOrNull { it.id == mid }
                        if (m != null) MatchScr(st, m, pad, onExit = { stack = emptyList() }, onNew = {
                            if (st.teams.size == 2) stack = listOf("choose") else { st.newTeams(); stack = listOf("teams") }
                        })
                    }
                    else -> {}
                }
            }
        }
    }
}

/* ---------- home / history ---------- */
@Composable
fun HomeScr(st: Store, pad: PaddingValues, open: (String) -> Unit, onNew: () -> Unit) {
    st.tick
    val live = st.matches.filter { it.status == "live" }.sortedByDescending { it.date }
    var del by remember { mutableStateOf("") }
    Page(pad) {
        Tx("🏏 Street Cricket", 26, b = true)
        Tx("Two teams · One-end batting · Wide only", 13, MUT)
        Spacer(Modifier.height(14.dp))
        Btn("+ New Match", Modifier.fillMaxWidth().height(64.dp), G, DK, on = onNew)
        Spacer(Modifier.height(18.dp))
        Tx("UNFINISHED MATCHES", 13, MUT, true)
        Spacer(Modifier.height(8.dp))
        if (live.isEmpty()) Tx("No unfinished matches.", 14, MUT)
        live.forEach { MCard(st, it, { open(it.id) }, { del = it.id }) }
    }
    if (del.isNotEmpty()) ConfirmDel(onYes = { st.deleteMatch(del); del = "" }, onNo = { del = "" })
}

@Composable
fun ConfirmDel(onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo, containerColor = CARD,
        title = { Tx("Delete this match?", 18, b = true) },
        text = { Tx("This also removes its player statistics.", 14, MUT) },
        confirmButton = { TextButton(onYes) { Text("Delete", color = RED) } },
        dismissButton = { TextButton(onNo) { Text("Cancel") } }
    )
}

@Composable
fun MCard(st: Store, m: Match, onOpen: () -> Unit, onDel: () -> Unit) {
    val nm = st.nmf
    Pane {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Tx(m.tn[0] + " vs " + m.tn[1], 17, b = true)
                for (n in 0..m.inn) {
                    val s = calc(m, n, nm)
                    Tx("${m.tn[bt(m, n)]}: ${s.runs}/${s.w} (${ovs(s.legal)} ov)", 13, MUT)
                }
                Tx(if (m.status == "done") result(m, nm) else "In progress · ${m.overs} overs", 13, G, true)
                Tx(fmtDate(m.date), 12, MUT)
            }
            Btn(if (m.status == "live") "Resume" else "View", color = if (m.status == "live") G else BTN,
                fg = if (m.status == "live") DK else TX, on = onOpen)
            Spacer(Modifier.width(6.dp))
            Btn("🗑", p = 8, on = onDel)
        }
    }
}

@Composable
fun HistScr(st: Store, pad: PaddingValues, open: (String) -> Unit) {
    st.tick
    var del by remember { mutableStateOf("") }
    Page(pad) {
        Tx("Match History", 24, b = true)
        Spacer(Modifier.height(10.dp))
        val l = st.matches.sortedByDescending { it.date }
        if (l.isEmpty()) Tx("No matches yet. Matches are saved automatically.", 14, MUT)
        l.forEach { MCard(st, it, { open(it.id) }, { del = it.id }) }
    }
    if (del.isNotEmpty()) ConfirmDel(onYes = { st.deleteMatch(del); del = "" }, onNo = { del = "" })
}

/* ---------- new match flow ---------- */
@Composable
fun ChooseScr(st: Store, pad: PaddingValues, onContinue: () -> Unit, onNew: () -> Unit, onEdit: () -> Unit) {
    st.tick
    Page(pad) {
        Tx("New Match", 24, b = true)
        Spacer(Modifier.height(6.dp))
        Pane {
            Tx("Previous teams", 13, MUT)
            Tx(st.teams[0].name + " (${st.teams[0].ids.size})  vs  " + st.teams[1].name + " (${st.teams[1].ids.size})", 17, b = true)
            if (st.commons.isNotEmpty()) Tx("Common: " + st.commons.joinToString { st.name(it) }, 13, MUT)
        }
        Btn("Continue with Previous Teams", Modifier.fillMaxWidth().height(60.dp), G, DK, on = onContinue)
        Spacer(Modifier.height(10.dp))
        Btn("Edit Existing Teams", Modifier.fillMaxWidth().height(60.dp), on = onEdit)
        Spacer(Modifier.height(10.dp))
        Btn("Create New Teams", Modifier.fillMaxWidth().height(60.dp), on = onNew)
        Spacer(Modifier.height(12.dp))
        Tx("Your player database and match history are never deleted.", 13, MUT)
    }
}

@Composable
fun AddDlg(st: Store, sec: Int, exclude: Set<String>, onPick: (String) -> Unit, onClose: () -> Unit) {
    var nm by remember { mutableStateOf("") }
    val list = st.players.filter { it.id !in exclude && it.common == (sec == 2) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = CARD,
        title = { Tx(if (sec == 2) "Add common player" else "Add player", 18, b = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(nm, { nm = it }, Modifier.fillMaxWidth(), placeholder = { Text("New player name") }, singleLine = true)
                Btn("+ Create & add", Modifier.fillMaxWidth().padding(top = 8.dp), G, DK, en = nm.isNotBlank()) {
                    onPick(st.addPlayer(nm, sec == 2).id)
                }
                Spacer(Modifier.height(12.dp))
                Tx(if (list.isEmpty()) "No saved players available" else "Saved players (tap to add)", 13, MUT)
                list.forEach { p -> Tx(p.name, 17, mod = Modifier.fillMaxWidth().clickable { onPick(p.id) }.padding(vertical = 12.dp)) }
            }
        },
        confirmButton = {}, dismissButton = { TextButton(onClose) { Text("Close") } }
    )
}

@Composable
fun TeamsScr(st: Store, pad: PaddingValues, onNext: () -> Unit) {
    st.tick
    var add by remember { mutableIntStateOf(-1) }
    var opt by remember { mutableStateOf<Pair<Int, String>?>(null) }
    Page(pad) {
        Tx("Teams", 24, b = true)
        Tx("Up to 11 players per team. Long-press a player for options (Common Player, remove).", 13, MUT)
        Spacer(Modifier.height(10.dp))
        for (t in 0..1) {
            val team = st.teams[t]
            Pane {
                OutlinedTextField(team.name, { team.name = it; st.commit() }, Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(6.dp))
                Tx("${team.ids.size}/11 players · batting order", 12, MUT)
                team.ids.forEachIndexed { i, id ->
                    PRow("${i + 1}. ${st.name(id)}", onLong = { opt = t to id }) {
                        Btn("▲", p = 6, en = i > 0) { java.util.Collections.swap(team.ids, i, i - 1); st.commit() }
                        Spacer(Modifier.width(4.dp))
                        Btn("▼", p = 6, en = i < team.ids.size - 1) { java.util.Collections.swap(team.ids, i, i + 1); st.commit() }
                    }
                }
                Btn("+ Add player", Modifier.fillMaxWidth().padding(top = 8.dp), en = team.ids.size < 11) { add = t }
            }
        }
        Pane {
            Tx("Common players (play for both teams)", 15, b = true)
            Tx("Bat last for the batting side, bowl for the fielding side.", 12, MUT)
            st.commons.forEach { id -> PRow(st.name(id), "COMMON", onLong = { opt = 2 to id }) }
            Btn("+ Add common player", Modifier.fillMaxWidth().padding(top = 8.dp)) { add = 2 }
        }
        Btn("Next → Match setup", Modifier.fillMaxWidth().height(60.dp), G, DK, on = onNext)
    }
    if (add >= 0) {
        val sec = add
        AddDlg(st, sec, (st.teams.flatMap { it.ids } + st.commons).toSet(), onPick = { id ->
            val p = st.player(id)!!
            if (p.common || sec == 2) { if (id !in st.commons) st.commons.add(id); p.common = true }
            else if (st.teams[sec].ids.size < 11) st.teams[sec].ids.add(id)
            st.commit(); add = -1
        }, onClose = { add = -1 })
    }
    opt?.let { (sec, id) ->
        AlertDialog(
            onDismissRequest = { opt = null }, containerColor = CARD,
            title = { Tx(st.name(id), 18, b = true) },
            text = {
                Column {
                    if (sec < 2) {
                        Btn("Make Common Player", Modifier.fillMaxWidth(), G, DK) {
                            st.teams[sec].ids.remove(id); st.commons.add(id); st.setCommon(id, true); opt = null
                        }
                    } else {
                        for (t in 0..1) Btn("Make normal → ${st.teams[t].name}", Modifier.fillMaxWidth().padding(top = 6.dp), en = st.teams[t].ids.size < 11) {
                            st.commons.remove(id); st.teams[t].ids.add(id); st.setCommon(id, false); opt = null
                        }
                    }
                    Btn("Remove from here", Modifier.fillMaxWidth().padding(top = 6.dp), RED, Color.White) {
                        if (sec < 2) st.teams[sec].ids.remove(id) else st.commons.remove(id)
                        st.commit(); opt = null
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ opt = null }) { Text("Cancel") } }
        )
    }
}

@Composable
fun SetupScr(st: Store, pad: PaddingValues, onStart: (String) -> Unit) {
    st.tick
    val ctx = LocalContext.current
    var overs by remember { mutableStateOf("5") }
    var mw by remember { mutableStateOf("") }
    var first by remember { mutableIntStateOf(0) }
    val sel = remember { mutableStateListOf<String>().apply { addAll(st.commons) } }
    var addC by remember { mutableStateOf(false) }
    Page(pad) {
        if (addC) AddDlg(st, 2, (st.teams.flatMap { it.ids } + sel).toSet(), onPick = { id ->
            st.player(id)?.common = true
            if (id !in sel) sel.add(id)
            st.commit(); addC = false
        }, onClose = { addC = false })
        Tx("Match setup", 24, b = true)
        Spacer(Modifier.height(8.dp))
        Pane {
            for (t in 0..1) Tx("${st.teams[t].name}: ${st.teams[t].ids.size} players", 16, b = true)
        }
        Pane {
            Tx("Common player for this match", 15, b = true)
            Tx("Tick who plays for both teams this match. Leave all unticked for no common player.", 12, MUT)
            val inTeams = st.teams.flatMap { it.ids }.toSet()
            val pool = (st.players.filter { it.common }.map { it.id } + sel).distinct().filter { it !in inTeams }
            pool.forEach { id ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(id in sel, { on -> if (on) sel.add(id) else sel.remove(id) })
                    Tx(st.name(id), 16)
                }
            }
            if (pool.isEmpty()) Tx("No saved common players yet.", 13, MUT)
            Btn("+ Add common player", Modifier.fillMaxWidth().padding(top = 6.dp), p = 8) { addC = true }
        }
        Tx("OVERS", 13, MUT, true)
        OutlinedTextField(overs, { overs = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth(), singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2, 3, 5, 6, 8, 10, 20).forEach { Btn(it.toString(), p = 8) { overs = it.toString() } }
        }
        Tx("MAX WICKETS PER INNINGS (optional)", 13, MUT, true)
        OutlinedTextField(mw, { mw = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("Empty = all out") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        Spacer(Modifier.height(10.dp))
        Tx("BATTING FIRST", 13, MUT, true)
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (t in 0..1) Btn(st.teams[t].name, Modifier.weight(1f), if (first == t) G else BTN, if (first == t) DK else TX) { first = t }
        }
        Spacer(Modifier.height(10.dp))
        Btn("Start Match", Modifier.fillMaxWidth().height(64.dp), G, DK) {
            val a = st.teams[0].ids.size; val b = st.teams[1].ids.size
            val ov = overs.toIntOrNull() ?: 0
            if (a < 1 || b < 1) toast(ctx, "Each team needs at least 1 player")
            else if (a + b + sel.size < 3) toast(ctx, "Add at least 3 players in total")
            else if (ov < 1) toast(ctx, "Enter a valid number of overs")
            else {
                st.commons.clear(); st.commons.addAll(sel); st.commit()
                onStart(st.startMatch(ov, mw.toIntOrNull()?.takeIf { it >= 1 } ?: 99, first).id)
            }
        }
    }
}

/* ---------- players / stats ---------- */
@Composable
fun PlayersScr(st: Store, pad: PaddingValues, open: (String) -> Unit) {
    st.tick
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val cs = remember(st.tick) { careerStats(st.matches, st.nmf, st.ops()) }
    var nm by remember { mutableStateOf("") }
    var cm by remember { mutableStateOf(false) }
    var opt by remember { mutableStateOf("") }
    var imp by remember { mutableStateOf<String?>(null) }
    var bk by remember { mutableStateOf(false) }
    var qop by remember { mutableStateOf("") }
    Page(pad) {
        Tx("Players", 24, b = true)
        Tx("Your reusable player database. Tap for career stats, long-press for options.", 13, MUT)
        val ver = remember { try { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?" } catch (e: Exception) { "?" } }
        Tx("App version $ver", 11, MUT)
        Spacer(Modifier.height(10.dp))
        Pane {
            OutlinedTextField(nm, { nm = it }, Modifier.fillMaxWidth(), placeholder = { Text("New player name") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(cm, { cm = it }); Tx("Common player", 14, mod = Modifier.weight(1f))
                Btn("Add", color = G, fg = DK, en = nm.isNotBlank()) { st.addPlayer(nm, cm); nm = ""; cm = false }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("📤 Backup", Modifier.weight(1f)) { bk = true }
            Btn("📥 Restore", Modifier.weight(1f)) { imp = "" }
        }
        Spacer(Modifier.height(10.dp))
        Tx("${st.players.size} PLAYERS", 13, MUT, true)
        Spacer(Modifier.height(6.dp))
        st.players.sortedBy { it.name.lowercase() }.forEach { p ->
            val s = cs[p.id]
            Pane {
                PRow(p.name, if (p.common) "COMMON" else "", onLong = { opt = p.id }, onTap = { open(p.id) }) {}
                Tx(if (s == null) "No matches yet" else "${s.m} matches · ${s.runs} runs · ${s.wk} wkts", 13, MUT)
                val nb = p.op
                if (nb == null) TextButton({ qop = p.id }) { Text("📝 Add notebook runs", color = G) }
                else Tx("Notebook runs: ${nb.runs} (locked, new runs are added on top)", 12, G)
            }
        }
    }
    if (bk) {
        val txt = st.backupText()
        AlertDialog(
            onDismissRequest = { bk = false }, containerColor = CARD,
            title = { Tx("Backup all data", 18, b = true) },
            text = {
                Column {
                    Tx("Send the backup to yourself (WhatsApp, Notes, email). On a new device open Players → Restore and paste it.", 13, MUT)
                    Btn("Share backup", Modifier.fillMaxWidth().padding(top = 10.dp), G, DK) {
                        val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, txt) }
                        ctx.startActivity(Intent.createChooser(i, "Backup"))
                    }
                    Btn("Copy to clipboard", Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        clip.setText(AnnotatedString(txt)); toast(ctx, "Backup copied")
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ bk = false }) { Text("Close") } }
        )
    }
    imp?.let { txt ->
        AlertDialog(
            onDismissRequest = { imp = null }, containerColor = CARD,
            title = { Tx("Restore from backup", 18, b = true) },
            text = {
                Column {
                    Tx("Paste a backup made in this app or in the web app. Your current data is kept; only new players and matches are added.", 13, MUT)
                    OutlinedTextField(txt, { imp = it }, Modifier.fillMaxWidth().height(160.dp).padding(top = 8.dp), placeholder = { Text("Paste backup here") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    try {
                        val n = st.importJson(txt)
                        toast(ctx, if (n == 0) "Restore complete (no new matches)" else "Restored $n matches")
                        imp = null
                    } catch (e: Exception) { toast(ctx, "That is not a valid backup") }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton({ imp = null }) { Text("Cancel") } }
        )
    }
    if (qop.isNotEmpty()) {
        val p = st.player(qop)
        if (p != null) QuickRunsDlg(p.name, onSave = { r, mt -> st.setOpening(p.id, Opening(m = mt, runs = r)); qop = "" }, onClose = { qop = "" })
        else qop = ""
    }
    if (opt.isNotEmpty()) {
        val p = st.player(opt)
        if (p != null) AlertDialog(
            onDismissRequest = { opt = "" }, containerColor = CARD,
            title = { Tx(p.name, 18, b = true) },
            text = {
                Column {
                    Btn(if (p.common) "Convert to normal player" else "Convert to Common Player", Modifier.fillMaxWidth(), G, DK) {
                        st.setCommon(p.id, !p.common); opt = ""
                    }
                    Btn("Delete player", Modifier.fillMaxWidth().padding(top = 6.dp), RED, Color.White) {
                        if (st.used(p.id)) toast(ctx, "Player is used in teams/matches, can't delete") else st.deletePlayer(p.id)
                        opt = ""
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ opt = "" }) { Text("Cancel") } }
        )
    }
}

@Composable
fun ProfileScr(st: Store, pad: PaddingValues, id: String) {
    st.tick
    val s = remember(st.tick) { careerStats(st.matches, st.nmf, st.ops())[id] ?: PStat(id) }
    val p = st.player(id)
    var showOp by remember { mutableStateOf(false) }
    Page(pad) {
        if (showOp && p != null) OpeningDlg(p.name, onSave = { st.setOpening(p.id, it); showOp = false }, onClose = { showOp = false })
        Tx((p?.name ?: "?") + if (p?.common == true) "  (Common)" else "", 24, b = true)
        Spacer(Modifier.height(10.dp))
        if (p != null && p.op == null) Btn("📝 Enter previous stats (one time)", Modifier.fillMaxWidth()) { showOp = true }
        else if (p?.op != null) Tx("Includes opening stats from your notebook (locked).", 12, MUT)
        if (p?.common == true) Tx("Common player: only the best batting innings and the best bowling innings of each match count.", 12, MUT)
        Spacer(Modifier.height(10.dp))
        Tiles(listOf(
            "Matches" to s.m.toString(), "Total runs" to s.runs.toString(),
            "Highest score" to s.hs.toString(), "Innings" to s.inns.toString(),
            "Fours" to s.fours.toString(), "Sixes" to s.sixes.toString(),
            "Wickets" to s.wk.toString(), "Best bowling" to (if (s.bestW >= 0) "${s.bestW}/${s.bestR}" else "—"),
            "Strike rate" to (if (s.balls > 0) "%.1f".format(s.runs * 100.0 / s.balls) else "—"),
            "Average" to (if (s.outs > 0) "%.1f".format(s.runs.toDouble() / s.outs) else if (s.runs > 0) "${s.runs}*" else "—"),
            "Runs / match" to (if (s.m > 0) "%.1f".format(s.runs.toDouble() / s.m) else "—"),
            "Wkts / match" to (if (s.m > 0) "%.1f".format(s.wk.toDouble() / s.m) else "—")
        ))
        Tx("PERFORMANCE HISTORY", 13, MUT, true)
        Spacer(Modifier.height(6.dp))
        if (s.hist.isEmpty()) Tx("No matches played yet.", 14, MUT)
        s.hist.reversed().forEach { h ->
            Pane {
                Tx(h.title, 15, b = true); if (h.date > 0) Tx(fmtDate(h.date), 12, MUT)
                Row {
                    Tx("${h.runs} runs (${h.balls})", 15, G, true, Modifier.weight(1f))
                    Tx("${h.wk} wkts / ${h.br} runs", 15, AMB, true)
                }
                if (h.out.isNotEmpty()) Tx(h.out, 12, MUT)
            }
        }
    }
}

@Composable
fun StatsScr(st: Store, pad: PaddingValues, open: (String) -> Unit = {}) {
    st.tick
    var tab by remember { mutableIntStateOf(0) }
    val a = remember(st.tick, tab) {
        if (tab == 0) overallAgg(st.matches.filter { isToday(it.date) }, st.nmf, emptyMap(), null)
        else overallAgg(st.matches, st.nmf, st.ops(), st.gop)
    }
    val csm = remember(st.tick) { careerStats(st.matches, st.nmf, st.ops()) }
    val cs = remember(st.tick) { csm.values.toList() }
    Page(pad) {
        Tx("Statistics", 24, b = true)
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Today", "All time", "Batting", "Bowling").forEachIndexed { i, l ->
                Btn(l, Modifier.weight(1f), if (tab == i) G else BTN, if (tab == i) DK else TX, p = 10) { tab = i }
            }
        }
        if (tab <= 1) {
            Tiles(listOf(
                (if (tab == 0) "Matches today" else "Matches played") to a.matches.toString(),
                "Total runs" to a.runs.toString(), "Total wickets" to a.wk.toString(), "Total wides" to a.wides.toString(),
                "Highest score" to (if (a.hsR > 0 || a.matches > 0) "${a.hsR} (${a.hsN})" else "—"),
                "Best bowling" to (if (a.bw > 0) "${a.bw}/${a.bR} (${a.bN})" else "—"),
                "Fours" to a.fours.toString(), "Sixes" to a.sixes.toString()
            ))
        }
        if (tab == 1) {
            Tx("TOP RUN SCORERS", 13, MUT, true); Spacer(Modifier.height(6.dp))
            Pane { cs.sortedByDescending { it.runs }.take(5).filter { it.runs > 0 }.forEach { PRow(st.name(it.id)) { Tx("${it.runs}  ·  ${it.m} matches", 14, G, true) } } }
            Tx("TOP WICKET TAKERS", 13, MUT, true); Spacer(Modifier.height(6.dp))
            Pane { cs.sortedByDescending { it.wk }.take(5).filter { it.wk > 0 }.forEach { PRow(st.name(it.id)) { Tx("${it.wk}  ·  ${it.m} matches", 14, AMB, true) } } }
        }
        if (tab == 2) {
            Tx("BATTING LEADERBOARD", 13, MUT, true)
            Tx("All players ranked by total career runs (notebook totals + recorded matches). Updates automatically.", 12, MUT)
            Spacer(Modifier.height(8.dp))
            val rows = battingBoard(st.players.map { it.id }, csm, st.nmf)
            if (rows.isEmpty()) Tx("No players yet.", 14, MUT)
            rows.forEach { r ->
                val s = r.s
                Pane {
                    PRow("${r.rank}.  ${st.name(s.id)}", onTap = { open(s.id) }) { Tx("${s.runs}", 20, G, true) }
                    st.player(s.id)?.op?.let { Tx("Notebook ${it.runs} + new ${s.runs - it.runs}", 12, G) }
                    Tx("${s.m} matches · ${s.inns} inns · HS ${s.hs} · Avg " +
                        (if (s.outs > 0) "%.1f".format(s.runs.toDouble() / s.outs) else if (s.runs > 0) "${s.runs}*" else "—") +
                        " · SR " + (if (s.balls > 0) "%.1f".format(s.runs * 100.0 / s.balls) else "—"), 12, MUT)
                }
            }
        }
        if (tab == 3) {
            Tx("BOWLING LEADERBOARD", 13, MUT, true)
            Tx("All players ranked by total wickets (fewer runs conceded breaks ties). Bowling stats start from recorded matches.", 12, MUT)
            Spacer(Modifier.height(8.dp))
            val rows = bowlingBoard(st.players.map { it.id }, csm, st.nmf)
            if (rows.isEmpty()) Tx("No players yet.", 14, MUT)
            rows.forEach { r ->
                val s = r.s
                Pane {
                    PRow("${r.rank}.  ${st.name(s.id)}", onTap = { open(s.id) }) { Tx("${s.wk}", 20, AMB, true) }
                    Tx("${s.m} matches · ${ovs(s.bballs)} ov · ${s.bruns} runs · Best " +
                        (if (s.bestW >= 0) "${s.bestW}/${s.bestR}" else "—") +
                        " · Econ " + (if (s.bballs > 0) "%.1f".format(s.bruns * 6.0 / s.bballs) else "—"), 12, MUT)
                }
            }
        }
    }
}

/* ---------- match screen ---------- */
@Composable
fun MatchScr(st: Store, m: Match, pad: PaddingValues, onExit: () -> Unit, onNew: () -> Unit) {
    st.tick
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var vi by remember { mutableIntStateOf(m.inn) }
    var dlg by remember { mutableStateOf("") }
    var editI by remember { mutableIntStateOf(-1) }
    var addSec by remember { mutableIntStateOf(-1) }
    val nm = st.nmf
    val n = m.inn
    val s = calc(m, n, nm)
    val bat = m.tn[bt(m, n)]
    val cb = s.P[minOf(s.i, s.P.size - 1)]
    val fl = m.teams[1 - bt(m, n)] + m.commons

    Page(pad) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn("← Back", p = 8, on = onExit)
            Tx(m.tn[0] + " vs " + m.tn[1], 14, MUT, mod = Modifier.weight(1f), align = TextAlign.End)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Score", "Scorecard", "Balls").forEachIndexed { i, l ->
                Btn(l, Modifier.weight(1f), if (tab == i) G else BTN, if (tab == i) DK else TX, p = 10) { tab = i }
            }
        }
        if (tab == 0) {
            when {
                m.status == "done" -> {
                    val a = calc(m, 0, nm)
                    Pane(Modifier.border(1.dp, G, RoundedCornerShape(16.dp))) {
                        Tx("🏆 Match complete", 15, G, true)
                        Tx(result(m, nm), 22, b = true, mod = Modifier.padding(vertical = 8.dp))
                        Tx("${m.tn[bt(m, 0)]}: ${a.runs}/${a.w} (${ovs(a.legal)} ov)", 14, MUT)
                        Tx("$bat: ${s.runs}/${s.w} (${ovs(s.legal)} ov)", 14, MUT)
                    }
                    Btn("Share scorecard on WhatsApp", Modifier.fillMaxWidth().height(60.dp), G, DK) {
                        try { shareScorecard(ctx, st, m) } catch (e: Exception) { toast(ctx, "Could not share: " + e.message) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn("↶ Undo last ball", Modifier.weight(1f)) { st.undo(m) }
                        Btn("New match", Modifier.weight(1f), on = onNew)
                    }
                }
                n == 0 && s.done -> {
                    Pane(Modifier.border(1.dp, G, RoundedCornerShape(16.dp))) {
                        Tx("Innings 1 complete", 15, G, true)
                        Tx("$bat: ${s.runs}/${s.w} (${ovs(s.legal)} ov)", 22, b = true, mod = Modifier.padding(vertical = 8.dp))
                        Tx("Target for ${m.tn[bt(m, 1)]}: ${s.runs + 1} in ${m.overs} overs", 14, MUT)
                    }
                    Btn("Start 2nd innings", Modifier.fillMaxWidth().height(60.dp), G, DK) { st.start2(m); vi = 1 }
                    Spacer(Modifier.height(10.dp))
                    Btn("↶ Undo last ball", Modifier.fillMaxWidth()) { st.undo(m) }
                }
                else -> {
                    Pane {
                        Tx("$bat batting · Innings ${n + 1}", 13, MUT)
                        Tx("${s.runs}/${s.w}", 52, G, true)
                        Row {
                            Tx("Overs ${ovs(s.legal)} / ${m.overs}", 14, MUT, mod = Modifier.weight(1f))
                            Tx("Extras ${s.ex} · Max wkts ${s.mw}", 14, MUT)
                        }
                        if (n == 1) Tx("Target ${s.tg} · need ${s.tg - s.runs} from ${s.lim - s.legal} balls", 14, AMB, mod = Modifier.padding(top = 6.dp))
                    }
                    Pane {
                        Tx("Current batter", 13, MUT)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Tx(st.name(cb.id) + (if (st.player(cb.id)?.common == true) " (C)" else ""), 22, b = true, mod = Modifier.weight(1f))
                            Tx("${cb.runs} (${cb.balls})", 22, G, true)
                        }
                        Tx("4s: ${cb.fours} · 6s: ${cb.sixes}", 13, MUT)
                        Btn("⇄ Change batter", Modifier.padding(top = 8.dp), en = s.i < s.P.size - 1, p = 8) { dlg = "c" }
                        Spacer(Modifier.height(10.dp))
                        Tx("Bowler", 13, MUT)
                        Pick(if (m.bowler.isEmpty()) "Select bowler…" else st.name(m.bowler),
                            fl.filter { it != cb.id }.map { it to st.name(it) }) { m.bowler = it; st.commit() }
                    }
                    Pane {
                        Tx("This over", 13, MUT)
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (s.over.isEmpty()) Tx("New over", 14, MUT)
                            s.over.forEach { Bubble(it.lab, it.c) }
                        }
                    }
                    val ok = m.bowler.isNotEmpty()
                    if (!ok) Tx("Select a bowler to ${if (s.legal > 0) "start the next over" else "begin"}.", 14, MUT,
                        mod = Modifier.fillMaxWidth().padding(vertical = 6.dp), align = TextAlign.Center)
                    listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6, -1)).forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            r.forEach { x ->
                                if (x >= 0) Btn(x.toString(), Modifier.weight(1f).height(72.dp),
                                    if (x == 4) Color(0xFF14532D) else if (x == 6) G2 else BTN, en = ok) { st.push(m, Ev("r", x)) }
                                else Btn("Wide", Modifier.weight(1f).height(72.dp), AMB, Color.Black, en = ok) { st.push(m, Ev("wd")) }
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn("☝ WICKET", Modifier.weight(1f).height(66.dp), RED, Color.White, en = ok) { dlg = "w" }
                        Btn("↶ Undo", Modifier.weight(1f).height(66.dp), en = m.ev[0].isNotEmpty() || m.ev[1].isNotEmpty()) { st.undo(m) }
                    }
                    Tx("Wide = +1 run, not a legal ball. The same batter continues across overs.", 12, MUT,
                        mod = Modifier.fillMaxWidth().padding(top = 10.dp), align = TextAlign.Center)
                }
            }
        } else {
            if (m.inn == 1) Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (k in 0..1) Btn("${k + 1}${if (k == 0) "st" else "nd"}: ${m.tn[bt(m, k)]}", Modifier.weight(1f),
                    if (vi == k) G2 else BTN, p = 8) { vi = k }
            }
            val vs = calc(m, vi, nm)
            if (tab == 1) {
                val canMove = vi == m.inn && !vs.done && m.status != "done"
                Pane {
                    Tx("${m.tn[bt(m, vi)]} · ${vs.runs}/${vs.w} · ${ovs(vs.legal)} ov" + (if (vi == 1) " · target ${vs.tg}" else ""), 14, MUT)
                    Row(Modifier.padding(top = 6.dp)) {
                        Tx("Batter", 12, MUT, mod = Modifier.weight(1f))
                        listOf("R", "B", "4s", "6s").forEach { Tx(it, 12, MUT, mod = Modifier.width(38.dp), align = TextAlign.End) }
                    }
                    vs.P.forEachIndexed { j, p ->
                        val o = p.out
                        val status = if (o != null) dis(o, nm) else if (j == vs.i) (if (vs.done) "not out" else "batting")
                        else if (j > vs.i) "yet to bat" else "not out"
                        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Tx(st.name(p.id) + (if (st.player(p.id)?.common == true) " (C)" else ""), 16, b = true)
                                Tx(status, 12, MUT)
                            }
                            Tx(p.runs.toString(), 16, G, true, Modifier.width(38.dp), TextAlign.End)
                            Tx(p.balls.toString(), 15, TX, false, Modifier.width(38.dp), TextAlign.End)
                            Tx(p.fours.toString(), 15, TX, false, Modifier.width(38.dp), TextAlign.End)
                            Tx(p.sixes.toString(), 15, TX, false, Modifier.width(38.dp), TextAlign.End)
                        }
                        if (canMove && j > vs.i) Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Btn("⇄ Bat now", color = G2, p = 6) { st.swap(m, p.id) }
                            Btn("▲", p = 6, en = j - 1 > vs.i) { st.mvB(m, p.id, -1) }
                            Btn("▼", p = 6, en = j < vs.P.size - 1) { st.mvB(m, p.id, 1) }
                        }
                    }
                    Tx("Extras (wides): ${vs.ex}", 13, MUT, mod = Modifier.padding(top = 10.dp))
                }
                val bl = (vs.bb.keys + vs.br.keys).sortedByDescending { vs.bw[it] ?: 0 }
                Pane {
                    Tx("Bowling (wickets / runs)", 13, MUT)
                    if (bl.isEmpty()) Tx("—", 14, MUT)
                    bl.forEach { id ->
                        Row(Modifier.padding(top = 6.dp)) {
                            Tx(st.name(id), 16, b = true, mod = Modifier.weight(1f))
                            Tx("${vs.bw[id] ?: 0}/${vs.br[id] ?: 0} (${ovs(vs.bb[id] ?: 0)} ov)", 15, AMB, true)
                        }
                    }
                }
                if (m.status != "done") Btn("+ Add player to match", Modifier.fillMaxWidth()) { dlg = "addsec" }
            } else {
                if (vs.log.isEmpty()) Tx("No balls yet.", 14, MUT) else Tx("Tap a ball to edit or delete it.", 13, MUT)
                Spacer(Modifier.height(8.dp))
                vs.log.reversed().forEach { r ->
                    Row(Modifier.fillMaxWidth().clickable { editI = r.k }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tx(r.o, 13, MUT, mod = Modifier.width(46.dp))
                        Column(Modifier.weight(1f)) {
                            Tx(r.bat, 16)
                            Tx(if (r.sw) "batter changed" else "bowler ${r.bn}" + (if (r.t.isNotEmpty()) " · " + DT[r.t] else ""), 12, MUT)
                        }
                        Bubble(r.lab, r.c)
                    }
                    HorizontalDivider(color = LINE)
                }
            }
        }
    }

    /* ----- dialogs ----- */
    if (dlg == "w") {
        var f by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { dlg = "" }, containerColor = CARD,
            title = { Tx("How was ${st.name(cb.id)} out?", 18, b = true) },
            text = {
                Column {
                    Tx("Caught by (for Catch)", 13, MUT)
                    Pick(if (f.isEmpty()) "—" else st.name(f), fl.filter { it != m.bowler && it != cb.id }.map { it to st.name(it) },
                        Modifier.padding(vertical = 8.dp)) { f = it }
                    DT.forEach { (k, v) ->
                        Btn(v, Modifier.fillMaxWidth().padding(top = 6.dp).height(54.dp), RED, Color.White) {
                            st.push(m, Ev("w", t = k, f = if (k == "catch") f else "")); dlg = ""
                        }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ dlg = "" }) { Text("Cancel") } }
        )
    }
    if (dlg == "c") {
        AlertDialog(
            onDismissRequest = { dlg = "" }, containerColor = CARD,
            title = { Tx("Change batter", 18, b = true) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Tx("${st.name(cb.id)} stays not out and can bat again later.", 13, MUT)
                    s.P.forEachIndexed { j, p ->
                        if (j > s.i) Btn(st.name(p.id), Modifier.fillMaxWidth().padding(top = 6.dp)) { st.swap(m, p.id); dlg = "" }
                    }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ dlg = "" }) { Text("Cancel") } }
        )
    }
    if (dlg == "addsec") {
        AlertDialog(
            onDismissRequest = { dlg = "" }, containerColor = CARD,
            title = { Tx("Add player to…", 18, b = true) },
            text = {
                Column {
                    for (t in 0..1) Btn(m.tn[t], Modifier.fillMaxWidth().padding(top = 6.dp)) { addSec = t; dlg = "" }
                    Btn("Common player (both teams)", Modifier.fillMaxWidth().padding(top = 6.dp)) { addSec = 2; dlg = "" }
                    Tx("Joins the end of the batting order for innings still to be played.", 12, MUT, mod = Modifier.padding(top = 8.dp))
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ dlg = "" }) { Text("Cancel") } }
        )
    }
    if (addSec >= 0) {
        val sec = addSec
        AddDlg(st, sec, (m.teams.flatten() + m.commons).toSet(), onPick = { id ->
            val p = st.player(id)!!
            val ok = st.addToMatch(m, id, if (p.common) 2 else sec)
            if (!ok) toast(ctx, "Can't add: already in match or team is full (11)")
            addSec = -1
        }, onClose = { addSec = -1 })
    }
    if (editI >= 0 && editI < m.ev[vi].size) {
        val e = m.ev[vi][editI]
        AlertDialog(
            onDismissRequest = { editI = -1 }, containerColor = CARD,
            title = { Tx("Edit ball", 18, b = true) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (e.k != "sw") {
                        listOf(listOf(0, 1, 2, 3), listOf(4, 5, 6)).forEach { row ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                row.forEach { x -> Btn(x.toString(), Modifier.weight(1f), p = 8) { st.edit(m, vi, editI, "r", r = x); editI = -1 } }
                            }
                        }
                        Btn("Wide", Modifier.fillMaxWidth().padding(top = 4.dp), AMB, Color.Black) { st.edit(m, vi, editI, "wd"); editI = -1 }
                        DT.forEach { (k, v) ->
                            Btn(v, Modifier.fillMaxWidth().padding(top = 4.dp), RED, Color.White) { st.edit(m, vi, editI, "w", k); editI = -1 }
                        }
                    }
                    Btn("Delete ball", Modifier.fillMaxWidth().padding(top = 8.dp)) { st.edit(m, vi, editI, "del"); editI = -1 }
                }
            },
            confirmButton = {}, dismissButton = { TextButton({ editI = -1 }) { Text("Close") } }
        )
    }
}

@Composable
fun OpeningDlg(name: String, onSave: (Opening) -> Unit, onClose: () -> Unit) {
    val labels = listOf("Matches", "Innings batted", "Times out", "Total runs", "Balls faced", "Highest score",
        "Fours", "Sixes", "Wickets", "Runs conceded", "Best bowling: wickets", "Best bowling: runs")
    val f = remember { mutableStateListOf(*Array(12) { "" }) }
    AlertDialog(
        onDismissRequest = onClose, containerColor = CARD,
        title = { Tx("Previous stats · $name", 17, b = true) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Tx("One-time entry from your notebook. After saving it cannot be edited; new matches add on top.", 13, MUT)
                labels.chunked(2).forEachIndexed { r, pair ->
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEachIndexed { c, l ->
                            val i = r * 2 + c
                            OutlinedTextField(f[i], { f[i] = it.filter { ch -> ch.isDigit() } }, Modifier.weight(1f),
                                label = { Text(l, fontSize = 11.sp) }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val v = f.map { it.toIntOrNull() ?: 0 }
                onSave(Opening(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], v[8], v[9], v[10], v[11]))
            }) { Text("Save permanently") }
        },
        dismissButton = { TextButton(onClose) { Text("Cancel") } }
    )
}

@Composable
fun QuickRunsDlg(name: String, onSave: (Int, Int) -> Unit, onClose: () -> Unit) {
    var r by remember { mutableStateOf("") }
    var m by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onClose, containerColor = CARD,
        title = { Tx("Notebook runs · $name", 17, b = true) },
        text = {
            Column {
                Tx("One-time entry of this player's career runs from your notebook. It cannot be edited afterwards; runs from new matches are added on top.", 13, MUT)
                OutlinedTextField(r, { r = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Total runs") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
                OutlinedTextField(m, { m = it.filter { c -> c.isDigit() } }, Modifier.fillMaxWidth().padding(top = 8.dp),
                    label = { Text("Matches played (optional)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            }
        },
        confirmButton = { TextButton(enabled = r.isNotEmpty(), onClick = { onSave(r.toIntOrNull() ?: 0, m.toIntOrNull() ?: 0) }) { Text("Save permanently") } },
        dismissButton = { TextButton(onClose) { Text("Cancel") } }
    )
}
