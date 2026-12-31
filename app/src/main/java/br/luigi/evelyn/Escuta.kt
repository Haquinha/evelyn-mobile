package br.luigi.evelyn

import android.app.*
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.compose.runtime.*
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import org.vosk.android.StorageService

private val NOME = Regex("\\b([eé]v[ae]?l[iy]n[ea]?|evelyn|é vê lin|everlyn|everline|é velin|é veli)\\b", RegexOption.IGNORE_CASE)

class Escuta : Service(), RecognitionListener {
    companion object {
        var ligada by mutableStateOf(false)
        var mudo by mutableStateOf(false)
        var ativa: Escuta? = null
        fun alternarMudo() { ativa?.mutar(!mudo) }
    }
    private var modelo: Model? = null
    private var mic: SpeechService? = null
    private var esperando = 0L

    private val relogio = android.os.Handler(android.os.Looper.getMainLooper())
    private var volumeAntes = -1
    private var volumeNosso = -1
    private var parada = 0

    private val audio get() = getSystemService(android.media.AudioManager::class.java)

    // Depois de 6 s sem tarefa nem fala, volta ao volume de antes
    private val devolver = object : Runnable {
        override fun run() {
            parada = if (Agente.ocupada || Voz.tocando()) 0 else parada + 1
            if (parada < 6 && ativa != null) relogio.postDelayed(this, 1000) else restaurarVolume()
        }
    }

    private fun subirVolume() {
        val musica = android.media.AudioManager.STREAM_MUSIC
        val atual = audio.getStreamVolume(musica)
        val minimo = audio.getStreamMaxVolume(musica) * 3 / 10
        if (volumeAntes < 0) {
            if (atual >= minimo) return
            volumeAntes = atual
            volumeNosso = minimo
            runCatching { audio.setStreamVolume(musica, minimo, 0) }
        }
        parada = 0
        relogio.removeCallbacks(devolver)
        relogio.postDelayed(devolver, 4000)
    }

    // Se você mexeu no volume nesse meio tempo, fica como você deixou
    private fun restaurarVolume() {
        relogio.removeCallbacks(devolver)
        val musica = android.media.AudioManager.STREAM_MUSIC
        if (volumeAntes >= 0 && audio.getStreamVolume(musica) == volumeNosso)
            runCatching { audio.setStreamVolume(musica, volumeAntes, 0) }
        volumeAntes = -1
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        when (i?.action) {
            "mudo" -> mutar(!mudo)
            "sair" -> stopSelf()
            else -> if (ativa == null) {
                ativa = this; ligada = true; mudo = false
                Agente.carregar(this)
                startForeground(1, aviso("Carregando…"), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                StorageService.unpack(this, "model-pt", "model",
                    { m: Model -> if (ativa == this) { modelo = m; if (!mudo) ouvir() } },
                    { e -> Agente.erro = "Modelo de voz: ${e.message}"; stopSelf() })
            }
        }
        return START_NOT_STICKY
    }

    private fun aviso(texto: String): Notification {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("escuta", "Escuta", NotificationManager.IMPORTANCE_LOW))
        fun acao(nome: String, a: String) = Notification.Action.Builder(null, nome,
            PendingIntent.getService(this, a.hashCode(), Intent(this, Escuta::class.java).setAction(a),
                PendingIntent.FLAG_IMMUTABLE)).build()
        return Notification.Builder(this, "escuta")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("Evelyn").setContentText(texto).setOngoing(true)
            .addAction(acao(if (mudo) "Desmutar" else "Mutar", "mudo"))
            .addAction(acao("Desligar", "sair"))
            .build()
    }

    private fun avisar(texto: String) = getSystemService(NotificationManager::class.java).notify(1, aviso(texto))

    private fun ouvir() {
        val m = modelo ?: return
        try {
            mic = SpeechService(Recognizer(m, 16000f), 16000f).also { it.startListening(this) }
            avisar("Ouvindo: diga “Evelyn…”")
        } catch (e: Exception) { Agente.erro = "Microfone: ${e.message}"; stopSelf() }
    }

    private fun soltar() { mic?.stop(); mic?.shutdown(); mic = null }

    fun mutar(valor: Boolean) {
        mudo = valor; esperando = 0
        soltar()
        if (valor) avisar("Microfone mutado") else ouvir()
        Controle.ativo?.marcarMudo(valor)
    }

    override fun onResult(h: String?) {
        val dito = JSONObject(h ?: return).optString("text")
        if (dito.isBlank() || Voz.tocando()) return
        avisar("Ouvi: $dito")
        val achou = NOME.find(dito)
        val agora = System.currentTimeMillis()
        if (Agente.ocupada) {
            if (achou != null && Regex("\\b(para|cancela)\\b").containsMatchIn(dito)) Agente.parar()
            return
        }
        val pedido = when {
            achou != null -> dito.substring(achou.range.last + 1).trim()
            agora < esperando -> dito
            else -> return
        }
        subirVolume()
        if (pedido.isEmpty()) {
            esperando = agora + 10000; avisar("Pode falar…")
            Voz.falar(this, listOf("Oi?", "Que foi?", "Hmm?", "Fala.", "Tô ouvindo.", "Manda.", "Diz logo.", "Chamou?").random()) {}
        }
        else { esperando = 0; avisar("Pedido: $pedido"); Agente.enviar(this, pedido) }
    }

    override fun onPartialResult(h: String?) {}
    override fun onFinalResult(h: String?) {}
    override fun onTimeout() {}
    override fun onError(e: Exception?) { Agente.erro = "Escuta: ${e?.message}"; stopSelf() }

    override fun onDestroy() {
        restaurarVolume()
        soltar(); ativa = null; ligada = false; mudo = false
        Controle.ativo?.marcarMudo(false)
        super.onDestroy()
    }
}
