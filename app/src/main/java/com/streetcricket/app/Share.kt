package com.streetcricket.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun paint(sz: Float, col: Long, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) =
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sz; color = col.toInt(); textAlign = align
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

private fun cut(s: String, n: Int) = if (s.length > n) s.take(n - 1) + "…" else s

/** Draws a professional 1080px-wide scorecard image of a match. */
fun buildCard(st: Store, m: Match): Bitmap {
    val nm = st.nmf
    val inns = listOf(calc(m, 0, nm), calc(m, 1, nm))
    val W = 1080
    val bowlers = inns.map { i ->
        (i.bb.keys + i.br.keys).sortedWith(compareByDescending<String> { i.bw[it] ?: 0 }.thenBy { i.br[it] ?: 0 })
    }
    var est = 700
    inns.forEachIndexed { k, i -> est += 260 + i.P.size * 92 + bowlers[k].size * 64 }
    val bmp = Bitmap.createBitmap(W, est, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    c.drawColor(0xFF0A110E.toInt())
    val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    fill.color = 0xFF15803D.toInt(); c.drawRect(0f, 0f, W.toFloat(), 230f, fill)
    c.drawText("STREET CRICKET", W / 2f, 105f, paint(54f, 0xFFFFFFFF, true, Paint.Align.CENTER))
    val date = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(m.date))
    c.drawText("Match scorecard · $date · ${m.overs} overs", W / 2f, 165f, paint(30f, 0xFFD1FAE5, false, Paint.Align.CENTER))

    val res = result(m, nm)
    fill.color = 0xFF121D18.toInt()
    c.drawRoundRect(RectF(40f, 270f, W - 40f, 500f), 28f, 28f, fill)
    val status = if (m.status == "done") res else "Match in progress"
    c.drawText(status, W / 2f, 345f, paint(if (status.length > 26) 42f else 52f, 0xFF22C55E, true, Paint.Align.CENTER))
    var y = 410f
    inns.forEachIndexed { k, i ->
        if (k == 0 || m.inn == 1) {
            c.drawText(cut(m.tn[bt(m, k)], 20), 80f, y, paint(38f, 0xFFE9F5EE, true))
            c.drawText("${i.runs}/${i.w}  (${ovs(i.legal)} ov)", W - 80f, y, paint(38f, 0xFFE9F5EE, true, Paint.Align.RIGHT))
            y += 56f
        }
    }
    y = 570f
    inns.forEachIndexed { k, i ->
        if (k == 1 && m.inn == 0) return@forEachIndexed
        fill.color = 0xFF1A2B24.toInt()
        c.drawRoundRect(RectF(40f, y, W - 40f, y + 86f), 20f, 20f, fill)
        c.drawText("${m.tn[bt(m, k)]} batting", 70f, y + 56f, paint(36f, 0xFF22C55E, true))
        c.drawText("${i.runs}/${i.w}", W - 70f, y + 56f, paint(36f, 0xFFE9F5EE, true, Paint.Align.RIGHT))
        y += 130f
        val hd = paint(24f, 0xFF86A094)
        val hr = paint(24f, 0xFF86A094, false, Paint.Align.RIGHT)
        c.drawText("BATTER", 50f, y, hd)
        c.drawText("R", 700f, y, hr); c.drawText("B", 800f, y, hr); c.drawText("4s", 900f, y, hr); c.drawText("6s", 1000f, y, hr)
        y += 20f
        val line = Paint().apply { color = 0xFF21352C.toInt(); strokeWidth = 2f }
        i.P.forEachIndexed { j, p ->
            val o = p.out
            val sub = if (o != null) dis(o, nm) else if (j < i.i) "not out" else if (j == i.i) (if (i.done) "not out" else "batting") else "did not bat"
            val common = st.player(p.id)?.common == true
            c.drawText(cut(st.name(p.id), 22) + if (common) " (C)" else "", 50f, y + 40f, paint(34f, 0xFFE9F5EE, true))
            c.drawText(cut(sub, 38), 50f, y + 72f, paint(24f, 0xFF86A094))
            c.drawText(p.runs.toString(), 700f, y + 46f, paint(36f, 0xFF22C55E, true, Paint.Align.RIGHT))
            val g = paint(30f, 0xFFE9F5EE, false, Paint.Align.RIGHT)
            c.drawText(p.balls.toString(), 800f, y + 46f, g)
            c.drawText(p.fours.toString(), 900f, y + 46f, g)
            c.drawText(p.sixes.toString(), 1000f, y + 46f, g)
            y += 92f
            c.drawLine(50f, y - 8f, W - 50f, y - 8f, line)
        }
        c.drawText("Extras (wides): ${i.ex}", 50f, y + 34f, paint(26f, 0xFF86A094))
        y += 70f
        if (bowlers[k].isNotEmpty()) {
            c.drawText("BOWLING (wickets / runs)", 50f, y + 10f, hd); y += 30f
            for (id in bowlers[k]) {
                c.drawText(cut(st.name(id), 24), 50f, y + 40f, paint(32f, 0xFFE9F5EE, true))
                c.drawText("${i.bw[id] ?: 0}/${i.br[id] ?: 0}  (${ovs(i.bb[id] ?: 0)} ov)", W - 50f, y + 40f,
                    paint(32f, 0xFFF59E0B, true, Paint.Align.RIGHT))
                y += 64f
            }
        }
        y += 50f
    }
    c.drawText("Scored with Street Cricket", W / 2f, y + 20f, paint(26f, 0xFF86A094, false, Paint.Align.CENTER))
    return Bitmap.createBitmap(bmp, 0, 0, W, minOf(est, (y + 60f).toInt()))
}

/** Saves the scorecard as a PNG and opens WhatsApp's share screen with the image attached. */
fun shareScorecard(ctx: Context, st: Store, m: Match) {
    val bmp = buildCard(st, m)
    val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
    val f = File(dir, "scorecard_${m.id}.png")
    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val text = "🏏 " + m.tn[0] + " vs " + m.tn[1] + " — " + result(m, st.nmf)
    fun intent(pkg: String?) = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, text)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        if (pkg != null) setPackage(pkg)
    }
    try {
        ctx.startActivity(intent("com.whatsapp"))
    } catch (e: Exception) {
        try {
            ctx.startActivity(intent("com.whatsapp.w4b"))
        } catch (e2: Exception) {
            ctx.startActivity(Intent.createChooser(intent(null), "Share scorecard"))
        }
    }
}
