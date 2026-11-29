#!/usr/bin/env python3
"""
Diagnóstico BYD Yuan Pro via ADB.
Descobre se o painel de instrumentos aparece como um display Android
secundário (requisito para espelhar a tela da central nele).

Uso:  python3 diagnostico_painel.py
Requer: adb no PATH e o carro conectado (adb devices deve listar o aparelho).
Gera: relatorio_painel.txt  -> envie o conteúdo para o Claude.
"""
import re
import subprocess
import sys

OUT = []


def adb(*args, timeout=30):
    try:
        r = subprocess.run(["adb", *args], capture_output=True, text=True, timeout=timeout)
        return (r.stdout + r.stderr).strip()
    except FileNotFoundError:
        print("ERRO: 'adb' não encontrado no PATH.")
        sys.exit(1)
    except subprocess.TimeoutExpired:
        return "(timeout)"


def secao(titulo, conteudo):
    bloco = f"\n===== {titulo} =====\n{conteudo}\n"
    print(bloco)
    OUT.append(bloco)


secao("adb devices", adb("devices", "-l"))

for prop in ["ro.product.model", "ro.product.brand", "ro.build.version.release",
             "ro.build.version.sdk", "ro.product.cpu.abi", "ro.build.fingerprint"]:
    secao(f"getprop {prop}", adb("shell", "getprop", prop))

dump = adb("shell", "dumpsys", "display", timeout=60)

# Linhas resumidas de cada display lógico
resumo = [l.strip() for l in dump.splitlines()
          if re.search(r"Display \d+:|mDisplayId=|DisplayInfo\{|mBaseDisplayInfo|FLAG_|type |uniqueId", l)]
secao("dumpsys display (resumo)", "\n".join(resumo[:80]))

secao("SurfaceFlinger displays", adb("shell", "dumpsys", "SurfaceFlinger", "--display-id"))
secao("Janelas por display", adb("shell", "dumpsys", "window", "displays", timeout=60)[:6000])
secao("Features de display/cluster",
      adb("shell", "pm", "list", "features") + "\n" +
      adb("shell", "pm", "list", "packages", "|", "grep", "-i", "-E", "cluster|meter|instrument|dashboard|byd|dilink"))
secao("Overlay/segundo display simulado permitido?",
      adb("shell", "settings", "get", "global", "overlay_display_devices"))

with open("relatorio_painel.txt", "w", encoding="utf-8") as f:
    f.write("".join(OUT))

print("\nPronto. Relatório salvo em relatorio_painel.txt")
