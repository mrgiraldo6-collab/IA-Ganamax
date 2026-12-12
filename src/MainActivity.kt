package com.miscuentas

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cuentas", Context.MODE_PRIVATE) }
    private var datos = JSONArray()
    private var pend = JSONArray()
    private var periodo = "hoy"
    private val cop = NumberFormat.getCurrencyInstance(Locale("es", "CO")).apply { maximumFractionDigits = 0 }
    private val es = Locale("es", "CO")
    private val BG = 0xFF0F1418.toInt()
    private val CARD = 0xFF182027.toInt()
    private val INK = 0xFFEEF2F4.toInt()
    private val MUTE = 0xFF93A1AB.toInt()
    private val ACC = 0xFFF5B700.toInt()
    private val IN = 0xFF33C9B3.toInt()
    private val OUT = 0xFFFF7A66.toInt()
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private lateinit var content: LinearLayout

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun m(n: Double): String = cop.format(n)
    private fun rd(c: Int, r: Int = 14) = GradientDrawable().apply { setColor(c); cornerRadius = dp(r).toFloat() }
    private fun col() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun lp(h: Int = WRAP, top: Int = 0) = LinearLayout.LayoutParams(MATCH, h).apply { topMargin = dp(top) }
    private fun tv(t: String, size: Float, color: Int = INK, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun pill(label: String, bg: Int, fg: Int, f: () -> Unit) = Button(this).apply {
        text = label; isAllCaps = false; textSize = 16f; setTextColor(fg)
        background = rd(bg, 24); stateListAnimator = null
        setOnClickListener { f() }
    }
    private fun campo(hint: String, valor: String = "") = EditText(this).apply {
        this.hint = hint; setText(valor); setTextColor(INK); setHintTextColor(MUTE)
        background = rd(BG, 14); setPadding(dp(14), dp(12), dp(14), dp(12))
    }
    private fun bar(frac: Double, color: Int): View {
        val w = frac.coerceIn(0.03, 1.0).toFloat()
        val row = LinearLayout(this).apply { background = rd(0xFF26323B.toInt(), 4) }
        row.addView(View(this).apply { background = rd(color, 4) }, LinearLayout.LayoutParams(0, dp(6), w))
        row.addView(View(this), LinearLayout.LayoutParams(0, dp(6), 1f - w))
        return row
    }
    private fun card(title: String): LinearLayout {
        val c = col().apply { setPadding(dp(16), dp(14), dp(16), dp(14)); background = rd(CARD, 20) }
        c.addView(tv(title, 15f, MUTE, true))
        content.addView(c, lp(top = 12))
        return c
    }
    private fun fila(p: LinearLayout, izq: String, der: String, color: Int, frac: Double) {
        val r = LinearLayout(this)
        r.addView(tv(izq, 15f), LinearLayout.LayoutParams(0, WRAP, 1f))
        r.addView(tv(der, 15f, color, true))
        p.addView(r, lp(top = 10))
        p.addView(bar(frac, color), lp(h = dp(6), top = 4))
    }
    private fun chip(label: String, valor: String, color: Int): LinearLayout {
        val c = col().apply { setPadding(dp(12), dp(10), dp(12), dp(10)); background = rd(BG, 14) }
        c.addView(tv(label, 13f, MUTE))
        c.addView(tv(valor, 17f, color, true))
        return c
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        datos = try { JSONArray(prefs.getString("datos", "[]")) } catch (e: Exception) { JSONArray() }
        val frame = FrameLayout(this).apply { setBackgroundColor(BG) }
        content = col().apply { setPadding(dp(20), dp(44), dp(20), dp(110)) }
        frame.addView(ScrollView(this).apply { addView(content) })
        val fab = TextView(this).apply {
            text = "+"; textSize = 32f; setTextColor(BG); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACC) }
            elevation = dp(8).toFloat()
            setOnClickListener { abrirRegistro() }
        }
        frame.addView(fab, FrameLayout.LayoutParams(dp(60), dp(60), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(22), dp(28)) })
        setContentView(frame)
        render()
        if (prefs.getString("nombre", "").isNullOrEmpty()) pedirNombre()
    }

    private fun save() { prefs.edit().putString("datos", datos.toString()).apply() }

    private fun desc(r: JSONObject): String {
        val gs = r.getJSONArray("gastos")
        val g = (0 until gs.length()).joinToString(", ") { gs.getJSONObject(it).getString("categoria") + " " + m(gs.getJSONObject(it).getDouble("monto")) }
        val h = r.getDouble("horas")
        return r.getString("plataforma") + (if (h > 0) ", %.1f h".format(h) else "") + ", ingreso " + m(r.getDouble("ingreso")) + (if (g.isNotEmpty()) ", $g" else "")
    }

    private fun render() {
        content.removeAllViews()
        val hoy = LocalDate.now()
        val nombre = prefs.getString("nombre", "") ?: ""
        val head = LinearLayout(this)
        val hc = col()
        hc.addView(tv(hoy.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", es)).replaceFirstChar { it.uppercase() }, 14f, MUTE))
        hc.addView(tv(if (nombre.isEmpty()) "Hola" else "Hola, $nombre", 26f, INK, true))
        head.addView(hc, LinearLayout.LayoutParams(0, WRAP, 1f))
        head.addView(tv("⚙", 24f, MUTE).apply { setPadding(dp(12), dp(6), dp(4), dp(6)); setOnClickListener { ajustes() } })
        content.addView(head, lp())

        val tabs = LinearLayout(this)
        for ((k, l) in listOf("hoy" to "Hoy", "semana" to "7 días", "mes" to "Este mes")) {
            val on = periodo == k
            tabs.addView(tv(l, 14f, if (on) BG else MUTE, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(10)); background = rd(if (on) ACC else CARD, 20)
                setOnClickListener { periodo = k; render() }
            }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        content.addView(tabs, lp(top = 16))

        var ing = 0.0; var gas = 0.0; var h = 0.0
        val pl = mutableMapOf<String, Double>()
        val ca = mutableMapOf<String, Double>()
        val rows = mutableListOf<Pair<Int, JSONObject>>()
        for (i in datos.length() - 1 downTo 0) {
            val r = datos.getJSONObject(i)
            val f = LocalDate.parse(r.getString("fecha"))
            val ok = when (periodo) {
                "hoy" -> f == hoy
                "mes" -> f.year == hoy.year && f.month == hoy.month
                else -> !f.isBefore(hoy.minusDays(6)) && !f.isAfter(hoy)
            }
            if (!ok) continue
            rows.add(i to r)
            val gi = r.getDouble("ingreso")
            ing += gi; h += r.getDouble("horas")
            val p = r.getString("plataforma")
            if (gi > 0) pl[p] = (pl[p] ?: 0.0) + gi
            val gs = r.getJSONArray("gastos")
            for (j in 0 until gs.length()) {
                val g = gs.getJSONObject(j)
                val c = g.getString("categoria")
                gas += g.getDouble("monto")
                ca[c] = (ca[c] ?: 0.0) + g.getDouble("monto")
            }
        }
        val neto = ing - gas
        val hero = col().apply { setPadding(dp(18), dp(18), dp(18), dp(18)); background = rd(CARD, 24) }
        hero.addView(tv("Ganancia neta", 14f, MUTE))
        hero.addView(tv(m(neto), 44f, if (neto < 0) OUT else INK, true))
        if (h > 0) hero.addView(tv("%.1f h trabajadas, %s por hora".format(h, m(neto / h)), 14f, MUTE))
        val chips = LinearLayout(this)
        chips.addView(chip("Ingresos", m(ing), IN), LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(6) })
        chips.addView(chip("Gastos", m(gas), OUT), LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = dp(6) })
        hero.addView(chips, lp(top = 14))
        content.addView(hero, lp(top = 14))

        val c1 = card("Ingresos por plataforma")
        if (pl.isEmpty()) c1.addView(tv("Aún no hay ingresos en este periodo.", 15f, MUTE), lp(top = 8))
        val maxI = pl.values.maxOrNull() ?: 1.0
        for ((k, v) in pl.entries.sortedByDescending { it.value }) fila(c1, k, m(v), IN, v / maxI)

        val c2 = card("Gastos por categoría")
        if (ca.isEmpty()) c2.addView(tv("Aún no hay gastos en este periodo.", 15f, MUTE), lp(top = 8))
        val maxG = ca.values.maxOrNull() ?: 1.0
        for ((k, v) in ca.entries.sortedByDescending { it.value }) fila(c2, k, m(v), OUT, v / maxG)

        val c3 = card("Jornadas")
        if (rows.isEmpty()) c3.addView(tv("Toca + para registrar tu primera jornada.", 15f, MUTE), lp(top = 8))
        for ((i, r) in rows) {
            val row = col().apply { setPadding(0, dp(10), 0, dp(4)); setOnClickListener { confirmarBorrar(i) } }
            row.addView(tv(LocalDate.parse(r.getString("fecha")).format(DateTimeFormatter.ofPattern("d MMM", es)), 13f, MUTE))
            row.addView(tv(desc(r), 15f))
            c3.addView(row, lp())
        }
        if (rows.isNotEmpty()) c3.addView(tv("Toca una jornada para borrarla.", 12f, MUTE), lp(top = 8))
    }

    private fun confirmarBorrar(i: Int) {
        AlertDialog.Builder(this).setTitle("¿Borrar esta jornada?")
            .setPositiveButton("Borrar") { _, _ -> datos.remove(i); save(); render() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun entender(t: String, ok: (JSONArray) -> Unit, fail: (String) -> Unit) {
        val url = prefs.getString("url", "") ?: ""
        val tok = prefs.getString("tok", "") ?: ""
        if (url.isEmpty() || tok.isEmpty()) { fail("Primero pon la dirección y la clave en Ajustes (el engranaje de arriba)."); return }
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 15000; c.readTimeout = 60000
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("x-app-token", tok)
                c.outputStream.use { it.write(JSONObject().put("text", t).put("today", LocalDate.now().toString()).toString().toByteArray()) }
                val code = c.responseCode
                val body = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code !in 200..299) throw Exception(if (code == 401) "La clave o la dirección no coinciden." else "Error $code: " + body.take(140))
                val regs = JSONObject(body).getJSONArray("registros")
                val out = JSONArray()
                for (i in 0 until regs.length()) {
                    val r = regs.getJSONObject(i)
                    val ing = r.optDouble("ingreso", 0.0).coerceAtLeast(0.0)
                    val gs = JSONArray()
                    val rg = r.optJSONArray("gastos") ?: JSONArray()
                    for (j in 0 until rg.length()) {
                        val g = rg.getJSONObject(j)
                        val mo = g.optDouble("monto", 0.0).coerceAtLeast(0.0)
                        if (mo > 0) gs.put(JSONObject().put("categoria", g.optString("categoria", "otro").lowercase()).put("monto", mo))
                    }
                    if (ing <= 0 && gs.length() == 0) continue
                    val f = try { LocalDate.parse(r.optString("fecha")).toString() } catch (e: Exception) { LocalDate.now().toString() }
                    out.put(JSONObject().put("fecha", f).put("plataforma", r.optString("plataforma", "Otra").take(20))
                        .put("horas", r.optDouble("horas", 0.0).coerceAtLeast(0.0)).put("ingreso", ing).put("gastos", gs))
                }
                if (out.length() == 0) throw Exception("No encontré montos. Di cuánto ganaste o gastaste.")
                runOnUiThread { ok(out) }
            } catch (e: Exception) {
                runOnUiThread { fail(e.message ?: "Error de conexión") }
            }
        }.start()
    }

    private fun abrirRegistro() {
        pend = JSONArray()
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Cuéntame tu jornada", 18f, INK, true))
        val et = campo("Ej: hoy inDrive de 2 a 8, hice 120 mil, gasolina 25 mil").apply { minLines = 3; gravity = Gravity.TOP }
        box.addView(et, lp(top = 12))
        val st = tv("", 14f, MUTE)
        box.addView(st, lp(top = 10))
        val dlg = AlertDialog.Builder(this).setView(box).create()
        val b1 = pill("Registrar", ACC, BG) {}
        val b2 = pill("Corregir", CARD, INK) {}
        b2.visibility = View.GONE
        b2.setOnClickListener {
            pend = JSONArray(); et.visibility = View.VISIBLE
            st.text = ""; st.textSize = 14f; st.setTextColor(MUTE)
            b1.text = "Registrar"; b2.visibility = View.GONE
        }
        b1.setOnClickListener {
            if (pend.length() == 0) {
                val t = et.text.toString().trim()
                if (t.isEmpty()) return@setOnClickListener
                st.text = "Entendiendo..."; st.setTextColor(MUTE); b1.isEnabled = false
                entender(t, { out ->
                    pend = out
                    et.visibility = View.GONE
                    val sb = StringBuilder("Entendí esto:\n")
                    for (i in 0 until out.length()) sb.append("• ").append(desc(out.getJSONObject(i))).append("\n")
                    st.text = sb.toString().trim(); st.setTextColor(INK); st.textSize = 16f
                    b1.text = "Guardar"; b1.isEnabled = true; b2.visibility = View.VISIBLE
                }, { e -> st.text = e; st.setTextColor(OUT); b1.isEnabled = true })
            } else {
                for (i in 0 until pend.length()) datos.put(pend.getJSONObject(i))
                pend = JSONArray(); save(); dlg.dismiss(); render()
            }
        }
        box.addView(b1, lp(top = 14))
        box.addView(b2, lp(top = 6))
        dlg.setOnDismissListener { pend = JSONArray() }
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dlg.show()
    }

    private fun pedirNombre() {
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Hola, ¿cómo te llamas?", 18f, INK, true))
        val et = campo("Tu nombre")
        box.addView(et, lp(top = 12))
        val dlg = AlertDialog.Builder(this).setView(box).create()
        box.addView(pill("Continuar", ACC, BG) {
            prefs.edit().putString("nombre", et.text.toString().trim()).apply(); dlg.dismiss(); render()
        }, lp(top = 14))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }

    private fun ajustes() {
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Ajustes", 18f, INK, true))
        val n = campo("Tu nombre", prefs.getString("nombre", "") ?: "")
        val u = campo("Dirección del Worker", prefs.getString("url", "") ?: "")
        val t = campo("Clave de la app (APP_TOKEN)", prefs.getString("tok", "") ?: "")
        box.addView(n, lp(top = 12)); box.addView(u, lp(top = 8)); box.addView(t, lp(top = 8))
        val dlg = AlertDialog.Builder(this).setView(box).create()
        box.addView(pill("Guardar", ACC, BG) {
            prefs.edit().putString("nombre", n.text.toString().trim()).putString("url", u.text.toString().trim())
                .putString("tok", t.text.toString().trim()).apply()
            dlg.dismiss(); render()
        }, lp(top = 14))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }
}
