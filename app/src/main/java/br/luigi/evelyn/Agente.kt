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
    private val escopo = MainScope()
    private var tarefa: Job? = null
    private var voz: TextToSpeech? = null

    fun carregar(ctx: Context) {
        if (voz == null) voz = TextToSpeech(ctx.applicationContext) {}
        if (historico.isNotEmpty()) return
        val a = JSONArray(ctx.getSharedPreferences("evelyn", 0).getString("historico", "[]"))
        for (i in 0 until a.length()) a.getJSONObject(i).let { historico.add(it.getString("p") to it.getString("m")) }
    }

    private fun salvar(ctx: Context) {
        val a = arr()
        historico.takeLast(200).forEach { a.put(obj("p" to it.first, "m" to it.second)) }
        ctx.getSharedPreferences("evelyn", 0).edit().putString("historico", a.toString()).apply()
    }

    fun parar() { tarefa?.cancel() }

    fun enviar(ctx: Context, msg: String) {
        if (ocupada) return
        val app = ctx.applicationContext
        val p = app.getSharedPreferences("evelyn", 0)
        ocupada = true; erro = ""
        historico.add("user" to msg); salvar(app)
        tarefa = escopo.launch {
            try {
                val conversa = JSONArray()
                historico.takeLast(12).dropWhile { it.first != "user" }.forEach {
                    conversa.put(obj("role" to it.first, "parts" to arr(obj("text" to it.second))))
                }
                var fala = "Parei: passos demais."
                for (passo in 1..15) {
                    val conteudo = withContext(Dispatchers.IO) {
                        perguntar(p.getString("chave", "")!!, p.getString("modelo", "gemini-flash-latest")!!,
                            p.getString("persona", "")!!, conversa)
                    }
                    conversa.put(conteudo)
                    val partes = conteudo.getJSONArray("parts")
                    val respostas = arr()
                    var texto = ""
                    for (i in 0 until partes.length()) {
                        val parte = partes.getJSONObject(i)
                        texto += parte.optString("text")
                        val f = parte.optJSONObject("functionCall") ?: continue
                        val r = executar(app, f.getString("name"), f.optJSONObject("args") ?: JSONObject())
                        val volta = obj("name" to f.getString("name"), "response" to obj("resultado" to r))
                        if (f.has("id")) volta.put("id", f.getString("id"))
                        respostas.put(obj("functionResponse" to volta))
                    }
                    if (respostas.length() == 0) { fala = texto.ifBlank { "..." }; break }
                    conversa.put(obj("role" to "user", "parts" to respostas))
                }
                historico.add("model" to fala); salvar(app)
                voz?.speak(fala, TextToSpeech.QUEUE_FLUSH, null, "fala")
            } catch (e: CancellationException) {
                erro = "Parado"
            } catch (e: Exception) {
                erro = e.message ?: "Falhou"
            } finally { ocupada = false }
        }
    }

    private suspend fun executar(ctx: Context, nome: String, a: JSONObject): String {
        val c = Controle.ativo
        if (nome == "abrir_app") {
            val ok = abrirApp(c ?: ctx, a.optString("nome"))
            delay(2000)
            return if (ok) "ok" else "app não encontrado"
        }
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
