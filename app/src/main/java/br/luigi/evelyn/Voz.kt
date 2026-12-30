package br.luigi.evelyn

import android.content.Context
import android.media.MediaPlayer
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import kotlinx.coroutines.*
import java.io.File

object Voz {
    private val escopo = MainScope()
    private var tarefa: Job? = null
    private var player: MediaPlayer? = null

    fun tocando() = player?.isPlaying == true

    fun parar() {
        tarefa?.cancel()
        player?.release()
        player = null
    }

    fun falar(ctx: Context, texto: String, reserva: () -> Unit) {
        parar()
        val p = ctx.getSharedPreferences("evelyn", 0)
        tarefa = escopo.launch {
            try {
                val arquivo = File.createTempFile("fala", ".mp3", ctx.cacheDir)
                withContext(Dispatchers.IO) {
                    if (!Python.isStarted()) Python.start(AndroidPlatform(ctx))
                    Python.getInstance().getModule("tts").callAttr(
                        "gerar", texto,
                        p.getString("voz", "pt-BR-FranciscaNeural"),
                        p.getString("rate", "+0%"),
                        p.getString("pitch", "+0Hz"),
                        arquivo.absolutePath
                    )
                }
                player = MediaPlayer().apply {
                    setDataSource(arquivo.absolutePath)
                    setOnCompletionListener { arquivo.delete() }
                    prepare()
                    start()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Agente.erro = "Edge TTS falhou, usei a voz do celular"
                reserva()
            }
        }
    }
}
