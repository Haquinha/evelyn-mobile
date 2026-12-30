package br.luigi.evelyn

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlinx.coroutines.*
import org.json.JSONObject

object Arquivos {
    val nucleo by lazy { Nucleo(Environment.getExternalStorageDirectory()) }

    fun liberado() = Environment.isExternalStorageManager()

    fun pedirAcesso(ctx: Context) = ctx.startActivity(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun abrir(ctx: Context, f: File) {
        val uri = FileProvider.getUriForFile(ctx, "br.luigi.evelyn.arquivos", f)
        val tipo = MimeTypeMap.getSingleton().getMimeTypeFromExtension(f.extension.lowercase()) ?: "text/plain"
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, tipo)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun descrever(f: File): String {
        val t = if (f.isDirectory) "pasta" else "${Nucleo.categoria(f)} · %.1f MB".format(f.length() / 1e6)
        return "${nucleo.rel(f)} · $t · ${SimpleDateFormat("dd/MM/yy HH:mm", Locale.getDefault()).format(Date(f.lastModified()))}"
    }

    private fun registro(ctx: Context) = File(ctx.filesDir, "arquivos_historico.txt")
    fun historico(ctx: Context) = registro(ctx).takeIf { it.exists() }?.readLines()?.takeLast(100)?.reversed().orEmpty()
    fun anotar(ctx: Context, texto: String) =
        registro(ctx).appendText(SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date()) + " · " + texto + "\n")

    private fun origens(ctx: Context) = ctx.getSharedPreferences("lixeira", 0)

    fun excluir(ctx: Context, f: File) {
        val original = nucleo.rel(f)
        val la = nucleo.excluir(f)
        origens(ctx).edit().putString(la.name, original).apply()
        anotar(ctx, "enviado à lixeira: $original")
    }

    fun restaurar(ctx: Context, f: File) {
        val original = origens(ctx).getString(f.name, null) ?: error("não sei de onde veio")
        nucleo.mover(f, nucleo.achar(original))
        anotar(ctx, "restaurado: $original")
    }

    fun organizar(ctx: Context, plano: List<Pair<File, File>>): String {
        var ok = 0
        for ((de, para) in plano) runCatching { nucleo.mover(de, para) }
            .onSuccess { ok++; anotar(ctx, "organizado: ${nucleo.rel(de)} → ${nucleo.rel(para)}") }
        return "$ok de ${plano.size} arquivos organizados."
    }

    fun previa(plano: List<Pair<File, File>>) = "${plano.size} arquivos serão movidos:\n" +
        plano.groupBy { it.second.parentFile!!.name }.entries.joinToString("\n") { "${it.key}: ${it.value.size}" } +
        "\n" + plano.take(8).joinToString("\n") { "• ${it.first.name}" } + if (plano.size > 8) "\n…" else ""

    /** Busca direta pelo nome, sem IA. Só lista, não abre nada. */
    suspend fun procurar(ctx: Context, nome: String): String = withContext(Dispatchers.IO) {
        try {
            if (!liberado()) { pedirAcesso(ctx); return@withContext "Falta liberar o acesso aos arquivos. Ative na tela que abri e peça de novo." }
            val achados = nucleo.buscar(nome = nome, limite = 10)
            if (achados.isEmpty()) "Não achei nenhum arquivo com o nome $nome."
            else "Sim, achei ${achados.size}:\n" + achados.joinToString("\n") { descrever(it) }
        } catch (e: Exception) { "Não consegui procurar: ${e.message}" }
    }

    /** Pedidos da Evelyn. Toda alteração passa por confirmação na tela. */
    suspend fun executar(ctx: Context, a: JSONObject): String = withContext(Dispatchers.IO) {
        try {
            if (!liberado()) { pedirAcesso(ctx); return@withContext "Falta liberar o acesso aos arquivos. Abri a tela; ative e peça de novo." }
            val acao = a.optString("acao")
            val caminho = a.optString("caminho")
            suspend fun sim(pergunta: String) = withContext(Dispatchers.Main) { Controle.ativo?.confirmar(pergunta) == true }
            fun lista(l: List<File>) = if (l.isEmpty()) "Nenhum arquivo encontrado." else l.joinToString("\n") { descrever(it) }
            when (acao) {
                "listar" -> lista(nucleo.achar(caminho).listFiles().orEmpty().filter { !it.isHidden }.take(60))
                "buscar" -> {
                    val dias = a.optInt("dias", 0)
                    val desde = if (dias > 0) Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); add(Calendar.DAY_OF_YEAR, -(dias - 1))
                    }.timeInMillis else 0L
                    lista(nucleo.buscar(a.optString("nome"), a.optString("extensao"), a.optString("categoria"), desde,
                        conteudo = a.optString("conteudo"), porTamanho = a.optBoolean("maiores"), limite = 20))
                }
                "abrir" -> { abrir(ctx, nucleo.achar(caminho)); "Arquivo aberto." }
                "duplicatas" -> nucleo.duplicatas().take(15).joinToString("\n\n") { g -> g.joinToString("\n") { nucleo.rel(it) } }
                    .ifBlank { "Nenhuma duplicata encontrada." }
                "organizar" -> {
                    val plano = nucleo.plano(nucleo.achar(caminho.ifBlank { "Download" }))
                    if (plano.isEmpty()) "Não há arquivos soltos para organizar."
                    else if (!sim(previa(plano))) "Organização cancelada." else organizar(ctx, plano)
                }
                "criar_pasta" -> { nucleo.criarPasta(nucleo.achar(caminho)); anotar(ctx, "pasta criada: $caminho"); "Pasta criada." }
                "mover", "renomear", "copiar" -> {
                    val de = nucleo.achar(caminho)
                    val para = nucleo.achar(a.optString("destino"))
                    if (!sim("$acao\n${nucleo.rel(de)}\n→ ${nucleo.rel(para)}")) "Cancelado."
                    else {
                        if (acao == "copiar") nucleo.copiar(de, para) else nucleo.mover(de, para)
                        anotar(ctx, "$acao: ${nucleo.rel(de)} → ${nucleo.rel(para)}")
                        "Feito e conferido."
                    }
                }
                "excluir" -> {
                    val f = nucleo.achar(caminho)
                    if (!sim("Enviar para a lixeira?\n${nucleo.rel(f)}")) "Cancelado." else { excluir(ctx, f); "Enviado para a lixeira." }
                }
                else -> "ação desconhecida"
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            "Não consegui: ${e.message ?: e.javaClass.simpleName}"
        }
    }
}
