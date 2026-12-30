package br.luigi.evelyn

import android.content.Intent
import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.util.Calendar

val Fundo = Color(0xFF09090D)
val Noite = Color(0xFF17111F)
val Roxo = Color(0xFF38204D)
val Violeta = Color(0xFF9165C8)
val Lavanda = Color(0xFFC2A6E8)
val Cinza = Color(0xFF9A98A6)
val Pagina = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Agente.carregar(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Violeta, onPrimary = Fundo, background = Fundo, surface = Fundo,
                surfaceContainer = Noite, secondaryContainer = Roxo, onSurfaceVariant = Cinza
            )) { Grimorio() }
        }
    }

    @Composable
    fun Grimorio() {
        var aba by remember { mutableStateOf(0) }
        val abas = listOf("☾" to "Início", "✦" to "Conversas", "⚒" to "Ferramentas", "❦" to "Memória", "⚙" to "Ajustes")
        val ouvir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.let { dito -> Agente.enviar(this, dito); aba = 1 }
        }
        val falar = {
            try {
                ouvir.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"))
            } catch (e: Exception) { Agente.erro = "Sem reconhecimento de voz" }
        }
        Scaffold(Modifier.imePadding(), bottomBar = {
            NavigationBar {
                abas.forEachIndexed { i, (icone, nome) ->
                    NavigationBarItem(aba == i, { aba = i }, { Text(icone, fontSize = 20.sp) },
                        label = { Text(nome, fontSize = 10.sp, maxLines = 1) })
                }
            }
        }) { espaco ->
            Crossfade(aba, Modifier.padding(espaco).padding(horizontal = 16.dp), label = "aba") {
                Column(Modifier.fillMaxSize()) {
                    when (it) {
                        0 -> Inicio(falar) { aba = 1 }
                        1 -> Conversa(falar)
                        2 -> Ferramentas()
                        3 -> Grimorios()
                        else -> Ajustes()
                    }
                }
            }
        }
    }

    // Troque o símbolo pela arte oficial quando ela estiver pronta.
    @Composable
    fun Retrato(tamanho: Int) {
        val brilho by rememberInfiniteTransition(label = "b").animateFloat(
            0.35f, 1f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "a")
        Box(Modifier.size(tamanho.dp).background(Noite, CircleShape)
            .border(2.dp, Violeta.copy(alpha = if (Agente.ocupada) brilho else 0.5f), CircleShape),
            contentAlignment = Alignment.Center) { Text("☾", color = Lavanda, fontSize = (tamanho / 2).sp) }
    }

    @Composable
    fun Titulo(texto: String) = Text(texto, Modifier.padding(vertical = 12.dp), color = Lavanda,
        fontFamily = FontFamily.Serif, fontSize = 24.sp)

    @Composable
    fun Cartao(cor: Color = Noite, aoTocar: (() -> Unit)? = null, conteudo: @Composable ColumnScope.() -> Unit) {
        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(cor, Pagina).border(1.dp, Roxo, Pagina)
            .then(if (aoTocar != null) Modifier.clickable { aoTocar() } else Modifier).padding(12.dp), content = conteudo)
    }

    @Composable
    fun Campo(falar: () -> Unit, depois: () -> Unit) {
        var entrada by remember { mutableStateOf("") }
        Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(entrada, { entrada = it }, Modifier.weight(1f), maxLines = 4,
                shape = Pagina, placeholder = { Text("Sussurre algo…") })
            TextButton(onClick = falar, enabled = !Agente.ocupada) { Text("🎤", fontSize = 20.sp) }
            if (Agente.ocupada) TextButton(onClick = { Agente.parar() }) { Text("■", fontSize = 22.sp) }
            else TextButton(enabled = entrada.isNotBlank(), onClick = {
                Agente.enviar(this@MainActivity, entrada); entrada = ""; depois()
            }) { Text("➤", fontSize = 22.sp) }
        }
    }

    @Composable
    fun ColumnScope.Inicio(falar: () -> Unit, conversar: () -> Unit) {
        val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val oi = if (hora in 5..11) "Bom dia" else if (hora in 12..17) "Boa tarde" else "Boa noite"
        var pode by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { while (true) { pode = Controle.ativo != null; delay(1000) } }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(24.dp))
            Retrato(150)
            Titulo("$oi, Luigi")
            Text(if (Agente.ocupada) "Evelyn está tramando algo…" else if (pode) "Desperta · controle ativo" else "Desperta · sem controle da tela", color = Cinza)
            Microfone()
            Button(onClick = conversar, Modifier.padding(16.dp), shape = Pagina) { Text("Abrir o grimório") }
            Agente.historico.takeLast(3).forEach { (_, msg) -> Cartao(aoTocar = conversar) { Text(msg, maxLines = 2, color = Cinza) } }
        }
        Campo(falar, conversar)
    }

    @Composable
    fun Microfone() {
        val ligar = { startForegroundService(Intent(this, Escuta::class.java)); Unit }
        val pedir = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) ligar()
            else Agente.erro = "Sem permissão do microfone"
        }
        Row {
            if (!Escuta.ligada) TextButton(onClick = {
                pedir.launch(arrayOf(Manifest.permission.RECORD_AUDIO, "android.permission.POST_NOTIFICATIONS"))
            }) { Text("Ligar escuta") }
            else {
                TextButton(onClick = { Escuta.alternarMudo() }) { Text(if (Escuta.mudo) "Desmutar" else "Mutar") }
                TextButton(onClick = { stopService(Intent(this@MainActivity, Escuta::class.java)) }) { Text("Desligar") }
            }
        }
        if (Agente.erro.isNotEmpty()) Text(Agente.erro, color = MaterialTheme.colorScheme.error)
    }

    @Composable
    fun ColumnScope.Conversa(falar: () -> Unit) {
        Titulo("Conversas")
        Painel()
        LazyColumn(Modifier.weight(1f), reverseLayout = true) {
            if (Agente.ocupada) item { Row { Retrato(32); Text("  escrevendo…", color = Cinza) } }
            items(Agente.historico.asReversed()) { (papel, msg) ->
                if (papel == "user") Row(Modifier.padding(start = 48.dp)) { Cartao(Roxo) { Text(marcado(msg)) } }
                else Row(Modifier.padding(end = 16.dp)) {
                    Retrato(32); Spacer(Modifier.width(8.dp)); Cartao { Text(marcado(msg)) }
                }
            }
        }
        if (Agente.erro.isNotEmpty()) Text(Agente.erro, color = MaterialTheme.colorScheme.error)
        Campo(falar) {}
    }

    @Composable
    fun Painel() {
        if (!Agente.ocupada && Agente.passos.isEmpty()) return
        var agora by remember { mutableStateOf(System.currentTimeMillis()) }
        LaunchedEffect(Agente.ocupada) { while (Agente.ocupada) { agora = System.currentTimeMillis(); delay(1000) } }
        Cartao {
            Text("Objetivo: " + Agente.objetivo, color = Lavanda, maxLines = 2)
            val estado = if (!Agente.ocupada) "Encerrada" else if (Agente.pausada) "Pausada" else "Executando"
            Text("$estado · ${(agora - Agente.inicio).coerceAtLeast(0) / 1000}s", color = Cinza, fontSize = 12.sp)
            Agente.passos.takeLast(4).forEach { Text(it, color = Cinza, fontSize = 12.sp, maxLines = 1) }
            if (Agente.ocupada) Row {
                TextButton(onClick = {
                    Agente.pausada = !Agente.pausada
                    if (!Agente.pausada) moveTaskToBack(true)
                }) { Text(if (Agente.pausada) "Retomar" else "Pausar") }
                TextButton(onClick = { Agente.parar() }) { Text("Cancelar") }
            }
        }
    }

    private fun marcado(t: String): AnnotatedString = buildAnnotatedString {
        t.split("**").forEachIndexed { i, parte ->
            if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = Lavanda)) { append(parte) }
            else append(parte)
        }
    }

    @Composable
    fun Ferramentas() {
        Titulo("Ferramentas")
        val lista = listOf(
            "✋ Controle do Android" to "Toque aqui para ativar a acessibilidade",
            "▶ Apps" to "Diga: abre o YouTube",
            "⌕ Pesquisa" to "Diga: pesquisa receita de bolo",
            "⏰ Alarme" to "Diga: me acorda às 7",
            "⌛ Timer" to "Diga: timer de 5 minutos",
            "🔦 Lanterna" to "Diga: liga a lanterna")
        LazyColumn {
            items(lista) { (nome, desc) ->
                Cartao(aoTocar = if (nome.startsWith("✋")) ({ startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) else null) {
                    Text(nome, color = Lavanda, fontFamily = FontFamily.Serif)
                    Text(desc, color = Cinza, fontSize = 12.sp)
                }
            }
        }
    }

    @Composable
    fun ColumnScope.Grimorios() {
        var categoria by remember { mutableStateOf(CATEGORIAS[0]) }
        var nova by remember { mutableStateOf("") }
        Titulo("Grimório de memórias")
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            CATEGORIAS.forEach { c -> TextButton(onClick = { categoria = c }) { Text(c, color = if (c == categoria) Lavanda else Cinza) } }
        }
        LazyColumn(Modifier.weight(1f)) {
            items(Memoria.itens.filter { it.first == categoria }.asReversed()) { item ->
                Cartao {
                    Text(item.second, fontFamily = FontFamily.Serif)
                    TextButton(onClick = { Memoria.apagar(this@MainActivity, item) }) { Text("Apagar", fontSize = 12.sp) }
                }
            }
        }
        if (categoria != "Atividades") Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(nova, { nova = it }, Modifier.weight(1f), placeholder = { Text("Nova página") })
            TextButton(onClick = { Memoria.guardar(this@MainActivity, categoria, nova); nova = "" }) { Text("Guardar") }
        }
    }

    @Composable
    fun Ajustes() {
        val prefs = remember { getSharedPreferences("evelyn", MODE_PRIVATE) }
        val campos = listOf(
            Triple("chave", "Chave do Gemini", ""), Triple("modelo", "Modelo", "gemini-flash-latest"),
            Triple("voz", "Voz", "pt-BR-FranciscaNeural"), Triple("rate", "Velocidade", "+0%"),
            Triple("pitch", "Tom", "+0Hz"), Triple("persona", "Persona", ""))
        val valores = remember { mutableStateMapOf<String, String>().apply { campos.forEach { put(it.first, prefs.getString(it.first, it.third)!!) } } }
        var salvo by remember { mutableStateOf(false) }
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Titulo("Ajustes")
            campos.forEach { (id, nome, _) ->
                OutlinedTextField(valores[id]!!, { valores[id] = it; salvo = false }, Modifier.fillMaxWidth(),
                    label = { Text(nome) }, singleLine = id != "persona", maxLines = 10)
            }
            Button(onClick = {
                prefs.edit().apply { valores.forEach { putString(it.key, it.value.trim()) } }.apply()
                salvo = true
            }) { Text(if (salvo) "Salvo ✓" else "Salvar") }
            TextButton(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Ativar acessibilidade") }
        }
    }
}
