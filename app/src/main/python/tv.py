import asyncio, threading
from androidtvremote2 import AndroidTVRemote, InvalidAuth

_loop = asyncio.new_event_loop()
threading.Thread(target=_loop.run_forever, daemon=True).start()
_r = None
_host = None
_ligado = False

async def _novo(host, pasta):
    global _r, _host, _ligado
    if _r:
        _r.disconnect()
    _ligado = False
    _r = AndroidTVRemote("Evelyn", pasta + "/tv_cert.pem", pasta + "/tv_key.pem", host, loop=_loop)
    _host = host
    await _r.async_generate_cert_if_missing()

async def _conectar():
    global _ligado
    await _r.async_connect()
    _r.keep_reconnecting()
    _ligado = True

async def _parear(host, pasta):
    await _novo(host, pasta)
    await _r.async_start_pairing()

async def _codigo(codigo):
    await _r.async_finish_pairing(codigo)
    await _conectar()

async def _comando(host, pasta, tipo, valor):
    if _r is None or _host != host or not _ligado:
        await _novo(host, pasta)
        await _conectar()
    if tipo == "tecla":
        _r.send_key_command(valor)
    elif tipo == "texto":
        _r.send_text(valor)
    else:
        _r.send_launch_app_command(valor)

def _rodar(c):
    global _ligado
    try:
        asyncio.run_coroutine_threadsafe(c, _loop).result(20)
        return "ok"
    except InvalidAuth:
        _ligado = False
        return "a TV pede pareamento: escreva conectar tv"
    except Exception as e:
        _ligado = False
        return "falhou: " + (str(e) or type(e).__name__)

def parear(host, pasta): return _rodar(_parear(host, pasta))
def codigo(c): return _rodar(_codigo(c)) if _r else "escreva conectar tv primeiro"
def comando(host, pasta, tipo, valor): return _rodar(_comando(host, pasta, tipo, valor))
