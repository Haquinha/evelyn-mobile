package br.luigi.evelyn

import androidx.compose.ui.graphics.toArgb
import br.luigi.evelyn.ui.EvelynCores
import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.view.HapticFeedbackConstants
import java.io.File
import android.graphics.Color
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.graphics.drawable.GradientDrawable
import kotlin.math.abs
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.ImageView
import android.animation.ValueAnimator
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

    private val relogio = Handler(Looper.getMainLooper())
    private var ima: ValueAnimator? = null
    private var recolhida = false
    private var mudo = false
    private val prefs get() = getSharedPreferences("evelyn", 0)
    private fun dp(n: Int) = (n * resources.displayMetrics.density).toInt()
    private val largura get() = dp(prefs.getInt("tam", 64))

    override fun onServiceConnected() {
        ativo = this
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching {
                File(android.os.Environment.getExternalStorageDirectory(), "Download/evelyn_erro.txt")
                    .writeText(e.stackTraceToString().take(8000))
            }
            anterior?.uncaughtException(t, e)
        }
        Aparelho.observar(this)
        criarBolha()
        relogio.post(object : Runnable {
            override fun run() { pintar(); relogio.postDelayed(this, 1500) }
        })
    }

    fun recriar() {
        ima?.cancel(); relogio.removeCallbacks(esconder); fecharJanela()
        bolha?.let { wm.removeView(it) }; bolha = null
        criarBolha()
    }

    private fun criarBolha() {
        val pos = params(Gravity.TOP or Gravity.START).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            x = prefs.getInt("bx", 0); y = prefs.getInt("by", 500)
            width = largura; height = largura
        }
        val folga = ViewConfiguration.get(this).scaledTouchSlop
        recolhida = pos.x < 0 || pos.x > resources.displayMetrics.widthPixels - largura
        val v = ImageView(this).apply {
            val arquivo = File(filesDir, "orbe.png")
            if (arquivo.exists()) setImageBitmap(BitmapFactory.decodeFile(arquivo.path)) else setImageResource(R.drawable.cristal)
            contentDescription = "Evelyn"
            setPadding(dp(4), dp(4), dp(4), dp(4))
            imageAlpha = prefs.getInt("alfa", 100) * 255 / 100
            setOnClickListener { (janela ?: Janela(this@Controle).also { janela = it }).alternar() }
        }
        var inicioX = 0; var inicioY = 0; var dedoX = 0f; var dedoY = 0f; var arrastou = false
        v.setOnTouchListener { view, e ->
            val dx = (e.rawX - dedoX).toInt(); val dy = (e.rawY - dedoY).toInt()
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    ima?.cancel(); relogio.removeCallbacks(esconder)
                    inicioX = pos.x; inicioY = pos.y; dedoX = e.rawX; dedoY = e.rawY; arrastou = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (abs(dx) > folga || abs(dy) > folga) arrastou = true
                    if (arrastou) { pos.x = inicioX + dx; pos.y = inicioY + dy; wm.updateViewLayout(view, pos) }
                }
                MotionEvent.ACTION_UP -> when {
                    arrastou -> { recolhida = false; encaixar(view, pos) }
                    recolhida -> revelar(view, pos)
                    e.eventTime - e.downTime > 500 -> Escuta.alternarMudo()
                    else -> view.performClick()
                }
            }
            true
        }
        wm.addView(v, pos)
        bolha = v
        estadoAtual = -1
        pintar()
    }

    private var esconder = Runnable {}

    private fun deslizar(view: View, pos: WindowManager.LayoutParams, alvo: Int) {
        ima?.cancel()
        ima = ValueAnimator.ofInt(pos.x, alvo).apply {
            duration = prefs.getInt("vel", 220).toLong()
            addUpdateListener {
                pos.x = it.animatedValue as Int
                if (view.isAttachedToWindow) wm.updateViewLayout(view, pos)
            }
            start()
        }
    }

    // Ímã: vai até a borda, guarda a posição e, se configurado, recolhe metade
    private fun encaixar(view: View, pos: WindowManager.LayoutParams) {
        val tela = resources.displayMetrics.widthPixels
        if (!prefs.getBoolean("ima", true)) { prefs.edit().putInt("bx", pos.x).putInt("by", pos.y).apply(); return }
        val esquerda = when (prefs.getInt("lado", 0)) { 1 -> true; 2 -> false; else -> pos.x + largura / 2 < tela / 2 }
        val recolher = prefs.getBoolean("recolher", false)
        val alvo = if (recolher) { if (esquerda) -largura / 2 else tela - largura / 2 }
            else { if (esquerda) dp(4) else tela - largura - dp(4) }
        recolhida = recolher
        prefs.edit().putInt("bx", alvo).putInt("by", pos.y).apply()
        deslizar(view, pos, alvo)
        if (prefs.getBoolean("vib", true)) view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
    }

    private fun revelar(view: View, pos: WindowManager.LayoutParams) {
        recolhida = false
        deslizar(view, pos, if (pos.x < 0) dp(4) else resources.displayMetrics.widthPixels - largura - dp(4))
        esconder = Runnable { if (view.isAttachedToWindow) encaixar(view, pos) }
        relogio.postDelayed(esconder, 4000)
    }

    private var estadoAtual = -1
    // Brilho discreto atrás do cristal conforme o estado
    private fun pintar() {
        val v = bolha ?: return
        val cm = getSystemService(ConnectivityManager::class.java)
        val online = cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val cor = when {
            Agente.ocupada && Agente.passos.isEmpty() -> 0x99B060FF.toInt() // processando
            Agente.ocupada -> 0xCCD090FF.toInt()                            // executando
            Agente.erro.isNotEmpty() -> 0x99A0206A.toInt()                  // erro
            !online -> 0x88606068.toInt()                                   // sem internet
            TvBox.modo || TvBox.conectada -> 0x77C8C8E0                                   // TV conectada
            else -> 0x448050C0
        }
        v.alpha = if (mudo) 0.4f else 1f
        if (cor == estadoAtual) return
        estadoAtual = cor
        v.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL; gradientType = GradientDrawable.RADIAL_GRADIENT
            gradientRadius = largura / 2f; colors = intArrayOf(cor, cor, 0)
        }
    }

    private var janela: Janela? = null
    fun fecharJanela() { janela?.fechar() }

    fun marcarMudo(m: Boolean) { mudo = m; bolha?.alpha = if (m) 0.4f else 1f }

    private fun params(g: Int) = WindowManager.LayoutParams(
        -2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
    ).apply { gravity = g }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() { relogio.removeCallbacksAndMessages(null); fecharJanela(); bolha?.let { wm.removeView(it) }; ativo = null; super.onDestroy() }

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

    suspend fun confirmar(pergunta: String): Boolean {
        val resposta = CompletableDeferred<Boolean>()
        val caixa = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(40, 40, 40, 40)
            setBackgroundColor(EvelynCores.SuperficieSecundaria.toArgb())
        }
        caixa.addView(TextView(this).apply { text = pergunta; textSize = 18f; setTextColor(EvelynCores.Texto.toArgb()) })
        caixa.addView(Button(this).apply { text = "Permitir"; setOnClickListener { resposta.complete(true) } })
        caixa.addView(Button(this).apply { text = "Negar"; setOnClickListener { resposta.complete(false) } })
        wm.addView(caixa, params(Gravity.BOTTOM))
        return try { resposta.await() } finally { wm.removeView(caixa) }
    }
}
