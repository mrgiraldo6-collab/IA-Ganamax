import sys

RUTA = "src/MainActivity.kt"
s = open(RUTA, encoding="utf-8").read()

if "historialDelDia" in s:
    print("El parche ya estaba aplicado. No hay nada que cambiar.")
    sys.exit(0)

NUEVO = r'''    private fun historialDelDia(): JSONArray {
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

'''

def reemplazar(a, b, veces=1):
    global s
    n = s.count(a)
    if n != veces:
        sys.exit("ERROR: no encontré '%s' (aparece %d veces, esperaba %d). Avísale a Claude." % (a, n, veces))
    s = s.replace(a, b)

reemplazar("readTimeout = 18000", "readTimeout = 120000", 2)
reemplazar('.put("history", historialRecienteJson(6))', '.put("history", historialDelDia())')
reemplazar("    private fun resumenActualTexto(): String {", NUEVO + "    private fun resumenViejo(): String {")

open(RUTA, "w", encoding="utf-8").write(s)
print("Parche aplicado: chat con memoria del día, resumen completo y 120 s de espera.")
