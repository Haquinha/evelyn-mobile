package br.luigi.evelyn

import android.content.Context
import android.content.Intent
import java.text.Normalizer
import kotlinx.coroutines.*

/** Modo arquivos: a IA só enxerga a ferramenta de arquivos. Fora dele, não enxerga. */
object ModoArquivos {
    var ligado = false
        private set

    fun desligar() { ligado = false }

    private fun limpo(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}|[?!.,]"), "").replace(Regex("\\bevelyn\\b"), "").trim()

    private val ENTRAR = Regex("(entra(r)? no |ativa(r)? (o )?)?modo (de )?arquivos?")
    private val SAIR = Regex("(sai(r)? do|desativa(r)?( o)?) modo (de )?arquivos?")
    private val TELA = Regex("(abre |abrir )?(a )?tela( de arquivos)?")
    fun ehPedido(m: String) = limpo(m).let { ENTRAR.matches(it) || SAIR.matches(it) || (ligado && TELA.matches(it)) }

    suspend fun executar(ctx: Context, pedido: String): String = withContext(Dispatchers.IO) {
        try {
            val t = limpo(pedido)
            if (SAIR.matches(t)) { ligado = false; return@withContext "Saí do modo arquivos." }
            if (!Arquivos.liberado()) {
                Arquivos.pedirAcesso(ctx)
                return@withContext "Falta liberar o acesso aos arquivos. Ative na tela que abri e peça de novo."
            }
            if (ENTRAR.matches(t)) {
                ligado = true
                return@withContext "Modo arquivos ligado. Agora só mexo nos arquivos. Para sair: sair do modo arquivos."
            }
            ctx.startActivity(Intent(ctx, ArquivosActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            "Abri a tela de arquivos."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Não consegui: ${e.message}"
        }
    }
}
