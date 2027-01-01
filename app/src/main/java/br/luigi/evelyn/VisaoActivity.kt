package br.luigi.evelyn

import androidx.compose.ui.graphics.toArgb
import br.luigi.evelyn.ui.EvelynCores
import android.Manifest
import android.content.pm.PackageManager
import android.graphics.*
import android.os.Bundle
import android.util.Base64
import android.widget.*
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.*

/** Modo visão: a foto só é tirada quando você pergunta, e nunca é salva. */
class VisaoActivity : ComponentActivity() {
    companion object {
        var ativa: VisaoActivity? = null
            private set
    }

    private val escopo = MainScope()
    private var pedido: Job? = null
    private var ocupada = false
    private var vez = 0
    private var camera: LifecycleCameraController? = null
    private lateinit var previa: PreviewView
    private lateinit var resposta: TextView
    private val qualidades = listOf("baixa" to 768, "média" to 1280, "alta" to 1600)

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val p = getSharedPreferences("evelyn", 0)
        val lavanda = EvelynCores.VioletaClaro.toArgb()
        previa = PreviewView(this)
        resposta = TextView(this).apply { setTextColor(EvelynCores.Texto.toArgb()); textSize = 15f; setPadding(16, 12, 16, 12) }
        val campo = EditText(this).apply {
            hint = "Pergunte sobre o que a câmera vê"; setTextColor(EvelynCores.Texto.toArgb()); setHintTextColor(EvelynCores.TextoSecundario.toArgb())
        }
        val barra = LinearLayout(this)
        fun botao(nome: String, acao: (Button) -> Unit) = barra.addView(Button(this).apply {
            text = nome; setTextColor(lavanda); setBackgroundColor(EvelynCores.SuperficieSecundaria.toArgb()); setOnClickListener { acao(this) }
        })
        botao("Perguntar") {
            analisar(campo.text.toString().ifBlank { "O que você está vendo?" }); campo.setText("")
        }
        botao("Ler texto") { analisar("Leia o texto visível.") }
        botao("Descrever") { analisar("Descreva este ambiente.") }
        botao("Virar") {
            camera?.let { c ->
                val nova = if (c.cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                if (c.hasCamera(nova)) c.cameraSelector = nova
            }
        }
        botao("Qualidade: " + qualidades[p.getInt("foto", 1)].first) { bt ->
            val i = (p.getInt("foto", 1) + 1) % 3
            p.edit().putInt("foto", i).apply(); bt.text = "Qualidade: " + qualidades[i].first
        }
        botao("Parar") { vez++; pedido?.cancel(); ocupada = false; resposta.text = "Parado." }
        botao("Fechar") { finish() }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(16, 80, 16, 24); setBackgroundColor(EvelynCores.Fundo.toArgb())
            addView(TextView(context).apply { text = "● Câmera ativa"; setTextColor(lavanda); textSize = 16f })
            addView(previa, LinearLayout.LayoutParams(-1, 0, 3f))
            addView(ScrollView(context).apply { addView(resposta) }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(campo)
            addView(HorizontalScrollView(context).apply { addView(barra) })
        })
        ativa = this
        if (checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) ligar()
        else requestPermissions(arrayOf(Manifest.permission.CAMERA), 1)
    }

    override fun onRequestPermissionsResult(codigo: Int, nomes: Array<String>, r: IntArray) {
        super.onRequestPermissionsResult(codigo, nomes, r)
        if (r.firstOrNull() == PackageManager.PERMISSION_GRANTED) ligar() else resposta.text = "Sem permissão de câmera."
    }

    private fun ligar() {
        camera = LifecycleCameraController(this).also {
            it.setEnabledUseCases(CameraController.IMAGE_CAPTURE)
            it.bindToLifecycle(this)
            previa.controller = it
        }
    }

    // Saiu da tela, a câmera fecha
    override fun onStop() { super.onStop(); finish() }

    override fun onDestroy() {
        vez++; escopo.cancel(); camera?.unbind()
        if (ativa == this) ativa = null
        super.onDestroy()
    }

    fun analisar(pergunta: String) {
        if (ocupada) return
        val c = camera ?: run { resposta.text = "A câmera ainda não abriu."; return }
        val p = getSharedPreferences("evelyn", 0)
        val chave = p.getString("chave", "").orEmpty()
        if (chave.isBlank()) { resposta.text = "Falta a chave da IA nas configurações."; return }
        ocupada = true
        val minha = ++vez
        resposta.text = "Olhando…"
        try {
            c.takePicture(ContextCompat.getMainExecutor(this), object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    // se você tocou em Parar, a foto é descartada sem ser enviada
                    if (minha != vez) { image.close(); return }
                    val giro = image.imageInfo.rotationDegrees
                    val bruta = image.toBitmap()
                    image.close()
                    pedido = escopo.launch {
                        try {
                            val r = withContext(Dispatchers.IO) {
                                val lado = qualidades[p.getInt("foto", 1)].second
                                val escala = minOf(1f, lado.toFloat() / maxOf(bruta.width, bruta.height))
                                val foto = Bitmap.createBitmap(bruta, 0, 0, bruta.width, bruta.height,
                                    Matrix().apply { postScale(escala, escala); postRotate(giro.toFloat()) }, true)
                                val bytes = ByteArrayOutputStream().also { foto.compress(Bitmap.CompressFormat.JPEG, 80, it) }.toByteArray()
                                olhar(chave, p.getString("modelo", "gemini-flash-latest")!!,
                                    p.getString("persona", "").orEmpty().ifBlank { "Você é Evelyn." } + Memoria.contexto(),
                                    pergunta, Base64.encodeToString(bytes, Base64.NO_WRAP))
                            }
                            ensureActive()
                            resposta.text = r
                            Agente.dizer(applicationContext, "[câmera] $pergunta", r)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            resposta.text = "Não consegui analisar: ${e.message}"
                        } finally {
                            if (minha == vez) ocupada = false
                        }
                    }
                }
                override fun onError(e: ImageCaptureException) { ocupada = false; resposta.text = "Falha na câmera: ${e.message}" }
            })
        } catch (e: Exception) { ocupada = false; resposta.text = "A câmera não está pronta: ${e.message}" }
    }
}
