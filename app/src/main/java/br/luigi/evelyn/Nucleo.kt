package br.luigi.evelyn

import java.io.File
import java.security.MessageDigest
import java.util.zip.ZipFile

/** Operações de arquivo em Kotlin puro (testáveis fora do Android). Nunca sobrescreve. */
class Nucleo(raiz: File) {
    val raiz: File = raiz.canonicalFile
    val lixeira = File(this.raiz, ".evelyn_lixeira")

    companion object {
        val CATEGORIAS = linkedMapOf(
            "Imagens" to "jpg jpeg png gif webp heic bmp", "Vídeos" to "mp4 mkv webm mov avi 3gp",
            "Documentos" to "pdf doc docx odt txt rtf xls xlsx ppt pptx csv epub",
            "Áudios" to "mp3 m4a ogg opus wav flac aac", "Compactados" to "zip rar 7z tar gz",
            "Projetos" to "py kt java js ts html css json md xml sh kts lua c cpp"
        )
        fun categoria(f: File) = CATEGORIAS.entries.firstOrNull { f.extension.lowercase() in it.value.split(" ") }?.key ?: "Outros"
    }

    private fun simples(s: String) = java.text.Normalizer.normalize(s.lowercase(), java.text.Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "").replace(Regex("[_\\-]+"), " ")

    fun combina(arquivo: String, pedido: String) = simples(arquivo).let { a -> simples(pedido).split(" ").all { it in a } }

    /** Resolve um caminho relativo e recusa o que sai da raiz ou é protegido. */
    fun achar(caminho: String): File {
        val f = File(raiz, caminho.removePrefix(raiz.path).trim('/')).canonicalFile
        require(f == raiz || f.path.startsWith(raiz.path + "/")) { "fora do armazenamento" }
        require(rel(f) != "Android" && !rel(f).startsWith("Android/")) { "pasta protegida do sistema" }
        return f
    }

    fun rel(f: File) = f.path.removePrefix(raiz.path).trim('/')

    fun todos(base: File = raiz): Sequence<File> = base.walkTopDown().maxDepth(10)
        .onEnter { it == base || (!it.isHidden && rel(it) != "Android") }
        .filter { it.isFile && !it.isHidden }.take(30000)

    fun contem(f: File, palavra: String): Boolean = try {
        when {
            f.length() > 2_000_000 -> false
            f.extension.lowercase() == "docx" -> ZipFile(f).use { z ->
                z.getInputStream(z.getEntry("word/document.xml")).bufferedReader().readText()
                    .replace(Regex("<[^>]+>"), "").contains(palavra, true)
            }
            categoria(f) == "Projetos" || f.extension.lowercase() in listOf("txt", "csv", "rtf") ->
                f.readText().contains(palavra, true)
            else -> false
        }
    } catch (e: Exception) { false }

    fun buscar(nome: String = "", ext: String = "", cat: String = "", desde: Long = 0, ate: Long = Long.MAX_VALUE,
               conteudo: String = "", porTamanho: Boolean = false, limite: Int = 50): List<File> {
        val achados = todos().filter {
            combina(it.name, nome) && (ext.isBlank() || it.extension.equals(ext.trimStart('.'), true)) &&
                (cat.isBlank() || categoria(it) == cat) && it.lastModified() in desde..ate &&
                (conteudo.isBlank() || contem(it, conteudo))
        }.toList()
        return (if (porTamanho) achados.sortedByDescending { it.length() } else achados.sortedByDescending { it.lastModified() }).take(limite)
    }

    fun hash(f: File): String {
        val d = MessageDigest.getInstance("SHA-256")
        f.inputStream().use { s -> val b = ByteArray(65536); while (true) { val n = s.read(b); if (n < 0) break; d.update(b, 0, n) } }
        return d.digest().joinToString("") { "%02x".format(it) }
    }

    fun duplicatas(): List<List<File>> = todos().filter { it.length() > 0 }.groupBy { it.length() }.values
        .filter { it.size > 1 }.flatMap { g -> g.groupBy { hash(it) }.values.filter { it.size > 1 } }

    private fun livre(destino: File): File {
        var f = destino; var n = 2
        while (f.exists()) {
            val ext = if (destino.extension.isEmpty()) "" else ".${destino.extension}"
            f = File(destino.parentFile, "${destino.nameWithoutExtension} ($n)$ext"); n++
        }
        return f
    }

    fun criarPasta(f: File) { check(!f.exists()) { "já existe" }; check(f.mkdirs()) { "não foi possível criar" } }

    fun mover(de: File, para: File) {
        check(de.exists()) { "origem não existe" }
        check(de != raiz && de.parentFile != null) { "não posso mover a raiz" }
        check(!para.exists()) { "já existe um item com esse nome no destino" }
        check(!para.path.startsWith(de.path + "/")) { "destino dentro da origem" }
        para.parentFile?.mkdirs()
        check(de.renameTo(para)) { "o Android recusou a operação" }
    }

    fun copiar(de: File, para: File) {
        check(de.exists() && !para.exists()) { "origem ausente ou destino já existe" }
        check(!para.path.startsWith(de.path + "/")) { "destino dentro da origem" }
        check(de.copyRecursively(para, overwrite = false)) { "cópia incompleta" }
        if (de.isFile) check(hash(de) == hash(para)) { "a cópia não confere" }
    }

    /** Move para a lixeira e devolve o item lá dentro. */
    fun excluir(f: File): File {
        val alvo = livre(File(lixeira, "${System.currentTimeMillis()}_${f.name}"))
        mover(f, alvo)
        return alvo
    }

    /** Prévia: só os arquivos soltos na pasta, sem tocar em subpastas. */
    fun plano(pasta: File): List<Pair<File, File>> = pasta.listFiles().orEmpty()
        .filter { it.isFile && !it.isHidden && categoria(it) != "Outros" }
        .map { it to livre(File(File(pasta, categoria(it)), it.name)) }
}
