package br.luigi.evelyn

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import java.text.Normalizer
import kotlinx.coroutines.*

/** Controle da Android TV pelo protocolo Android TV Remote v2. */
object TvBox {
    var conectada = false
        private set
    var modo = false
        private set

    fun sairModo() { modo = false }

    val APPS = mapOf(
        "globoplay" to "com.globo.globotv",
        "espn" to "com.espn.score_center",
        "stremio" to "com.stremio.one",
        "pluto tv" to "tv.pluto.android",
        "twitch" to "tv.twitch.android.app",
        "roblox" to "com.roblox.client",
        "retroarch" to "com.retroarch.aarch64",
        "emulaitor" to "com.rolemiaster.emulaitor",
        "magic rampage" to "com.asanteegames.magicrampage",
        "megalink tv" to "br.megalink.megalinktv",
        "sat tv go" to "com.eitv.sattvgo",
        "google filmes" to "com.google.android.videos",
        "espelhamento" to "com.pigeoncast.screen.mirroring.android.tv",
        "enviar arquivos" to "com.yablio.sendfilestotv",
        "explorador de arquivos" to "com.cxinventor.file.explorer")

    private val ENTRAR = Regex("(entra(r)? no |ativa(r)? (o )?)?modo (tv|televisao)")
    private val SAIR = Regex("(sai(r)? do|desativa(r)?( o)?) modo (tv|televisao)|sai(r)? da (tv|televisao)")
    // No modo TV, só estes vão para a TV; o resto continua no celular
    private val COMANDO = Regex("((sobe |vai )?(para )?cima|desce|(vai )?(para )?baixo|(vai )?(para a )?(esquerda|direita)|" +
        "ok|seleciona(r)?|confirma(r)?|enter|volta(r)?( o video| (para a |pra )?(tela )?(home|inicio|inicial))?|(tela )?(home|inicio|inicial)|" +
        "(pausa|pausar|play|continua|reproduz|reproduzir)( o video)?|avanca(r)?( o video)?|retrocede|retroceder|" +
        "(aumenta|aumentar|sobe|abaixa|abaixar|diminui|diminuir) o volume|(silencia|muta)(r)?( o som| o volume)?|liga|ligar|desliga|desligar|" +
        "(abre|abrir) (o |a )?(youtube|netflix|" + APPS.keys.joinToString("|") + ")|(pesquisa|pesquisar|procura|procurar|digita|digitar|escreve|escrever) .+)")

    private fun limpo(s: String) = Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}|[?!,]"), "").replace(Regex("\\bevelyn\\b"), "").replace(Regex("\\bte ve\\b"), "tv").trim().trimEnd('.')

    private val DESTINO = Regex("\\s+(na|da|a|pra|para a) (tv|televisao)( box)?$")
    private val PAREAR = Regex("(conecta|conectar|parear|pareia)( a| na)? (tv|televisao)( box)?( \\d{1,3}(\\.\\d{1,3}){3})?")

    fun ehPedido(m: String) = limpo(m).let {
        PAREAR.matches(it) || it.startsWith("codigo tv ") || DESTINO.containsMatchIn(it) ||
            ENTRAR.matches(it) || SAIR.matches(it) || (modo && COMANDO.matches(it))
    }

    suspend fun executar(ctx: Context, pedido: String): String = withContext(Dispatchers.IO) {
        try {
            val p = ctx.getSharedPreferences("evelyn", 0)
            val t = limpo(pedido)
            if (SAIR.matches(t)) { modo = false; return@withContext "Saí do modo TV. Os comandos voltam para o celular." }
            if (ENTRAR.matches(t)) {
                if (p.getString("tv", null) == null) return@withContext "Primeiro escreva: conectar tv"
                modo = true
                ModoArquivos.desligar()
                return@withContext "Modo TV ligado. Pode mandar direto: pausa, ok, abre youtube. Para sair: sair do modo tv."
            }
            if (Regex("(quais )?(os )?(apps|aplicativos)( tem| instalados)?").matches(t.replace(DESTINO, "").trim()))
                return@withContext "Na TV: youtube, netflix, " + APPS.keys.joinToString(", ") + "."
            if (!Python.isStarted()) Python.start(AndroidPlatform(ctx.applicationContext))
            val py = Python.getInstance().getModule("tv")
            val pasta = ctx.filesDir.absolutePath
            if (PAREAR.matches(t)) {
                val host = Regex("\\d{1,3}(\\.\\d{1,3}){3}").find(t)?.value ?: descobrir(ctx)
                    ?: return@withContext "Não achei a TV na rede. Confira se está no mesmo Wi-Fi ou escreva: conectar tv 192.168.0.10"
                val r = py.callAttr("parear", host, pasta).toString()
                if (r != "ok") return@withContext "Pareamento: $r"
                p.edit().putString("tv", host).apply()
                return@withContext "Achei a TV em $host. Escreva: codigo tv seguido do código que apareceu nela."
            }
            if (t.startsWith("codigo tv ")) {
                val r = py.callAttr("codigo", t.removePrefix("codigo tv ").trim().uppercase()).toString()
                conectada = r == "ok"
                return@withContext if (conectada) "TV pareada e conectada." else "Código: $r"
            }
            val host = p.getString("tv", null) ?: return@withContext "Primeiro escreva: conectar tv"
            val c = t.replace(DESTINO, "").trim()
            // texto original, com acentos, para pesquisar e digitar
            fun resto() = pedido.replace(Regex("(?i)^\\s*(evelyn[, ]+)?\\S+\\s+"), "")
                .replace(Regex("(?i)\\s+(na|da|pra|para a)\\s+(tv|televis[aã]o)( box)?[.!?]*$"), "")
            fun has(r: String) = Regex(r).matches(c)
            val pacote = APPS[c.replace(Regex("^(abre|abrir) (o |a )?"), "")].takeIf { has("(abre|abrir) .+") }
            val (tipo, valor) = when {
                pacote != null -> "app" to "market://launch?id=$pacote"
                has("(sobe |vai )?(para )?cima") -> "tecla" to "DPAD_UP"
                has("(desce|(vai )?(para )?baixo)") -> "tecla" to "DPAD_DOWN"
                has("(vai )?(para a )?esquerda") -> "tecla" to "DPAD_LEFT"
                has("(vai )?(para a )?direita") -> "tecla" to "DPAD_RIGHT"
                has("ok|seleciona(r)?|confirma(r)?|enter") -> "tecla" to "DPAD_CENTER"
                has("volta(r)?") -> "tecla" to "BACK"
                has("(volta (para a |pra )?)?(tela )?(home|inicio|inicial)") -> "tecla" to "HOME"
                has("(pausa|pausar|play|continua|reproduz|reproduzir)( o video)?") -> "tecla" to "MEDIA_PLAY_PAUSE"
                has("avanca(r)?( o video)?") -> "tecla" to "MEDIA_FAST_FORWARD"
                has("(retrocede|retroceder|volta o video)") -> "tecla" to "MEDIA_REWIND"
                has("(aumenta|aumentar|sobe) o volume") -> "tecla" to "VOLUME_UP"
                has("(abaixa|abaixar|diminui|diminuir) o volume") -> "tecla" to "VOLUME_DOWN"
                has("(silencia|muta)(r)?( o som| o volume)?") -> "tecla" to "VOLUME_MUTE"
                has("(liga|ligar|desliga|desligar)") -> "tecla" to "POWER"
                has("(abre|abrir) (o )?youtube") -> "app" to "https://www.youtube.com"
                has("(abre|abrir) (a )?netflix") -> "app" to "https://www.netflix.com/title"
                has("(abre|abrir) [a-z0-9_]+(\\.[a-z0-9_]+)+") -> "app" to "market://launch?id=" + c.substringAfter(' ')
                has("(pesquisa|pesquisar|procura|procurar) .+") ->
                    "app" to "https://www.youtube.com/results?search_query=" + Uri.encode(resto())
                has("(digita|digitar|escreve|escrever) .+") -> "texto" to resto()
                else -> return@withContext "comando de TV não reconhecido"
            }
            val r = py.callAttr("comando", host, pasta, tipo, valor).toString()
            conectada = r == "ok"
            if (conectada) "Comando enviado à TV." else "TV: $r"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            "Não consegui falar com a TV: ${e.message}"
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun descobrir(ctx: Context): String? {
        val nsd = ctx.getSystemService(NsdManager::class.java)
        val achado = CompletableDeferred<String?>()
        val ouvinte = object : NsdManager.DiscoveryListener {
            override fun onServiceFound(s: NsdServiceInfo) {
                nsd.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onServiceResolved(i: NsdServiceInfo) { achado.complete(i.host?.hostAddress) }
                    override fun onResolveFailed(i: NsdServiceInfo, erro: Int) {}
                })
            }
            override fun onServiceLost(s: NsdServiceInfo) {}
            override fun onDiscoveryStarted(tipo: String) {}
            override fun onDiscoveryStopped(tipo: String) {}
            override fun onStartDiscoveryFailed(tipo: String, erro: Int) { achado.complete(null) }
            override fun onStopDiscoveryFailed(tipo: String, erro: Int) {}
        }
        nsd.discoverServices("_androidtvremote2._tcp", NsdManager.PROTOCOL_DNS_SD, ouvinte)
        return try { withTimeoutOrNull(8000) { achado.await() } } finally { runCatching { nsd.stopServiceDiscovery(ouvinte) } }
    }
}
