package com.miscuentas

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import android.view.ViewGroup
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("cuentas", Context.MODE_PRIVATE) }
    private var datos = JSONArray()
    private var chatHist = JSONArray()
    private var periodo = "hoy"
    private var vista = "home"
    private var escribiendoChat = false
    private var hayRespuestaNuevaChat = false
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
    private lateinit var rootFrame: FrameLayout
    private lateinit var homeScroll: ScrollView
    private lateinit var content: LinearLayout
    private var fabBtn: TextView? = null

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
        text = label; isAllCaps = false; textSize = 15f; setTextColor(fg)
        background = rd(bg, 20); stateListAnimator = null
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
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        datos = try { JSONArray(prefs.getString("datos", "[]")) } catch (e: Exception) { JSONArray() }
        chatHist = try { JSONArray(prefs.getString("chat_hist", "[]")) } catch (e: Exception) { JSONArray() }
        rootFrame = FrameLayout(this).apply { setBackgroundColor(BG) }
        content = col().apply { setPadding(dp(20), dp(44), dp(20), dp(110)) }
        homeScroll = ScrollView(this).apply { addView(content) }
        rootFrame.addView(homeScroll, FrameLayout.LayoutParams(MATCH, MATCH))
        val fab = TextView(this).apply {
            text = "+"; textSize = 32f; setTextColor(BG); gravity = Gravity.CENTER
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(ACC) }
            elevation = dp(8).toFloat()
            setOnClickListener { abrirRegistro() }
        }
        fabBtn = fab
        rootFrame.addView(fab, FrameLayout.LayoutParams(dp(60), dp(60), Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(22), dp(28)) })
        setContentView(rootFrame)
        iniciarAnuncios()
        actualizarCortesGuardados()
        render()
        if (prefs.getString("nombre", "").isNullOrEmpty() || prefs.getString("plataformas", "").isNullOrEmpty()) {
            pedirNombre()
        } else {
            revisarAvisoCortePeriodico()
            revisarSaludoPorHora()
        }
    }

    override fun onBackPressed() {
        if (vista == "chat") {
            vista = "home"
            render()
        } else {
            super.onBackPressed()
        }
    }

    // ID de PRUEBA de Google. Cámbialo por el tuyo solo cuando ya veas el anuncio de prueba.
    private val BANNER_ID = "ca-app-pub-7390447937302532/2974220372"
    private var adView: AdView? = null
    private var adEstado = "Anuncio: cargando..."

    private fun iniciarAnuncios() {
        MobileAds.initialize(this) {}
        val v = AdView(this)
        v.setAdSize(AdSize.BANNER)
        v.adUnitId = BANNER_ID
        v.adListener = object : AdListener() {
            override fun onAdLoaded() {
                adEstado = "Anuncio: cargado"
                if (vista == "home") render()
            }
            override fun onAdFailedToLoad(e: LoadAdError) {
                adEstado = "Anuncio falló, código ${e.code}: ${e.message}"
                if (vista == "home") render()
            }
        }
        adView = v
        v.loadAd(AdRequest.Builder().build())
    }

    private fun colocarBanner() {
        val v = adView ?: return
        (v.parent as? ViewGroup)?.removeView(v)
        content.addView(v, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16); gravity = Gravity.CENTER_HORIZONTAL })
        content.addView(tv(adEstado, 12f, MUTE).apply { gravity = Gravity.CENTER }, lp(top = 4))
    }

    private fun save() {
        prefs.edit().putString("datos", datos.toString()).apply()
        actualizarCortesGuardados()
    }

    private fun saveChat() { prefs.edit().putString("chat_hist", chatHist.toString()).apply() }

    private fun enPeriodo(fecha: LocalDate, hoy: LocalDate, clavePeriodo: String): Boolean {
        return when (clavePeriodo) {
            "hoy" -> fecha == hoy
            "semana" -> {
                val inicioSemana = hoy.with(DayOfWeek.MONDAY)
                val finSemana = inicioSemana.plusDays(6)
                !fecha.isBefore(inicioSemana) && !fecha.isAfter(finSemana)
            }
            "quincena" -> {
                if (fecha.year != hoy.year || fecha.month != hoy.month) return false
                if (hoy.dayOfMonth <= 15) fecha.dayOfMonth <= 15 else fecha.dayOfMonth >= 16
            }
            "mes" -> fecha.year == hoy.year && fecha.month == hoy.month
            else -> fecha == hoy
        }
    }

    private fun calcularTotalesPeriodo(hoy: LocalDate, clavePeriodo: String): JSONObject {
        var ing = 0.0
        var gas = 0.0
        var h = 0.0
        for (i in 0 until datos.length()) {
            val r = datos.getJSONObject(i)
            val f = LocalDate.parse(r.getString("fecha"))
            if (!enPeriodo(f, hoy, clavePeriodo)) continue
            ing += r.optDouble("ingreso", 0.0)
            h += r.optDouble("horas", 0.0)
            val gs = r.optJSONArray("gastos") ?: JSONArray()
            for (j in 0 until gs.length()) {
                gas += gs.getJSONObject(j).optDouble("monto", 0.0)
            }
        }
        val neto = ing - gas
        val porHora = if (h > 0.0) neto / h else 0.0
        return JSONObject()
            .put("fecha_corte", hoy.toString())
            .put("periodo", clavePeriodo)
            .put("ingresos", ing)
            .put("gastos", gas)
            .put("neto", neto)
            .put("horas", h)
            .put("por_hora", porHora)
    }

    private fun actualizarCortesGuardados() {
        val hoy = LocalDate.now()
        val cortes = JSONObject()
            .put("semanal", calcularTotalesPeriodo(hoy, "semana"))
            .put("quincenal", calcularTotalesPeriodo(hoy, "quincena"))
            .put("mensual", calcularTotalesPeriodo(hoy, "mes"))
        prefs.edit().putString("cortes_guardados", cortes.toString()).apply()
    }

    private fun revisarAvisoCortePeriodico() {
        val hoy = LocalDate.now()
        val ultimoDiaMes = hoy.lengthOfMonth()
        val esDomingo = hoy.dayOfWeek == DayOfWeek.SUNDAY
        val esQuince = hoy.dayOfMonth == 15
        val esFinMes = hoy.dayOfMonth == ultimoDiaMes

        val eventos = mutableListOf<Pair<String, String>>()
        if (esDomingo) {
            val s = calcularTotalesPeriodo(hoy, "semana")
            val hS = s.optDouble("horas", 0.0)
            val xHora = if (hS > 0.0) "${m(s.optDouble("por_hora", 0.0))}/h" else "sin horas"
            eventos.add("Cierre semanal (Domingo)" to "Esta semana llevas neto ${m(s.optDouble("neto", 0.0))} (ingresos ${m(s.optDouble("ingresos", 0.0))}, gastos ${m(s.optDouble("gastos", 0.0))}, ${"%.1f".format(hS)} h, $xHora).")
        }
        if (esQuince) {
            val q = calcularTotalesPeriodo(hoy, "quincena")
            val hQ = q.optDouble("horas", 0.0)
            val xHora = if (hQ > 0.0) "${m(q.optDouble("por_hora", 0.0))}/h" else "sin horas"
            eventos.add("Cierre de quincena (Día 15)" to "Esta quincena llevas neto ${m(q.optDouble("neto", 0.0))} (ingresos ${m(q.optDouble("ingresos", 0.0))}, gastos ${m(q.optDouble("gastos", 0.0))}, ${"%.1f".format(hQ)} h, $xHora).")
        }
        if (esFinMes) {
            val me = calcularTotalesPeriodo(hoy, "mes")
            val hM = me.optDouble("horas", 0.0)
            val xHora = if (hM > 0.0) "${m(me.optDouble("por_hora", 0.0))}/h" else "sin horas"
            eventos.add("Cierre de mes (Último día)" to "Este mes cerraste neto ${m(me.optDouble("neto", 0.0))} (ingresos ${m(me.optDouble("ingresos", 0.0))}, gastos ${m(me.optDouble("gastos", 0.0))}, ${"%.1f".format(hM)} h, $xHora).")
        }
        if (eventos.isEmpty()) return

        val claveHoy = hoy.toString()
        if (prefs.getString("ultimo_aviso_corte", "") == claveHoy) return
        prefs.edit().putString("ultimo_aviso_corte", claveHoy).apply()

        val nombre = (prefs.getString("nombre", "") ?: "").ifEmpty { "parcero" }
        val cuerpo = eventos.joinToString("\n\n") { (titulo, detalle) -> "• $titulo:\n$detalle" }
        val resumenCorto = eventos.joinToString(" | ") { "${it.first}: ${it.second}" }

        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Aviso de cierre para $nombre", 18f, ACC, true))
        box.addView(tv(cuerpo, 14f, INK), lp(top = 10))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        box.addView(pill("Que me diga qué tal voy en el chat", ACC, BG) {
            dlg.dismiss()
            agregarMensajeChat("assistant", "Corte guardado ($hoy): $resumenCorto")
            vista = "chat"
            render()
        }, lp(top = 14))
        box.addView(tv("Listo", 14f, MUTE).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(2))
            setOnClickListener { dlg.dismiss() }
        }, lp(top = 4))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }

    private fun agregarMensajeChat(rol: String, texto: String) {
        val limpio = texto.trim()
        if (limpio.isEmpty()) return
        chatHist.put(JSONObject().put("rol", rol).put("texto", limpio).put("fecha", LocalDate.now().toString()))
        while (chatHist.length() > 80) {
            val nuevo = JSONArray()
            for (i in 1 until chatHist.length()) nuevo.put(chatHist.get(i))
            chatHist = nuevo
        }
        saveChat()
    }

    private fun historialRecienteJson(maxItems: Int = 6): JSONArray {
        val inicio = (chatHist.length() - maxItems).coerceAtLeast(0)
        val arr = JSONArray()
        for (i in inicio until chatHist.length()) {
            val item = chatHist.getJSONObject(i)
            arr.put(JSONObject().put("role", item.optString("rol", "user")).put("text", item.optString("texto", "")))
        }
        return arr
    }

    private fun historialDelDia(): JSONArray {
        val hoy = LocalDate.now().toString()
        val delDia = mutableListOf<JSONObject>()
        for (i in 0 until chatHist.length()) {
            val item = chatHist.getJSONObject(i)
            if (item.optString("fecha") == hoy) delDia.add(item)
        }
        val arr = JSONArray()
        for (item in delDia.takeLast(40)) {
            arr.put(JSONObject().put("role", item.optString("rol", "user")).put("text", item.optString("texto", "")))
        }
        return arr
    }

    private fun tot(desde: LocalDate, hasta: LocalDate): DoubleArray {
        var ing = 0.0; var gas = 0.0; var h = 0.0
        for (i in 0 until datos.length()) {
            val r = datos.getJSONObject(i)
            val f = LocalDate.parse(r.getString("fecha"))
            if (f.isBefore(desde) || f.isAfter(hasta)) continue
            ing += r.optDouble("ingreso", 0.0)
            h += r.optDouble("horas", 0.0)
            val gs = r.optJSONArray("gastos") ?: JSONArray()
            for (j in 0 until gs.length()) gas += gs.getJSONObject(j).optDouble("monto", 0.0)
        }
        return doubleArrayOf(ing, gas, h)
    }

    private fun lin(t: DoubleArray): String {
        val n = t[0] - t[1]
        return "neto ${m(n)}, ing ${m(t[0])}, gas ${m(t[1])}, ${"%.1f".format(t[2])} h" + (if (t[2] > 0) ", ${m(n / t[2])}/h" else "")
    }

    private fun resumenActualTexto(): String {
        val hoy = LocalDate.now()
        val sb = StringBuilder()
        val plats = prefs.getString("plataformas", "") ?: ""
        if (plats.isNotEmpty()) sb.append("PLATAFORMAS: $plats | ")
        sb.append("HOY: ").append(lin(tot(hoy, hoy)))
        val lunes = hoy.with(DayOfWeek.MONDAY)
        sb.append(" | SEMANA ACTUAL (desde el lunes): ").append(lin(tot(lunes, hoy)))
        sb.append(" | SEMANA PASADA: ").append(lin(tot(lunes.minusDays(7), lunes.minusDays(1))))
        val iniQ = if (hoy.dayOfMonth <= 15) hoy.withDayOfMonth(1) else hoy.withDayOfMonth(16)
        sb.append(" | QUINCENA ACTUAL: ").append(lin(tot(iniQ, hoy)))
        val finQAnt = iniQ.minusDays(1)
        val iniQAnt = if (finQAnt.dayOfMonth <= 15) finQAnt.withDayOfMonth(1) else finQAnt.withDayOfMonth(16)
        sb.append(" | QUINCENA ANTERIOR: ").append(lin(tot(iniQAnt, finQAnt)))
        val iniM = hoy.withDayOfMonth(1)
        sb.append(" | MES ACTUAL: ").append(lin(tot(iniM, hoy)))
        sb.append(" | MES PASADO: ").append(lin(tot(iniM.minusMonths(1), iniM.minusDays(1))))
        sb.append(" | DIAS RECIENTES: ")
        for (k in 0..13) {
            val d = hoy.minusDays(k.toLong())
            val t = tot(d, d)
            if (t[0] > 0 || t[1] > 0) {
                sb.append(d.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, es)).append(" ").append(d.dayOfMonth)
                    .append(": ").append(lin(t)).append("; ")
            }
        }
        if (datos.length() > 0) sb.append(" | ULTIMO REGISTRO: ").append(datos.getJSONObject(datos.length() - 1).toString())
        return sb.toString()
    }

    private fun resumenViejo(): String {
        val hoy = LocalDate.now()
        val tHoy = calcularTotalesPeriodo(hoy, "hoy")
        val tSem = calcularTotalesPeriodo(hoy, "semana")
        val tQuin = calcularTotalesPeriodo(hoy, "quincena")
        val tMes = calcularTotalesPeriodo(hoy, "mes")

        val hHoy = tHoy.optDouble("horas", 0.0)
        val hSem = tSem.optDouble("horas", 0.0)
        val hQuin = tQuin.optDouble("horas", 0.0)
        val hMes = tMes.optDouble("horas", 0.0)

        val xHHoy = if (hHoy > 0.0) "${m(tHoy.optDouble("por_hora", 0.0))}/h" else "N/A"
        val xHSem = if (hSem > 0.0) "${m(tSem.optDouble("por_hora", 0.0))}/h" else "N/A"
        val xHQuin = if (hQuin > 0.0) "${m(tQuin.optDouble("por_hora", 0.0))}/h" else "N/A"
        val xHMes = if (hMes > 0.0) "${m(tMes.optDouble("por_hora", 0.0))}/h" else "N/A"

        val plats = prefs.getString("plataformas", "") ?: ""
        val prefPlat = if (plats.isNotEmpty()) "PLATAFORMAS: $plats | " else ""
        return prefPlat +
            "HOY: neto ${m(tHoy.optDouble("neto", 0.0))}, ing ${m(tHoy.optDouble("ingresos", 0.0))}, gas ${m(tHoy.optDouble("gastos", 0.0))}, h ${"%.1f".format(hHoy)}, $xHHoy | " +
            "SEM: neto ${m(tSem.optDouble("neto", 0.0))}, h ${"%.1f".format(hSem)}, $xHSem | " +
            "QUIN: neto ${m(tQuin.optDouble("neto", 0.0))}, h ${"%.1f".format(hQuin)}, $xHQuin | " +
            "MES: neto ${m(tMes.optDouble("neto", 0.0))}, h ${"%.1f".format(hMes)}, $xHMes"
    }

    private fun desc(r: JSONObject): String {
        val gs = r.getJSONArray("gastos")
        val g = (0 until gs.length()).joinToString(", ") { gs.getJSONObject(it).getString("categoria") + " " + m(gs.getJSONObject(it).getDouble("monto")) }
        val h = r.getDouble("horas")
        return r.getString("plataforma") + (if (h > 0) ", %.1f h".format(h) else "") + ", ingreso " + m(r.getDouble("ingreso")) + (if (g.isNotEmpty()) ", $g" else "")
    }

    private fun render() {
        if (vista == "chat") {
            hayRespuestaNuevaChat = false
            fabBtn?.visibility = View.GONE
            homeScroll.visibility = View.GONE
            if (rootFrame.childCount > 2) {
                rootFrame.removeViews(2, rootFrame.childCount - 2)
            }
            rootFrame.addView(buildChatScreen(), FrameLayout.LayoutParams(MATCH, MATCH))
            return
        }
        if (rootFrame.childCount > 2) {
            rootFrame.removeViews(2, rootFrame.childCount - 2)
        }
        homeScroll.visibility = View.VISIBLE
        fabBtn?.visibility = View.VISIBLE
        content.removeAllViews()
        val hoy = LocalDate.now()
        val nombre = prefs.getString("nombre", "") ?: ""
        val head = LinearLayout(this)
        val hc = col()
        hc.addView(tv(hoy.format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", es)).replaceFirstChar { it.uppercase() }, 14f, MUTE))
        hc.addView(tv(if (nombre.isEmpty()) "Hola" else "Hola, $nombre", 26f, INK, true))
        head.addView(hc, LinearLayout.LayoutParams(0, WRAP, 1f))
        val textoBtnChat = when {
            escribiendoChat -> "Chat..."
            hayRespuestaNuevaChat -> "Chat •"
            else -> "Chat"
        }
        val bgBtnChat = if (hayRespuestaNuevaChat) IN else ACC
        head.addView(tv(textoBtnChat, 15f, BG, true).apply {
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = rd(bgBtnChat, 18)
            setOnClickListener { vista = "chat"; hayRespuestaNuevaChat = false; render() }
        }, LinearLayout.LayoutParams(WRAP, WRAP).apply { rightMargin = dp(8) })
        head.addView(tv("⚙", 24f, MUTE).apply { setPadding(dp(10), dp(6), dp(4), dp(6)); setOnClickListener { ajustes() } })
        content.addView(head, lp())

        val tabs = LinearLayout(this)
        for ((k, l) in listOf("hoy" to "Hoy", "semana" to "Semana", "quincena" to "Quincena", "mes" to "Mes")) {
            val on = periodo == k
            tabs.addView(tv(l, 13f, if (on) BG else MUTE, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(9), 0, dp(9)); background = rd(if (on) ACC else CARD, 20)
                setOnClickListener { periodo = k; render() }
            }, LinearLayout.LayoutParams(0, WRAP, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
        }
        content.addView(tabs, lp(top = 16))

        var ing = 0.0; var gas = 0.0; var h = 0.0
        val pl = mutableMapOf<String, Double>()
        val ca = mutableMapOf<String, Double>()
        val rows = mutableListOf<Pair<Int, JSONObject>>()
        for (i in datos.length() - 1 downTo 0) {
            val r = datos.getJSONObject(i)
            val f = LocalDate.parse(r.getString("fecha"))
            if (!enPeriodo(f, hoy, periodo)) continue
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
        val porHoraStr = if (h > 0.0) "${m(neto / h)} / h" else "Sin horas"
        val hero = col().apply { setPadding(dp(18), dp(18), dp(18), dp(18)); background = rd(CARD, 24) }
        hero.addView(tv("Ganancia neta", 14f, MUTE))
        hero.addView(tv(m(neto), 44f, if (neto < 0) OUT else INK, true))
        hero.addView(tv("Por hora: $porHoraStr  •  %.1f h".format(h), 14f, ACC, true), lp(top = 4))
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
            val row = col().apply { setPadding(0, dp(10), 0, dp(4)); setOnClickListener { opcionesJornada(i) } }
            row.addView(tv(LocalDate.parse(r.getString("fecha")).format(DateTimeFormatter.ofPattern("d MMM", es)), 13f, MUTE))
            row.addView(tv(desc(r), 15f))
            c3.addView(row, lp())
        }
        if (rows.isNotEmpty()) c3.addView(tv("Toca una jornada para editarla o borrarla.", 12f, MUTE), lp(top = 8))
        colocarBanner()
    }

    private fun opcionesJornada(i: Int) {
        if (i !in 0 until datos.length()) return
        AlertDialog.Builder(this@MainActivity)
            .setTitle("Jornada")
            .setItems(arrayOf("Editar", "Borrar")) { _, which ->
                if (which == 0) editarJornada(i) else confirmarBorrar(i)
            }.show()
    }

    private fun editarJornada(i: Int) {
        val r = datos.getJSONObject(i)
        val gs = r.optJSONArray("gastos") ?: JSONArray()
        val primerGasto = if (gs.length() > 0) gs.getJSONObject(0) else JSONObject()
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Editar jornada", 18f, INK, true))
        val fEt = campo("Fecha (AAAA-MM-DD)", r.optString("fecha", LocalDate.now().toString()))
        val pEt = campo("Plataforma", r.optString("plataforma", "Otra"))
        val hEt = campo("Horas", r.optDouble("horas", 0.0).toString())
        val iEt = campo("Ingreso", r.optDouble("ingreso", 0.0).toInt().toString())
        val cEt = campo("Categoría gasto (ej. gasolina)", primerGasto.optString("categoria", "gasolina"))
        val gEt = campo("Monto gasto", primerGasto.optDouble("monto", 0.0).toInt().toString())
        box.addView(fEt, lp(top = 10)); box.addView(pEt, lp(top = 8)); box.addView(hEt, lp(top = 8))
        box.addView(iEt, lp(top = 8)); box.addView(cEt, lp(top = 8)); box.addView(gEt, lp(top = 8))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        box.addView(pill("Guardar cambios", ACC, BG) {
            val fechaStr = try { LocalDate.parse(fEt.text.toString().trim()).toString() } catch (e: Exception) { r.optString("fecha", LocalDate.now().toString()) }
            val platStr = pEt.text.toString().trim().ifEmpty { "Otra" }.take(20)
            val horasVal = hEt.text.toString().replace(",", ".").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val ingVal = iEt.text.toString().replace(".", "").replace(",", "").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val catStr = cEt.text.toString().trim().lowercase().ifEmpty { "otro" }
            val gastoVal = gEt.text.toString().replace(".", "").replace(",", "").trim().toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val nuevosGastos = JSONArray()
            if (gastoVal > 0.0) {
                nuevosGastos.put(JSONObject().put("categoria", catStr).put("monto", gastoVal))
            }
            val actualizado = JSONObject()
                .put("fecha", fechaStr)
                .put("plataforma", platStr)
                .put("horas", horasVal)
                .put("ingreso", ingVal)
                .put("gastos", nuevosGastos)
            datos.put(i, actualizado)
            save()
            dlg.dismiss()
            render()
        }, lp(top = 14))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }

    private fun confirmarBorrar(i: Int) {
        AlertDialog.Builder(this@MainActivity).setTitle("¿Borrar esta jornada?")
            .setPositiveButton("Borrar") { _, _ -> datos.remove(i); save(); render() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun entender(t: String, ok: (JSONArray, String?) -> Unit, fail: (String) -> Unit) {
        val url = prefs.getString("url", "") ?: ""
        val tok = prefs.getString("tok", "") ?: ""
        if (url.isEmpty() || tok.isEmpty()) { fail("Primero pon la dirección y la clave en Ajustes (el engranaje de arriba)."); return }
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 120000
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("Connection", "close")
                c.setRequestProperty("x-app-token", tok)
                val payload = JSONObject()
                    .put("text", t)
                    .put("today", LocalDate.now().toString())
                    .put("resumen", resumenActualTexto())
                    .put("nombre", prefs.getString("nombre", "") ?: "")
                    .put("plataformas", prefs.getString("plataformas", "") ?: "")
                c.outputStream.use { it.write(payload.toString().toByteArray()) }
                val code = c.responseCode
                val body = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code !in 200..299) throw Exception(if (code == 401) "La clave o la dirección no coinciden." else "Error $code: " + body.take(140))
                val respObj = JSONObject(body)
                val regs = respObj.optJSONArray("registros") ?: JSONArray()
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
                val nota = respObj.optString("mensaje_mentor", respObj.optString("reply", "")).trim().ifEmpty { null }
                runOnUiThread { ok(out, nota) }
            } catch (e: Exception) {
                runOnUiThread { fail(e.message ?: "Error de conexión") }
            }
        }.start()
    }

    private fun enviarChat(mensaje: String, ok: (String, JSONObject?) -> Unit, fail: (String) -> Unit) {
        val url = prefs.getString("url", "") ?: ""
        val tok = prefs.getString("tok", "") ?: ""
        if (url.isEmpty() || tok.isEmpty()) { fail("Primero pon la dirección y la clave en Ajustes (el engranaje de arriba)."); return }
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.requestMethod = "POST"; c.doOutput = true; c.connectTimeout = 10000; c.readTimeout = 120000
                c.setRequestProperty("content-type", "application/json")
                c.setRequestProperty("Connection", "close")
                c.setRequestProperty("x-app-token", tok)
                val payload = JSONObject()
                    .put("mode", "chat")
                    .put("text", mensaje)
                    .put("today", LocalDate.now().toString())
                    .put("resumen", resumenActualTexto())
                    .put("nombre", prefs.getString("nombre", "") ?: "")
                    .put("plataformas", prefs.getString("plataformas", "") ?: "")
                    .put("history", historialDelDia())
                c.outputStream.use { it.write(payload.toString().toByteArray()) }
                val code = c.responseCode
                val body = (if (code in 200..299) c.inputStream else c.errorStream).bufferedReader().readText()
                if (code !in 200..299) throw Exception(if (code == 401) "La clave o la dirección no coinciden." else "Error $code: " + body.take(140))
                val obj = JSONObject(body)
                val reply = obj.optString("reply", obj.optString("mensaje_mentor", obj.optString("message", ""))).trim()
                if (reply.isEmpty()) throw Exception("El servidor respondió vacío en modo chat.")
                val prop = obj.optJSONObject("propuesta") ?: obj.optJSONObject("accion_propuesta")
                runOnUiThread { ok(reply, prop) }
            } catch (e: Exception) {
                runOnUiThread { fail(e.message ?: "Error de conexión") }
            }
        }.start()
    }

    private fun guardarDesdeChat(prop: JSONObject) {
        val tipo = prop.optString("tipo", prop.optString("accion", "registrar"))
        val platDef = (prefs.getString("plataformas", "") ?: "").split(",").map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "Otra"
        val fechaStr = try { LocalDate.parse(prop.optString("fecha")).toString() } catch (e: Exception) { LocalDate.now().toString() }
        val platStr = prop.optString("plataforma", platDef).trim().ifEmpty { platDef }.take(20)
        val horasVal = prop.optDouble("horas", 0.0).coerceAtLeast(0.0)
        val ingVal = prop.optDouble("ingreso", 0.0).coerceAtLeast(0.0)
        val gastosArr = JSONArray()
        val rawGastos = prop.optJSONArray("gastos")
        if (rawGastos != null) {
            for (j in 0 until rawGastos.length()) {
                val g = rawGastos.getJSONObject(j)
                val mo = g.optDouble("monto", 0.0).coerceAtLeast(0.0)
                if (mo > 0.0) gastosArr.put(JSONObject().put("categoria", g.optString("categoria", "otro").lowercase()).put("monto", mo))
            }
        } else {
            val gMonto = prop.optDouble("gasto", prop.optDouble("monto_gasto", 0.0)).coerceAtLeast(0.0)
            if (gMonto > 0.0) {
                val gCat = prop.optString("categoria", prop.optString("categoria_gasto", "otro")).lowercase().ifEmpty { "otro" }
                gastosArr.put(JSONObject().put("categoria", gCat).put("monto", gMonto))
            }
        }
        if (ingVal <= 0.0 && gastosArr.length() == 0 && horasVal <= 0.0) return
        val nuevoReg = JSONObject()
            .put("fecha", fechaStr)
            .put("plataforma", platStr)
            .put("horas", horasVal)
            .put("ingreso", ingVal)
            .put("gastos", gastosArr)
        if (tipo == "editar_ultimo" && datos.length() > 0) {
            datos.put(datos.length() - 1, nuevoReg)
        } else {
            datos.put(nuevoReg)
        }
        save()
    }

    private fun buildChatScreen(): LinearLayout {
        val screen = col().apply {
            setBackgroundColor(BG)
            setPadding(dp(16), dp(40), dp(16), dp(14))
        }

        val top = LinearLayout(this).apply { gravity = Gravity.CENTER_VERTICAL }
        val btnVolver = tv("← Volver", 15f, ACC, true).apply {
            setPadding(0, dp(6), dp(14), dp(6))
            setOnClickListener { vista = "home"; render() }
        }
        val btnBorrar = tv("Borrar", 13f, MUTE).apply {
            setPadding(dp(8), dp(6), dp(4), dp(6))
            setOnClickListener {
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("¿Borrar conversación guardada?")
                    .setPositiveButton("Borrar") { _, _ -> chatHist = JSONArray(); escribiendoChat = false; hayRespuestaNuevaChat = false; saveChat(); render() }
                    .setNegativeButton("Cancelar", null).show()
            }
        }
        top.addView(btnVolver)
        top.addView(tv("Chat", 22f, INK, true), LinearLayout.LayoutParams(0, WRAP, 1f))
        top.addView(btnBorrar)
        screen.addView(top, lp())

        val msgsBox = col().apply { setPadding(0, dp(8), 0, dp(12)) }
        if (chatHist.length() == 0) {
            msgsBox.addView(tv("Aún no hay mensajes guardados. Escríbele abajo para hablar o anotar tu jornada.", 14f, MUTE), lp(top = 12))
        } else {
            for (i in 0 until chatHist.length()) {
                val mItem = chatHist.getJSONObject(i)
                val esUsuario = mItem.optString("rol", "user") == "user"
                val burbuja = col().apply {
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                    background = rd(if (esUsuario) 0xFF23323E.toInt() else CARD, 16)
                }
                burbuja.addView(tv(if (esUsuario) "Tú" else "Asistente", 12f, if (esUsuario) ACC else IN, true))
                burbuja.addView(tv(mItem.optString("texto", ""), 15f, INK), lp(top = 4))
                msgsBox.addView(burbuja, lp(top = 10))
            }
        }

        val chatScroll = ScrollView(this).apply { addView(msgsBox) }
        screen.addView(chatScroll, LinearLayout.LayoutParams(MATCH, 0, 1f).apply { topMargin = dp(8) })
        chatScroll.post { chatScroll.fullScroll(View.FOCUS_DOWN) }

        val dock = col().apply {
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rd(CARD, 20)
        }
        val estadoEscribiendo = tv("Escribiendo...", 13f, ACC, true).apply {
            visibility = if (escribiendoChat) View.VISIBLE else View.GONE
            setPadding(dp(4), 0, dp(4), dp(4))
        }
        dock.addView(estadoEscribiendo, lp())

        val rowInput = LinearLayout(this).apply { gravity = Gravity.BOTTOM }
        val entrada = campo("Escríbele aquí...").apply {
            minLines = 1
            maxLines = 4
            gravity = Gravity.CENTER_VERTICAL
        }
        val btnEnviar = pill("Enviar", ACC, BG) {}
        btnEnviar.setOnClickListener {
            val texto = entrada.text.toString().trim()
            if (texto.isEmpty()) return@setOnClickListener
            agregarMensajeChat("user", texto)
            entrada.setText("")
            escribiendoChat = true
            render()
            enviarChat(texto, { respuesta, propSugerida ->
                if (propSugerida != null) {
                    guardarDesdeChat(propSugerida)
                }
                agregarMensajeChat("assistant", respuesta)
                escribiendoChat = false
                if (vista != "chat") {
                    hayRespuestaNuevaChat = true
                }
                if (vista == "chat") render()
            }, { err ->
                agregarMensajeChat("assistant", "No pude responder ahorita: $err")
                escribiendoChat = false
                if (vista != "chat") {
                    hayRespuestaNuevaChat = true
                }
                if (vista == "chat") render()
            })
        }
        rowInput.addView(entrada, LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) })
        rowInput.addView(btnEnviar, LinearLayout.LayoutParams(WRAP, WRAP))
        dock.addView(rowInput, lp())

        screen.addView(dock, lp(top = 8))
        return screen
    }

    private fun abrirRegistro() {
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Cuéntame tu jornada", 18f, INK, true))
        val et = campo("Ej: hoy inDrive de 2 a 8, hice 120 mil, gasolina 25 mil").apply { minLines = 3; gravity = Gravity.TOP }
        box.addView(et, lp(top = 12))
        val st = tv("", 14f, MUTE)
        box.addView(st, lp(top = 10))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        val b1 = pill("Registrar", ACC, BG) {}
        b1.setOnClickListener {
            val t = et.text.toString().trim()
            if (t.isEmpty()) return@setOnClickListener
            st.text = "Anotando..."; st.setTextColor(MUTE); b1.isEnabled = false
            entender(t, { out, nota ->
                for (i in 0 until out.length()) datos.put(out.getJSONObject(i))
                save()
                agregarMensajeChat("user", "Jornada registrada: $t")
                if (nota != null) {
                    agregarMensajeChat("assistant", nota)
                }
                dlg.dismiss()
                render()
            }, { e -> st.text = e; st.setTextColor(OUT); b1.isEnabled = true })
        }
        box.addView(b1, lp(top = 14))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        dlg.show()
    }

    private fun pedirNombre() {
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Hola, ¿cómo te llamas?", 18f, INK, true))
        val et = campo("Tu nombre", prefs.getString("nombre", "") ?: "")
        box.addView(et, lp(top = 12))
        box.addView(tv("¿Con qué plataforma o servicio trabajas?", 15f, MUTE, true), lp(top = 12))
        val opciones = listOf("inDrive", "Uber", "DiDi", "Rappi", "Domicilios / Mensajeros", "Tienda")
        val guardadas = (prefs.getString("plataformas", "") ?: "").split(",").map { it.trim().lowercase() }.toSet()
        val checks = mutableListOf<CheckBox>()
        for (op in opciones) {
            val cb = CheckBox(this).apply {
                text = op; setTextColor(INK); textSize = 14f
                isChecked = guardadas.contains(op.lowercase())
            }
            checks.add(cb)
            box.addView(cb, lp(top = 2))
        }
        val extraEt = campo("Otra plataforma o servicio (opcional)", "")
        box.addView(extraEt, lp(top = 8))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        box.addView(pill("Continuar", ACC, BG) {
            val elegidas = checks.filter { it.isChecked }.map { it.text.toString() }.toMutableList()
            val extra = extraEt.text.toString().trim()
            if (extra.isNotEmpty()) elegidas.add(extra)
            val platsStr = elegidas.joinToString(", ")
            prefs.edit()
                .putString("nombre", et.text.toString().trim())
                .putString("plataformas", platsStr)
                .apply()
            dlg.dismiss()
            render()
            revisarAvisoCortePeriodico()
            revisarSaludoPorHora()
        }, lp(top = 14))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }

    private fun revisarSaludoPorHora() {
        val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val franja = when {
            hora in 6..11 -> "manana"
            hora in 12..15 -> "mediodia"
            hora in 16..21 -> "tarde"
            else -> return
        }
        val claveHoy = "${LocalDate.now()}_$franja"
        if (prefs.getString("ultima_franja_saludo", "") == claveHoy) return
        prefs.edit().putString("ultima_franja_saludo", claveHoy).apply()

        val nombre = (prefs.getString("nombre", "") ?: "").ifEmpty { "parcero" }
        val plats = (prefs.getString("plataformas", "") ?: "").ifEmpty { "tu servicio" }
        val mensaje = when (franja) {
            "manana" -> if (hora >= 9) {
                "Hola $nombre, ya son las $hora:00. ¿Cómo vas arrancando hoy en $plats?"
            } else {
                "Buenos días $nombre, listo para moverte en $plats."
            }
            "mediodia" -> "Hola $nombre, ya es mediodía. ¿Vas a almorzar y recargar para seguir en la tarde en $plats?"
            else -> "Hola $nombre, ya cayó la tarde. ¿Cómo nos fue hoy en $plats? Anota cómo vas para ver el cierre."
        }
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Chequeo del día", 18f, INK, true))
        box.addView(tv(mensaje, 15f, INK), lp(top = 10))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        box.addView(pill("Abrir chat", ACC, BG) { dlg.dismiss(); vista = "chat"; render() }, lp(top = 14))
        box.addView(pill("Registrar jornada", CARD, INK) { dlg.dismiss(); abrirRegistro() }, lp(top = 8))
        box.addView(tv("Cerrar", 14f, MUTE).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(10), 0, dp(2))
            setOnClickListener { dlg.dismiss() }
        }, lp(top = 4))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }

    private fun ajustes() {
        val box = col().apply { setPadding(dp(20), dp(20), dp(20), dp(16)) }
        box.addView(tv("Ajustes", 18f, INK, true))
        val n = campo("Tu nombre", prefs.getString("nombre", "") ?: "")
        val pl = campo("Plataformas / servicios", prefs.getString("plataformas", "") ?: "")
        val u = campo("Dirección del Worker", prefs.getString("url", "") ?: "")
        val t = campo("Clave de la app (APP_TOKEN)", prefs.getString("tok", "") ?: "")
        box.addView(n, lp(top = 12)); box.addView(pl, lp(top = 8)); box.addView(u, lp(top = 8)); box.addView(t, lp(top = 8))
        val dlg = AlertDialog.Builder(this@MainActivity).setView(box).create()
        box.addView(pill("Guardar", ACC, BG) {
            prefs.edit()
                .putString("nombre", n.text.toString().trim())
                .putString("plataformas", pl.text.toString().trim())
                .putString("url", u.text.toString().trim())
                .putString("tok", t.text.toString().trim())
                .apply()
            dlg.dismiss(); render()
        }, lp(top = 14))
        box.addView(pill("Copiar respaldo de datos", BG, ACC) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("ganamax_respaldo", datos.toString()))
            Toast.makeText(this@MainActivity, "Respaldo copiado al portapapeles", Toast.LENGTH_SHORT).show()
        }, lp(top = 8))
        dlg.window?.setBackgroundDrawable(rd(CARD, 24))
        dlg.show()
    }
}
