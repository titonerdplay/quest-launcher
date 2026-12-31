"""Programa de Windows do Meu Launcher: acha o Quest (cabo ou Wi-Fi) e abre o painel."""
import json
import os
import shutil
import socket
import subprocess
import sys
import time
import urllib.request
import zipfile

import webview

PACOTE = "com.titoproductions.launcher"
PASTA = os.path.join(os.environ.get("LOCALAPPDATA", os.path.expanduser("~")), "MeuQuest")
CONFIG = os.path.join(PASTA, "config.json")
PORTA_CABO = 18080
ADB_URL = "https://dl.google.com/android/repository/platform-tools-latest-windows.zip"


def ler():
    try:
        with open(CONFIG, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return {}


def gravar(**novo):
    os.makedirs(PASTA, exist_ok=True)
    dados = {**ler(), **novo}
    with open(CONFIG, "w", encoding="utf-8") as f:
        json.dump(dados, f)


def achar_adb():
    local = os.path.join(PASTA, "platform-tools", "adb.exe")
    return local if os.path.exists(local) else shutil.which("adb")


def baixar_adb():
    os.makedirs(PASTA, exist_ok=True)
    arquivo = os.path.join(PASTA, "platform-tools.zip")
    urllib.request.urlretrieve(ADB_URL, arquivo)
    with zipfile.ZipFile(arquivo) as z:
        z.extractall(PASTA)
    os.remove(arquivo)
    return achar_adb()


def adb(*args):
    programa = achar_adb()
    if not programa:
        return 1, "sem adb"
    r = subprocess.run([programa, *args], capture_output=True, text=True, timeout=40,
                       creationflags=getattr(subprocess, "CREATE_NO_WINDOW", 0))
    return r.returncode, (r.stdout + r.stderr).strip()


def responde(base):
    try:
        abridor = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        with abridor.open(base + "/", timeout=2) as r:
            return b"Meu Launcher" in r.read()
    except OSError:
        return False


def tem_cabo():
    codigo, saida = adb("devices")
    return codigo == 0 and any(l.endswith("\tdevice") for l in saida.splitlines())


def por_cabo():
    if not tem_cabo() or adb("-d", "forward", f"tcp:{PORTA_CABO}", "tcp:8080")[0] != 0:
        return None
    base = f"http://127.0.0.1:{PORTA_CABO}"
    if responde(base):
        return base
    # o cabo permite abrir o launcher sem por o oculos
    adb("-d", "shell", "am", "start", "-n", f"{PACOTE}/.MainActivity")
    for _ in range(6):
        time.sleep(1)
        if responde(base):
            return base
    return None


def por_wifi():
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    s.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
    s.settimeout(1.5)
    alvos = {"255.255.255.255"}
    try:
        for ip in socket.gethostbyname_ex(socket.gethostname())[2]:
            alvos.add(ip.rsplit(".", 1)[0] + ".255")
    except OSError:
        pass
    try:
        for _ in range(3):
            for alvo in alvos:
                try:
                    s.sendto(b"MEULAUNCHER?", (alvo, 8081))
                except OSError:
                    pass
            try:
                resposta, origem = s.recvfrom(64)
                if resposta == b"MEULAUNCHER!":
                    return f"http://{origem[0]}:8080"
            except OSError:
                pass
    finally:
        s.close()
    ultimo = ler().get("ultimo")
    return ultimo if ultimo and responde(ultimo) else None


class Api:
    """O que a pagina pode pedir ao programa. So acoes fixas."""

    def __init__(self):
        self._janela = None

    def _abrir(self, base):
        if not base.startswith("http://127."):
            gravar(ultimo=base)
        self._janela.load_url(base + "/#k=" + ler().get("chave", ""))
        return ""

    def procurar(self):
        base = por_cabo() or por_wifi()
        return self._abrir(base) if base else "Não achei o Quest. Confira se ele está ligado e acordado."

    def cabo(self):
        try:
            if not achar_adb():
                baixar_adb()
            if not tem_cabo():
                return "Ligue o cabo e toque em Permitir no Quest (depuração USB). Depois tente de novo."
            base = por_cabo()
            return self._abrir(base) if base else "O cabo funciona, mas o launcher não respondeu. Abra ele no Quest."
        except Exception as e:
            return f"Falha no cabo: {e}"

    def endereco(self, ip):
        base = f"http://{ip.strip()}:8080"
        return self._abrir(base) if responde(base) else "Esse endereço não respondeu."

    def salvar(self, chave):
        if isinstance(chave, str) and 10 < len(chave) < 100:
            gravar(chave=chave)

    def liberar(self):
        try:
            if not achar_adb():
                baixar_adb()
            if not tem_cabo():
                return "Ligue o cabo USB, toque em Permitir no Quest e clique de novo."
            erros = []
            for permissao in ("MANAGE_EXTERNAL_STORAGE", "REQUEST_INSTALL_PACKAGES"):
                codigo, saida = adb("-d", "shell", "appops", "set", "--uid", PACOTE, permissao, "allow")
                if codigo != 0 or "rror" in saida:
                    erros.append(f"{permissao}: {saida}")
            codigo, saida = adb("-d", "shell", "pm", "grant", PACOTE, "android.permission.WRITE_SECURE_SETTINGS")
            if codigo != 0 or "rror" in saida or "xception" in saida:
                erros.append(f"WRITE_SECURE_SETTINGS: {saida}")
            return "\n".join(erros) if erros else "Permissões liberadas."
        except Exception as e:
            return f"Falhou: {e}"


INICIO = """<!doctype html><meta charset="utf-8"><style>
body{margin:0;font:15px "Segoe UI",sans-serif;background:#0b0e14;color:#e8eef7;text-align:center}
div{max-width:460px;margin:14vh auto;background:#121722;padding:34px;border-radius:18px}
h1{color:#4fc3f7;font-size:24px}button,input{font:inherit;color:inherit;background:#1a2130;border:0;border-radius:22px;padding:11px 18px;margin:4px;cursor:pointer}
#estado{color:#ffca28;min-height:44px}</style>
<div><h1>Meu Launcher</h1><p id="estado">Procurando o Quest…</p>
<button onclick="ir('procurar')">Procurar de novo</button><button onclick="ir('cabo')">Usar cabo USB</button>
<p><input id="ip" placeholder="ou digite o IP do Quest"><button onclick="ir('endereco',ip.value)">Ir</button></p></div>
<script>
async function ir(acao,arg){
  estado.textContent=acao==='cabo'?'Conectando pelo cabo (na primeira vez baixa a ferramenta do Google)…':'Procurando o Quest…';
  estado.textContent=await(arg===undefined?pywebview.api[acao]():pywebview.api[acao](arg));
}
window.addEventListener('pywebviewready',()=>ir('procurar'));
</script>"""


def main():
    webview.settings["ALLOW_DOWNLOADS"] = True
    if "--teste" in sys.argv:
        return
    api = Api()
    api._janela = webview.create_window("Meu Launcher", html=INICIO, js_api=api,
                                        width=1150, height=760, background_color="#0b0e14")
    webview.start(private_mode=False, storage_path=os.path.join(PASTA, "navegador"))


if __name__ == "__main__":
    main()
