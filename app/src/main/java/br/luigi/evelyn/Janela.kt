package br.luigi.evelyn

import androidx.compose.ui.graphics.toArgb
import br.luigi.evelyn.ui.EvelynCores
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.*

/** Janela flutuante de conversa, aberta pela bolinha. */
class Janela(private val s: Controle) {
    private val wm = s.getSystemService(WindowManager::class.java)
    private val relogio = Handler(Looper.getMainLooper())
    private var raiz: View? = null
    private val lavanda = EvelynCores.VioletaClaro.toArgb()
    private fun dp(n: Int) = (n * s.resources.displayMetrics.density).toInt()

    fun alternar() { if (raiz == null) abrir() else fechar() }

    fun fechar() {
        relogio.removeCallbacksAndMessages(null)
        raiz?.let { wm.removeView(it) }
        raiz = null
    }

    private fun abrir() {
        Agente.carregar(s)
        val conversa = TextView(s).apply { setTextColor(EvelynCores.Texto.toArgb()); textSize = 15f }
        val rolagem = ScrollView(s).apply { addView(conversa) }
        val estado = TextView(s).apply { setTextColor(EvelynCores.TextoSecundario.toArgb()); textSize = 12f }
        val campo = EditText(s).apply {
            hint = "Diga, o que deseja?"; setTextColor(EvelynCores.Texto.toArgb()); setHintTextColor(EvelynCores.TextoSecundario.toArgb())
            maxLines = 3; imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = android.text.InputType.TYPE_CLASS_TEXT
        }
        fun enviar() {
            val m = campo.text.toString().trim()
            if (m.isNotEmpty() && !Agente.ocupada) { campo.setText(""); Agente.enviar(s, m) }
        }
        campo.setOnEditorActionListener { _, _, _ -> enviar(); true }
        fun botao(nome: String, acao: () -> Unit) = TextView(s).apply {
            text = nome; setTextColor(lavanda); textSize = 15f
            setPadding(dp(10), dp(10), dp(10), dp(10)); setOnClickListener { acao() }
        }
        val pausa = botao("Pausar") { Agente.pausada = !Agente.pausada }
        val caixa = LinearLayout(s).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                setColor(EvelynCores.FundoSecundario.toArgb()); cornerRadius = dp(18).toFloat(); setStroke(dp(1), EvelynCores.RoxoProfundo.toArgb())
            }
            addView(LinearLayout(s).apply {
                addView(botao("☾ Evelyn") { fechar(); s.startActivity(Intent(s, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) },
                    LinearLayout.LayoutParams(0, -2, 1f))
                addView(botao("⚙") { fechar(); s.startActivity(Intent(s, Personalizacao::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) })
                addView(botao("📷") { fechar(); s.startActivity(Intent(s, VisaoActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) })
                addView(botao("Arquivos") { fechar(); s.startActivity(Intent(s, ArquivosActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) })
                addView(pausa)
                addView(botao("Parar") { Agente.parar() })
                addView(botao("—") { fechar() })
            })
            addView(rolagem, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(estado)
            addView(LinearLayout(s).apply {
                addView(campo, LinearLayout.LayoutParams(0, -2, 1f))
                addView(botao("Enviar") { enviar() })
            })
        }
        val tela = s.resources.displayMetrics
        val p = WindowManager.LayoutParams(
            tela.widthPixels - dp(20), tela.heightPixels * s.getSharedPreferences("evelyn", 0).getInt("altura", 50) / 100,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(30)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        wm.addView(caixa, p)
        raiz = caixa
        var antes = ""
        relogio.post(object : Runnable {
            override fun run() {
                val texto = Agente.historico.takeLast(20).joinToString("\n\n") { (quem, m) -> (if (quem == "user") "Você: " else "Evelyn: ") + m }
                if (texto != antes) { antes = texto; conversa.text = texto; rolagem.post { rolagem.fullScroll(View.FOCUS_DOWN) } }
                estado.text = if (Agente.ocupada) (if (Agente.pausada) "Pausada" else "Trabalhando… " + Agente.passos.lastOrNull().orEmpty()) else if (TvBox.modo) "Modo TV ligado" else if (ModoArquivos.ligado) "Modo arquivos ligado" else Agente.erro
                pausa.text = if (Agente.pausada) "Retomar" else "Pausar"
                relogio.postDelayed(this, 500)
            }
        })
    }
}
