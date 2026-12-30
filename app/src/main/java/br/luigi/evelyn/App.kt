package br.luigi.evelyn

import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Bundle
import java.io.File

/** Se o app fechar, mostra o motivo na próxima vez que você abrir. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val arquivo = File(filesDir, "erro.txt")
        val anterior = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { arquivo.writeText(e.stackTraceToString().take(4000)) }
            anterior?.uncaughtException(t, e)
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityResumed(a: Activity) { mostrar(a, arquivo) }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun mostrar(a: Activity, arquivo: File) = runCatching {
        val p = getSharedPreferences("erro", 0)
        // cobre também falta de memória, travamento e falha nativa, que não geram exceção
        val saida = getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 1).firstOrNull()
        val ruim = saida != null && saida.timestamp > p.getLong("visto", 0) && saida.reason in listOf(
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_LOW_MEMORY)
        if (!arquivo.exists() && !ruim) return@runCatching
        val texto = "Motivo ${saida?.reason}: ${saida?.description}\n" + if (arquivo.exists()) arquivo.readText() else ""
        // Falha nativa: o Android 12+ guarda um relatório; tiramos dele os nomes das bibliotecas
        val nativo = if (saida?.reason == ApplicationExitInfo.REASON_CRASH_NATIVE && android.os.Build.VERSION.SDK_INT >= 31)
            runCatching {
                val bruto = saida.traceInputStream?.use { String(it.readBytes(), Charsets.ISO_8859_1) }.orEmpty()
                Regex("[ -~]{4,}").findAll(bruto).map { it.value }
                    .filter { Regex("\\.so|SIG[A-Z]+|[Aa]bort|JNI|Java_").containsMatchIn(it) }
                    .distinct().take(40).joinToString("\n")
            }.getOrDefault("") else ""
        p.edit().putLong("visto", saida?.timestamp ?: 0).apply()
        arquivo.delete()
        AlertDialog.Builder(a).setTitle("A Evelyn fechou").setMessage(texto + nativo)
            .setPositiveButton("Copiar") { _, _ ->
                getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("erro", texto + nativo))
            }.setNegativeButton("Fechar", null).show()
    }
}
