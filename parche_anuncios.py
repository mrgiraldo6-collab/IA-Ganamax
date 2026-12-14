import sys

KT = "src/MainActivity.kt"
MF = "AndroidManifest.xml"
s = open(KT, encoding="utf-8").read()
m = open(MF, encoding="utf-8").read()

if "iniciarAnuncios" in s and "gms.ads.APPLICATION_ID" in m:
    print("El parche de anuncios ya estaba aplicado.")
    sys.exit(0)

def poner(txt, ancla, nuevo, antes=False):
    if txt.count(ancla) != 1:
        sys.exit("ERROR: no encontré (o hay más de uno): %r. Avísale a Claude." % ancla)
    return txt.replace(ancla, nuevo + ancla if antes else ancla + nuevo)

IMPORTS = """import android.view.ViewGroup
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
"""

FUNCIONES = r'''    // ID de PRUEBA de Google. Cámbialo por el tuyo solo cuando ya veas el anuncio de prueba.
    private val BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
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

'''

s = poner(s, "import android.widget.Toast\n", IMPORTS)
s = poner(s, "        setContentView(rootFrame)\n", "        iniciarAnuncios()\n")
s = poner(s, "    private fun save() {", FUNCIONES, antes=True)
s = poner(s, '        if (rows.isNotEmpty()) c3.addView(tv("Toca una jornada para editarla o borrarla.", 12f, MUTE), lp(top = 8))',
          "\n        colocarBanner()")

if "gms.ads.APPLICATION_ID" not in m:
    META = """        <meta-data
            android:name="com.google.android.gms.ads.APPLICATION_ID"
            android:value="ca-app-pub-3940256099942544~3347511713" />
    """
    m = poner(m, "</application>", META, antes=True)

open(KT, "w", encoding="utf-8").write(s)
open(MF, "w", encoding="utf-8").write(m)
print("Parche de anuncios aplicado (con IDs de prueba de Google).")
