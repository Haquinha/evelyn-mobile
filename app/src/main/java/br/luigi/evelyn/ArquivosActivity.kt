package br.luigi.evelyn

import androidx.compose.ui.graphics.toArgb
import br.luigi.evelyn.ui.EvelynCores
import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.widget.*
import java.io.File
import kotlinx.coroutines.*

class ArquivosActivity : Activity() {
    companion object {
        var aberta = false
            private set
    }

    override fun onStart() { super.onStart(); aberta = true }
    override fun onStop() { aberta = false; super.onStop() }

    private val escopo = MainScope()
    private val n get() = Arquivos.nucleo
    private lateinit var titulo: TextView
    private lateinit var lista: ListView
    private var pasta: File? = null
    private var itens = listOf<File>()

    private fun adaptador(textos: List<String>) = object : ArrayAdapter<String>(this, android.R.layout.simple_list_item_1, textos) {
        override fun getView(i: Int, v: android.view.View?, g: android.view.ViewGroup) =
            (super.getView(i, v, g) as TextView).apply { setTextColor(EvelynCores.Texto.toArgb()); textSize = 14f }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val tela = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(24, 80, 24, 24); setBackgroundColor(EvelynCores.Fundo.toArgb())
        }
        titulo = TextView(this).apply { setTextColor(EvelynCores.VioletaClaro.toArgb()); textSize = 16f }
        val busca = EditText(this).apply {
            hint = "Buscar por nome ou .extensão"; setTextColor(EvelynCores.Texto.toArgb()); setHintTextColor(EvelynCores.TextoSecundario.toArgb()); setSingleLine()
        }
        val barra = LinearLayout(this)
        fun botao(nome: String, acao: () -> Unit) = barra.addView(Button(this).apply {
            text = nome; setTextColor(EvelynCores.VioletaClaro.toArgb()); setBackgroundColor(EvelynCores.SuperficieSecundaria.toArgb()); setOnClickListener { acao() }
        })
        botao("Buscar") {
            val t = busca.text.toString().trim()
            mostrar("Busca: $t") { if (t.startsWith(".")) n.buscar(ext = t) else n.buscar(nome = t) }
        }
        botao("Recentes") { mostrar("Recentes") { n.buscar() } }
        botao("Pastas") { entrar(n.raiz) }
        botao("Categorias") {
            val c = Nucleo.CATEGORIAS.keys.toTypedArray()
            AlertDialog.Builder(this).setItems(c) { _, i -> mostrar(c[i]) { n.buscar(cat = c[i]) } }.show()
        }
        botao("Nova pasta") {
            val base = pasta
            if (base == null) aviso("Entre em uma pasta primeiro")
            else perguntar("Nome da pasta", "") { nome -> fazer("Criando") { n.criarPasta(n.achar("${n.rel(base)}/$nome")); Arquivos.anotar(this, "pasta criada: $nome") } }
        }
        botao("Organizar") { organizar() }
        botao("Duplicatas") { mostrar("Possíveis duplicatas (mesmo conteúdo)") { n.duplicatas().flatten() } }
        botao("Lixeira") { mostrar("Lixeira") { n.lixeira.listFiles().orEmpty().toList() } }
        botao("Histórico") { pasta = null; itens = emptyList(); titulo.text = "Histórico"; lista.adapter = adaptador(Arquivos.historico(this)) }
        lista = ListView(this)
        lista.setOnItemClickListener { _, _, i, _ -> itens.getOrNull(i)?.let { if (it.isDirectory && it.parentFile != n.lixeira) entrar(it) else opcoes(it) } }
        lista.setOnItemLongClickListener { _, _, i, _ -> itens.getOrNull(i)?.let { opcoes(it) }; true }
        tela.addView(titulo); tela.addView(busca)
        tela.addView(HorizontalScrollView(this).apply { addView(barra) })
        tela.addView(lista, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(tela)
    }

    override fun onResume() {
        super.onResume()
        if (Arquivos.liberado()) entrar(pasta ?: n.raiz)
        else AlertDialog.Builder(this).setMessage("Para gerenciar arquivos, ative o acesso para a Evelyn na tela do Android.")
            .setPositiveButton("Abrir") { _, _ -> Arquivos.pedirAcesso(this) }.setNegativeButton("Agora não") { _, _ -> finish() }.show()
    }

    override fun onDestroy() { escopo.cancel(); super.onDestroy() }

    @Deprecated("") override fun onBackPressed() {
        val p = pasta
        if (p != null && p != n.raiz) entrar(p.parentFile!!) else super.onBackPressed()
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()

    private fun entrar(f: File) {
        mostrar("/" + n.rel(f)) { f.listFiles().orEmpty().filter { !it.isHidden && n.rel(it) != "Android" }
            .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })) }
        pasta = f
    }

    private fun mostrar(nome: String, carregar: () -> List<File>) {
        if (!Arquivos.liberado()) return
        pasta = null; titulo.text = "$nome · carregando…"
        escopo.launch {
            try {
                itens = withContext(Dispatchers.IO) { carregar() }
                titulo.text = "$nome · ${itens.size} itens"
                lista.adapter = adaptador(itens.map { (if (it.isDirectory) "▸ " else "") + it.name + "\n" + Arquivos.descrever(it) })
            } catch (e: Exception) { titulo.text = "Falhou: ${e.message}" }
        }
    }

    private fun fazer(nome: String, acao: () -> Unit) {
        val volta = pasta
        titulo.text = "$nome…"
        escopo.launch {
            try { withContext(Dispatchers.IO) { acao() }; aviso("Concluído") }
            catch (e: Exception) { aviso("Não consegui: ${e.message}") }
            entrar(volta ?: n.raiz)
        }
    }

    private fun perguntar(rotulo: String, inicial: String, ok: (String) -> Unit) {
        val campo = EditText(this).apply { setText(inicial) }
        AlertDialog.Builder(this).setTitle(rotulo).setView(campo)
            .setPositiveButton("OK") { _, _ -> campo.text.toString().trim().let { if (it.isNotEmpty()) ok(it) } }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun confirmar(texto: String, ok: () -> Unit) {
        AlertDialog.Builder(this).setMessage(texto).setPositiveButton("Confirmar") { _, _ -> ok() }
            .setNegativeButton("Cancelar", null).show()
    }

    private fun opcoes(f: File) {
        if (f.parentFile == n.lixeira) { confirmar("Restaurar ${f.name}?") { fazer("Restaurando") { Arquivos.restaurar(this, f) } }; return }
        val o = arrayOf("Abrir", "Propriedades", "Renomear", "Copiar para…", "Mover para…", "Excluir")
        AlertDialog.Builder(this).setTitle(f.name).setItems(o) { _, i ->
            when (i) {
                0 -> if (f.isDirectory) entrar(f) else try { Arquivos.abrir(this, f) } catch (e: Exception) { aviso("Nenhum app abre esse arquivo") }
                1 -> AlertDialog.Builder(this).setMessage(Arquivos.descrever(f)).show()
                2 -> perguntar("Novo nome", f.name) { nome ->
                    fazer("Renomeando") {
                        require('/' !in nome) { "nome inválido" }
                        n.mover(f, File(f.parentFile, nome)); Arquivos.anotar(this, "renomeado: ${f.name} → $nome")
                    }
                }
                3, 4 -> perguntar("Pasta de destino", n.rel(f.parentFile!!)) { destino ->
                    fazer(if (i == 3) "Copiando" else "Movendo") {
                        val para = n.achar("$destino/${f.name}")
                        if (i == 3) n.copiar(f, para) else n.mover(f, para)
                        Arquivos.anotar(this, (if (i == 3) "copiado: " else "movido: ") + "${n.rel(f)} → ${n.rel(para)}")
                    }
                }
                5 -> confirmar("Enviar ${f.name} para a lixeira?") { fazer("Excluindo") { Arquivos.excluir(this, f) } }
            }
        }.show()
    }

    private fun organizar() {
        val alvo = pasta?.takeIf { it != n.raiz } ?: n.achar("Download")
        escopo.launch {
            val plano = withContext(Dispatchers.IO) { n.plano(alvo) }
            if (plano.isEmpty()) aviso("Nada para organizar em ${alvo.name}")
            else confirmar(Arquivos.previa(plano)) { fazer("Organizando") { Arquivos.organizar(this@ArquivosActivity, plano) } }
        }
    }
}
