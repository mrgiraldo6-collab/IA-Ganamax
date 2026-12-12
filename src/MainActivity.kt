package com.miscuentas

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cuentas", Context.MODE_PRIVATE) }
    private var datos = JSONArray()
    private var pend = JSONArray()
    private var periodo = "hoy"
    private val cop = NumberFormat.getCurrencyInstance(Locale("es", "CO")).apply { maximumFractionDigits = 0 }
    private lateinit var hero: TextView
    private lateinit var sub: TextView
    private lateinit var txt: EditText
    private lateinit var msg: TextView
    private lateinit var pendBox: LinearLayout
    private lateinit var pendTxt: TextView
    private lateinit var stats: TextView

    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()
    private fun m(n: Double): String = cop.format(n)
    private fun tv(size: Float, bold: Boolean = false) = TextView(this).apply {
        textSize = size
        setTextColor(0xFFEEF2F4.toInt())
        if (bold) setTypeface(null, Typeface.BOLD)
    }
    private fun btn(label: String, f: () -> Unit) = Button(this).apply { text = label; setOnClickListener { f() } }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        datos = try { JSONArray(prefs.getString("datos", "[]")) } catch (e: Exception) { JSONArray() }
        val bg = 0xFF0F1418.toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(36), dp(16), dp(24))
            setBackgroundColor(bg)
        }
        root.addView(tv(18f, true).apply { text = "Mis cuentas" })
        val tabs = LinearLayout(this)
        for ((k, l) in listOf("hoy" to "Hoy", "semana" to "7 días", "mes" to "Este mes")) {
            tabs.addView(btn(l) { periodo = k; render() }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        root.addView(tabs)
        hero = tv(40f, true)
        sub = tv(14f)
        root.addView(hero)
        root.addView(sub)
        txt = EditText(this).apply {
            hint = "Ej: hoy inDrive de 2 a 8, hice 120 mil, gasolina 25 mil"
            minLines = 3
            setTextColor(0xFFEEF2F4.toInt())
            setHintTextColor(0xFF93A1AB.toInt())
        }
        root.addView(txt)
        root.addView(btn("Registrar jornada") { enviar() })
        msg = tv(14f)
        root.addView(msg)
        pendBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        pendTxt = tv(15f)
        pendBox.addView(pendTxt)
        pendBox.addView(btn("Guardar") { guardar() })
        pendBox.addView(btn("Descartar") { pend = JSONArray(); render() })
        root.addView(pendBox)
        stats = tv(15f)
        root.addView(stats)
        root.addView(btn("Borrar último registro") {
            if (datos.length() > 0) { datos.remove(datos.length() - 1); save(); render() }
        })
        root.addView(btn("Ajustes") { ajustes() })
        setContentView(ScrollView(this).apply { setBackgroundColor(bg); addView(root) })
        render()
    }

    private fun save() { prefs.edit().putString("datos", datos.toString()).apply() }

    private fun desc(r: JSONObject): String {
        val gs = r.getJSONArray("gastos")
        val g = (0 until gs.length()).joinToString(", ") { gs.getJSONObject(it).getString("categoria") + " " + m(gs.getJSONObject(it).getDouble("monto")) }
        return r.getString("plataforma") + ", " + r.getDouble("horas") + " h, ingreso " + m(r.getDouble("ingreso")) + (if (g.isNotEmpty()) ", $g" else "")
    }

    private fun render() {
        val hoy = LocalDate.now()
        var ing = 0.0; var gas = 0.0; var h = 0.0
        val pl = mutableMapOf<String, Double>()
        val ca = mutableMapOf<String, Double>()
        val lines = StringBuilder()
        for (i in datos.length() - 1 downTo 0) {
            val r = datos.getJSONObject(i)
            val f = LocalDate.parse(r.getString("fecha"))
            val ok = when (periodo) {
                "hoy" -> f == hoy
                "mes" -> f.year == hoy.year && f.month == hoy.month
                else -> !f.isBefore(hoy.minusDays(6)) && !f.isAfter(hoy)
            }
            if (!ok) continue
            val gi = r.getDouble("ingreso")
            ing += gi
            h += r.getDouble("horas")
            val p = r.getString("plataforma")
            if (gi > 0) pl[p] = (pl[p] ?: 0.0) + gi
            val gs = r.getJSONArray("gastos")
            for (j in 0 until gs.length()) {
                val g = gs.getJSONObject(j)
                val c = g.getString("categoria")
                gas += g.getDouble("monto")
                ca[c] = (ca[c] ?: 0.0) + g.getDouble("monto")
            }
            lines.append(f.toString()).append(": ").append(desc(r)).append("\n")
        }
        val neto = ing - gas
        hero.text = m(neto)
        hero.setTextColor(if (neto < 0) 0xFFFF7A66.toInt() else 0xFFEEF2F4.toInt())
        sub.text = "Ingresos " + m(ing) + ", gastos " + m(gas) + (if (h > 0) ", %.1f h, %s por hora".format(h, m(neto / h)) else "")
        pendBox.visibility = if (pend.length() > 0) View.VISIBLE else View.GONE
        val ps = StringBuilder("Entendí esto, ¿lo guardo?\n")
        for (i in 0 until pend.length()) ps.append(pend.getJSONObject(i).getString("fecha")).append(": ").append(desc(pend.getJSONObject(i))).append("\n")
        pendTxt.text = ps.toString()
        val sb = StringBuilder("\nIngresos por plataforma\n")
        if (pl.isEmpty()) sb.append("Aún no hay ingresos en este periodo.\n")
        for ((k, v) in pl) sb.append(k).append(": ").append(m(v)).append("\n")
        sb.append("\nGastos por categoría\n")
        if (ca.isEmpty()) sb.append("Aún no hay gastos en este periodo.\n")
        for ((k, v) in ca.entries.sortedByDescending { it.value }) sb.append(k).append(": ").append(m(v)).append("\n")
        sb.append("\nRegistros\n").append(if (lines.isEmpty()) "Escribe tu primera jornada arriba.\n" else lines.toString())
        stats.text = sb.toString()
    }

    private fun enviar() {
        val t = txt.text.toString().trim()
        if (t.isEmpty()) return
        val url = prefs.getString("url", "") ?: ""
        val tok = prefs.getString("tok", "") ?: ""
        if (url.isEmpty() || tok.isEmpty()) { msg.text = "Primero pon la dirección y la clave en Ajustes."; return }
        msg.text = "Entendiendo..."
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.requestMethod = "POST"
                c.doOutput = true
                c.connectTimeout = 15000
                c.readTimeout = 60000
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
                runOnUiThread { pend = out; msg.text = ""; render() }
            } catch (e: Exception) {
                runOnUiThread { msg.text = e.message ?: "Error de conexión" }
            }
        }.start()
    }

    private fun guardar() {
        for (i in 0 until pend.length()) datos.put(pend.getJSONObject(i))
        pend = JSONArray()
        save()
        txt.setText("")
        render()
    }

    private fun ajustes() {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(10), dp(20), 0) }
        val u = EditText(this).apply { hint = "Dirección del Worker"; setText(prefs.getString("url", "")) }
        val t = EditText(this).apply { hint = "Clave de la app (APP_TOKEN)"; setText(prefs.getString("tok", "")) }
        box.addView(u)
        box.addView(t)
        AlertDialog.Builder(this).setTitle("Ajustes").setView(box)
            .setPositiveButton("Guardar") { _, _ ->
                prefs.edit().putString("url", u.text.toString().trim()).putString("tok", t.text.toString().trim()).apply()
            }
            .setNegativeButton("Cancelar", null).show()
    }
}
