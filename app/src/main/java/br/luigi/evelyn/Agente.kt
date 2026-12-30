package br.luigi.evelyn

import android.content.Context
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject

object Agente {
    var ocupada by mutableStateOf(false)
    var erro by mutableStateOf("")
    val historico = mutableStateListOf<Pair<String, String>>()
    var pausada by mutableStateOf(false)
    var objetivo by mutableStateOf("")
    var inicio = 0L
    val passos = mutableStateListOf<String>()
    private val escopo = MainScope()
    private var tarefa: Job? = null
    private var voz: TextToSpeech? = null

    fun carregar(ctx: Context) {
        if (voz == null) voz = TextToSpeech(ctx.applicationContext) {}
        Memoria.carregar(ctx)
        if (historico.isNotEmpty()) return
        val a = JSONArray(ctx.getSharedPreferences("evelyn", 0).getString("historico", "[]"))
        for (i in 0 until a.length()) a.getJSONObject(i).let { historico.add(it.getString("p") to it.getString("m")) }
    }

    private fun salvar(ctx: Context) {
        val a = arr()
        historico.takeLast(200).forEach { a.put(obj("p" to it.first, "m" to it.second)) }
        ctx.getSharedPreferences("evelyn", 0).edit().putString("historico", a.toString()).apply()
    }

    fun parar() { pausada = false; tarefa?.cancel(); Voz.parar(); voz?.stop() }

    fun dizer(app: Context, pergunta: String, r: String) {
        historico.add("user" to pergunta); historico.add("model" to r); salvar(app)
        Voz.falar(app, r) { voz?.speak(r, TextToSpeech.QUEUE_FLUSH, null, "fala") }
    }

    private var marca = -1

    fun enviar(ctx: Context, msg: String) {
        if (ocupada) return
        val app = ctx.applicationContext
        val p = app.getSharedPreferences("evelyn", 0)
        pausada = false; objetivo = msg; passos.clear(); inicio = System.currentTimeMillis()
        erro = ""; Voz.parar(); voz?.stop()
        historico.add("user" to msg); salvar(app)
        if (!ModoArquivos.ligado || ModoArquivos.ehPedido(msg)) {
        // Câmera: só abre quando você pede, e só fotografa com a tela da câmera aberta
        val visual = msg.lowercase()
        val aberta = VisaoActivity.ativa
        if (!TvBox.modo && aberta != null && Regex("vendo|esse|essa|isso|este|esta |l[eê] |leia|descrev|placa|olha").containsMatchIn(visual)) {
            aberta.analisar(msg); return
        }
        if (!TvBox.modo && aberta == null && Regex("o que (voc[eê] )?(est[aá]|t[aá]) vendo|(abr[ea]r?|liga) a c[aâ]mera|modo vis[aã]o").containsMatchIn(visual)) {
            val ctx = Controle.ativo ?: app
            Controle.ativo?.fecharJanela()
            val r = try {
                ctx.startActivity(android.content.Intent(ctx, VisaoActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                "Abrindo a câmera. Aponte e pergunte."
            } catch (e: Exception) { "Não consegui abrir a câmera." }
            historico.add("model" to r); salvar(app)
            Voz.falar(app, r) { voz?.speak(r, TextToSpeech.QUEUE_FLUSH, null, "fala") }
            return
        }
        if (TvBox.ehPedido(msg)) {
            ocupada = true
            tarefa = escopo.launch {
                try {
                    val r = TvBox.executar(app, msg)
                    historico.add("model" to r); salvar(app)
                } catch (e: CancellationException) { erro = "Parado" } finally { ocupada = false }
            }
            return
        }
        val dito = msg.trim().trimEnd('.', '!', '?')
        if (ModoArquivos.ehPedido(msg)) {
            val estava = ModoArquivos.ligado
            ocupada = true
            tarefa = escopo.launch {
                try {
                    val r = ModoArquivos.executar(Controle.ativo ?: app, msg)
                    if (ModoArquivos.ligado) TvBox.sairModo()
                    // a conversa do modo arquivos não vai junto para o resto
                    if (!estava && ModoArquivos.ligado) marca = historico.size - 1
                    if (estava && !ModoArquivos.ligado && marca in 0..historico.size) {
                        historico.removeRange(marca, historico.size); marca = -1
                    }
                    historico.add("model" to r); salvar(app)
                    Voz.falar(app, r.lineSequence().first()) {}
                } finally { ocupada = false }
            }
            return
        }
        val pedidoApp = Regex("(?i)(?:evelyn[, ]+)?(?:abre|abrir|abra) (?:o |a )?(?:app |aplicativo )?(.+)").matchEntire(dito)?.groupValues?.get(1)
        if (pedidoApp != null && " e " !in pedidoApp && Controle.ativo != null && abrirApp(Controle.ativo!!, pedidoApp)) {
            Controle.ativo?.fecharJanela()
            val r = "Abrindo $pedidoApp."
            historico.add("model" to r); salvar(app)
            Voz.falar(app, r) { voz?.speak(r, TextToSpeech.QUEUE_FLUSH, null, "fala") }
            return
        }
        Aparelho.responder(Controle.ativo ?: app, msg)?.let { r ->
            historico.add("model" to r); salvar(app)
            Voz.falar(app, r) { voz?.speak(r, TextToSpeech.QUEUE_FLUSH, null, "fala") }
            return
        }
        }
        ocupada = true
        tarefa = escopo.launch {
            try {
                val conversa = JSONArray()
                (if (ModoArquivos.ligado && marca >= 0) historico.drop(marca) else historico.toList()).takeLast(12).dropWhile { it.first != "user" }.forEach {
                    conversa.put(obj("role" to it.first, "parts" to arr(obj("text" to it.second))))
                }
                var fala = "Parei: passos demais."
                for (passo in 1..15) {
                    while (pausada) delay(300)
                    val conteudo = withContext(Dispatchers.IO) {
                        perguntar(p.getString("chave", "")!!, p.getString("modelo", "gemini-flash-latest")!!,
                            p.getString("persona", "")!!.ifBlank { "Você é Evelyn." } + Memoria.contexto(), conversa, ModoArquivos.ligado)
                    }
                    conversa.put(conteudo)
                    val partes = conteudo.getJSONArray("parts")
                    val respostas = arr()
                    var texto = ""
                    for (i in 0 until partes.length()) {
                        val parte = partes.getJSONObject(i)
                        texto += parte.optString("text")
                        val f = parte.optJSONObject("functionCall") ?: continue
                        val ferramenta = f.getString("name")
                        var houvePausa = false
                        while (pausada) { houvePausa = true; delay(300) }
                        passos.add("▸ $ferramenta")
                        val r = if (houvePausa && ferramenta in listOf("tocar", "digitar", "rolar", "voltar"))
                            "Houve uma pausa e a tela pode ter mudado. Leia a tela de novo."
                        else executar(app, ferramenta, f.optJSONObject("args") ?: JSONObject())
                        passos[passos.lastIndex] = "• $ferramenta: " + r.lineSequence().first().take(50)
                        val volta = obj("name" to f.getString("name"), "response" to obj("resultado" to r))
                        if (f.has("id")) volta.put("id", f.getString("id"))
                        respostas.put(obj("functionResponse" to volta))
                    }
                    if (respostas.length() == 0) { fala = texto.ifBlank { "..." }; break }
                    conversa.put(obj("role" to "user", "parts" to respostas))
                }
                historico.add("model" to fala); salvar(app)
                Voz.falar(app, fala) { voz?.speak(fala, TextToSpeech.QUEUE_FLUSH, null, "fala") }
            } catch (e: CancellationException) {
                erro = "Parado"
            } catch (e: Exception) {
                erro = e.message ?: "Falhou"
                val aviso = "Não consegui: " + erro.take(160)
                historico.add("model" to aviso); salvar(app)
                Voz.falar(app, aviso) { voz?.speak(aviso, TextToSpeech.QUEUE_FLUSH, null, "fala") }
            } finally { ocupada = false }
        }
    }

    private suspend fun executar(ctx: Context, nome: String, a: JSONObject): String {
        val c = Controle.ativo
        if (ModoArquivos.ligado) return if (nome == "arquivos") {
            if (a.optString("acao") == "abrir") c?.fecharJanela()
            Arquivos.executar(c ?: ctx, a)
        } else "bloqueado no modo arquivos"
        if (nome == "arquivos") return "bloqueado: peça modo arquivos"
        if (nome == "lembrar") return Memoria.guardar(ctx, a.optString("categoria"), a.optString("texto"))
        Memoria.atividade(ctx, "$nome ${a.optString("nome")}")
        // Bloqueio: a IA não entra em arquivos, nem por app nem tocando na tela
        if (nome == "abrir_app" && Regex("(?i)arquivo|files").containsMatchIn(a.optString("nome")))
            return "bloqueado: arquivos só pelo usuário, no modo arquivos"
        if (ArquivosActivity.aberta && nome in listOf("ler_tela", "tocar", "digitar", "rolar", "voltar"))
            return "bloqueado: a tela de arquivos é só do usuário"
        if (nome == "abrir_app") {
            c?.fecharJanela(); delay(200)
            val ok = abrirApp(c ?: ctx, a.optString("nome"))
            delay(2000)
            return if (ok) "ok" else "app não encontrado"
        }
        if (nome == "pesquisar") c?.fecharJanela()
        utilidade(c ?: ctx, nome, a)?.let { delay(1500); return it }
        if (nome == "tv") return "bloqueado: a TV só no modo tv"
        if (nome == "aparelho") return Aparelho.responder(c ?: ctx, a.optString("comando")) ?: "comando não reconhecido"
        c?.fecharJanela() // para ler e tocar no app de baixo, não na própria janela
        if (c != null) delay(300)
        if (c == null) return "Acessibilidade desligada. Peça para ativar."
        val r = when (nome) {
            "ler_tela" -> c.ler()
            "tocar" -> c.tocar(a.optInt("item", -1))
            "digitar" -> c.digitar(a.optInt("item", -1), a.optString("texto"))
            "rolar" -> c.rolar()
            "voltar" -> c.voltar()
            else -> "ferramenta desconhecida"
        }
        delay(900)
        return r
    }
}
