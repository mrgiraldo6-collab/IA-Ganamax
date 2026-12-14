import os, sys

KT = "src/MainActivity.kt"
MF = "AndroidManifest.xml"
MODO_ARCHIVO = "modo_anuncios.txt"

APP_PRUEBA = "ca-app-pub-3940256099942544~3347511713"
BANNER_PRUEBA = "ca-app-pub-3940256099942544/6300978111"
APP_REAL = "ca-app-pub-7390447937302532~5361223910"
BANNER_REAL = "ca-app-pub-7390447937302532/2974220372"

if not os.path.exists(MODO_ARCHIVO):
    print("No hay modo_anuncios.txt: los IDs de anuncios no se tocan.")
    sys.exit(0)

modo = open(MODO_ARCHIVO, encoding="utf-8").read().strip().lower()
if modo not in ("real", "prueba"):
    sys.exit("ERROR: modo_anuncios.txt debe decir 'real' o 'prueba'.")

s = open(KT, encoding="utf-8").read()
m = open(MF, encoding="utf-8").read()

origen = (APP_PRUEBA, BANNER_PRUEBA) if modo == "real" else (APP_REAL, BANNER_REAL)
destino = (APP_REAL, BANNER_REAL) if modo == "real" else (APP_PRUEBA, BANNER_PRUEBA)

if destino[0] in m and destino[1] in s:
    print("Los anuncios ya estaban en modo '%s'." % modo)
    sys.exit(0)
if origen[0] not in m or origen[1] not in s:
    sys.exit("ERROR: no encontré los IDs a cambiar. ¿Ya aplicaste parche_anuncios.py? Avísale a Claude.")

m = m.replace(origen[0], destino[0])
s = s.replace(origen[1], destino[1])
open(KT, "w", encoding="utf-8").write(s)
open(MF, "w", encoding="utf-8").write(m)
print("Anuncios cambiados a modo '%s'." % modo)
