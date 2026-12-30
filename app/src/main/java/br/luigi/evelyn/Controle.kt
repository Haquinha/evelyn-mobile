package br.luigi.evelyn

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.os.Bundle
import kotlinx.coroutines.CompletableDeferred

private val PERIGO = Regex("envi|send|pag|pay|compr|buy|exclu|apag|delet|remov|transf|public|post|confirm|assin|pix", RegexOption.IGNORE_CASE)

class Controle : AccessibilityService() {
    companion object { var ativo: Controle? = null }
    private var nos = listOf<AccessibilityNodeInfo>()
    private var bolha: View? = null
    private val wm get() = getSystemService(WINDOW_SERVICE) as WindowManager

    override fun onServiceConnected() {
        ativo = this
        bolha = TextView(this).apply {
            text = " ☾ "; textSize = 28f
            setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(90, 50, 150))
            setOnClickListener {
                if (Agente.ocupada) Agente.parar()
                else startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }.also { wm.addView(it, params(Gravity.END or Gravity.CENTER_VERTICAL)) }
    }

    private fun params(g: Int) = WindowManager.LayoutParams(
        -2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
    ).apply { gravity = g }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { bolha?.let { wm.removeView(it) }; ativo = null; super.onDestroy() }

    private fun rotulo(n: AccessibilityNodeInfo): String {
        if (n.isPassword) return "campo de senha"
        val proprio = (n.text ?: n.contentDescription ?: n.hintText)?.toString().orEmpty()
        if (proprio.isNotBlank()) return proprio.take(120)
        return (0 until n.childCount).mapNotNull { n.getChild(it) }.joinToString(" ") { rotulo(it) }.take(120)
    }

    fun ler(): String {
        val achados = mutableListOf<AccessibilityNodeInfo>()
        val linhas = StringBuilder()
        fun andar(n: AccessibilityNodeInfo) {
            if (achados.size >= 80) return
            val util = n.isClickable || n.isEditable || n.isScrollable || !n.text.isNullOrBlank()
            if (n.isVisibleToUser && util) {
                val tipo = if (n.isEditable) "campo" else if (n.isClickable) "botão" else "texto"
                linhas.appendLine("${achados.size} $tipo: ${rotulo(n)}")
                achados.add(n)
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { andar(it) }
        }
        val raiz = rootInActiveWindow ?: return "Tela indisponível"
        andar(raiz)
        nos = achados
        return "App: ${raiz.packageName}\n$linhas"
    }

    suspend fun tocar(i: Int): String {
        var n = nos.getOrNull(i) ?: return "Item não existe, leia a tela de novo"
        val nome = rotulo(n)
        while (!n.isClickable) n = n.parent ?: return "Não é clicável"
        val alvo = "$nome ${rotulo(n)}"
        if ((alvo.isBlank() || PERIGO.containsMatchIn(alvo)) && !confirmar("Tocar em \"${nome.ifBlank { "botão sem nome" }}\"?"))
            return "O usuário negou. Pare e avise."
        n.refresh()
        return if (n.performAction(AccessibilityNodeInfo.ACTION_CLICK)) "ok" else "falhou"
    }

    fun digitar(i: Int, texto: String): String {
        val n = nos.getOrNull(i) ?: return "Item não existe"
        if (n.isPassword) return "Proibido digitar senha"
        val b = Bundle()
        b.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, texto)
        return if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) "ok" else "falhou"
    }

    fun rolar(): String = if (nos.firstOrNull { it.isScrollable }
            ?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) == true) "ok" else "nada para rolar"

    fun voltar(): String = if (performGlobalAction(GLOBAL_ACTION_BACK)) "ok" else "falhou"

    private suspend fun confirmar(pergunta: String): Boolean {
        val resposta = CompletableDeferred<Boolean>()
        val caixa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40)
            setBackgroundColor(Color.rgb(35, 28, 48))
        }
        caixa.addView(TextView(this).apply { text = pergunta; textSize = 18f; setTextColor(Color.WHITE) })
        caixa.addView(Button(this).apply { text = "Permitir"; setOnClickListener { resposta.complete(true) } })
        caixa.addView(Button(this).apply { text = "Negar"; setOnClickListener { resposta.complete(false) } })
        wm.addView(caixa, params(Gravity.BOTTOM))
        return try { resposta.await() } finally { wm.removeView(caixa) }
    }
}
