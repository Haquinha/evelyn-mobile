import edge_tts

def gerar(texto, voz, rate, pitch, arquivo):
    edge_tts.Communicate(texto, voz, rate=rate, pitch=pitch,
                         connect_timeout=10, receive_timeout=30).save_sync(arquivo)
