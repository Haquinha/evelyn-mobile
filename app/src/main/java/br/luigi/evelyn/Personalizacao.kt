package br.luigi.evelyn

import androidx.compose.ui.graphics.toArgb
import br.luigi.evelyn.ui.EvelynCores
import android.app.Activity
import android.content.Intent
import android.graphics.*
import android.os.Bundle
import android.widget.*
import java.io.File

class Personalizacao : Activity() {
    private val p by lazy { getSharedPreferences("evelyn", 0) }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val tela = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(48, 96, 48, 96); setBackgroundColor(EvelynCores.FundoSecundario.toArgb())
        }
        fun texto(t: String) = TextView(this).apply { text = t; setTextColor(EvelynCores.VioletaClaro.toArgb()); setPadding(0, 28, 0, 8) }
            .also { tela.addView(it) }
        fun barra(nome: String, chave: String, min: Int, max: Int, padrao: Int) {
            val rotulo = texto("$nome: ${p.getInt(chave, padrao)}")
            tela.addView(SeekBar(this).apply {
                this.max = max - min; progress = p.getInt(chave, padrao) - min
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar, v: Int, u: Boolean) {
                        rotulo.text = "$nome: ${v + min}"; if (u) p.edit().putInt(chave, v + min).apply()
                    }
                    override fun onStartTrackingTouch(s: SeekBar) {}
                    override fun onStopTrackingTouch(s: SeekBar) {}
                })
            })
        }
        fun chave(nome: String, k: String, padrao: Boolean) = tela.addView(Switch(this).apply {
            text = nome; setTextColor(EvelynCores.Texto.toArgb()); isChecked = p.getBoolean(k, padrao); setPadding(0, 28, 0, 0)
            setOnCheckedChangeListener { _, v -> p.edit().putBoolean(k, v).apply() }
        })
        fun botao(nome: String, acao: () -> Unit) = tela.addView(Button(this).apply { text = nome; setOnClickListener { acao() } })

        texto("Personalização da bolinha").textSize = 20f
        barra("Tamanho", "tam", 48, 112, 64)
        barra("Opacidade (%)", "alfa", 30, 100, 100)
        chave("Ímã nas bordas", "ima", true)
        chave("Recolher pela metade na borda", "recolher", false)
        chave("Vibrar ao encaixar", "vib", true)
        barra("Duração do encaixe (ms)", "vel", 80, 600, 220)
        texto("Lado preferido")
        tela.addView(RadioGroup(this).apply {
            val grupo = this
            listOf("Mais próximo", "Esquerda", "Direita").forEachIndexed { i, n ->
                grupo.addView(RadioButton(context).apply { text = n; id = 100 + i; setTextColor(EvelynCores.Texto.toArgb()) })
            }
            check(100 + p.getInt("lado", 0))
            setOnCheckedChangeListener { _, id -> p.edit().putInt("lado", id - 100).apply() }
        })
        barra("Altura da janela (%)", "altura", 35, 75, 50)
        botao("Escolher imagem da galeria") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), 1)
        }
        botao("Restaurar o cristal") { File(filesDir, "orbe.png").delete(); Controle.ativo?.recriar() }
        setContentView(ScrollView(this).apply { addView(tela) })
    }

    override fun onPause() { super.onPause(); Controle.ativo?.recriar() }

    override fun onActivityResult(req: Int, res: Int, dados: Intent?) {
        val uri = dados?.data ?: return
        if (res != RESULT_OK) return
        try {
            // ImageDecoder reduz antes de carregar, para poupar memória
            val img = ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver, uri)) { d, info, _ ->
                val escala = minOf(1f, 384f / maxOf(info.size.width, info.size.height))
                d.setTargetSize(maxOf(1, (info.size.width * escala).toInt()), maxOf(1, (info.size.height * escala).toInt()))
                d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            val lado = minOf(img.width, img.height)
            val saida = Bitmap.createBitmap(lado, lado, Bitmap.Config.ARGB_8888)
            val tinta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = BitmapShader(img, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                    setLocalMatrix(Matrix().apply { setTranslate((lado - img.width) / 2f, (lado - img.height) / 2f) })
                }
            }
            Canvas(saida).drawCircle(lado / 2f, lado / 2f, lado / 2f, tinta)
            File(filesDir, "orbe.png").outputStream().use { saida.compress(Bitmap.CompressFormat.PNG, 100, it) }
            Controle.ativo?.recriar()
        } catch (e: Exception) {
            Toast.makeText(this, "Não consegui abrir a imagem", Toast.LENGTH_LONG).show()
        }
    }
}
