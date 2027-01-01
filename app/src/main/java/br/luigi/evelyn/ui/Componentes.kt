package br.luigi.evelyn.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

@Composable
fun BotaoPrimario(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true) {
    Button(aoTocar, modifier.heightIn(min = Medida.toqueMinimo), ativo, shape = Formas.Pagina) { Text(texto) }
}

@Composable
fun BotaoSecundario(texto: String, aoTocar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true) {
    OutlinedButton(
        aoTocar, modifier.heightIn(min = Medida.toqueMinimo), ativo, shape = Formas.Pagina,
        border = BorderStroke(Medida.borda, EvelynCores.Violeta.copy(alpha = if (ativo) 1f else Transparencia.desativado))
    ) { Text(texto) }
}

@Composable
fun BotaoIcone(aoTocar: () -> Unit, modifier: Modifier = Modifier, ativo: Boolean = true, icone: @Composable () -> Unit) {
    IconButton(aoTocar, modifier.size(Medida.toqueMinimo), ativo) { icone() }
}

@Composable
fun CampoTexto(
    valor: String,
    aoMudar: (String) -> Unit,
    modifier: Modifier = Modifier,
    rotulo: String? = null,
    dica: String? = null,
    umaLinha: Boolean = true,
    maxLinhas: Int = if (umaLinha) 1 else 6,
    erro: Boolean = false,
    teclado: KeyboardOptions = KeyboardOptions.Default,
    acoes: KeyboardActions = KeyboardActions.Default
) {
    OutlinedTextField(
        value = valor, onValueChange = aoMudar, modifier = modifier,
        label = rotulo?.let { { Text(it) } }, placeholder = dica?.let { { Text(it) } },
        singleLine = umaLinha, maxLines = maxLinhas, isError = erro,
        keyboardOptions = teclado, keyboardActions = acoes, shape = Formas.Pagina
    )
}

@Composable
fun Cartao(
    modifier: Modifier = Modifier,
    cor: Color = EvelynCores.Superficie,
    forma: Shape = Formas.Pagina,
    aoTocar: (() -> Unit)? = null,
    conteudo: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier.fillMaxWidth().clip(forma).background(cor).bordaSutil(forma)
            .then(if (aoTocar != null) Modifier.clickable(onClick = aoTocar) else Modifier)
            .padding(Espaco.m),
        content = conteudo
    )
}

@Composable
fun Painel(titulo: String, modifier: Modifier = Modifier, conteudo: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().superficieGradiente().bordaSutil().padding(Espaco.l)) {
        Text(titulo, color = EvelynCores.VioletaClaro, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(Espaco.s))
        conteudo()
    }
}

@Composable
fun SuperficieBrilhante(
    modifier: Modifier = Modifier,
    forma: Shape = Formas.Pagina,
    pulsar: Boolean = false,
    conteudo: @Composable BoxScope.() -> Unit
) {
    val forca = pulso(ativo = pulsar)
    Box(
        modifier.brilhoVioleta(forma) { forca.value }.background(EvelynCores.Superficie, forma)
            .bordaSutil(forma, EvelynCores.Violeta).padding(Espaco.l),
        content = conteudo
    )
}

@Composable
fun Etiqueta(texto: String, selecionada: Boolean, aoTocar: () -> Unit, modifier: Modifier = Modifier) {
    FilterChip(selecionada, aoTocar, { Text(texto) }, modifier, shape = Formas.Pilula)
}

@Composable
fun Divisor(modifier: Modifier = Modifier) =
    HorizontalDivider(modifier.padding(vertical = Espaco.s), Medida.borda, EvelynCores.Borda)

enum class Estado(val cor: Color) {
    Inativo(EvelynCores.TextoSecundario),
    Ativo(EvelynCores.Violeta),
    Sucesso(EvelynCores.Sucesso),
    Alerta(EvelynCores.Alerta),
    Erro(EvelynCores.Erro)
}

/** Sempre com texto: o estado não depende só da cor. */
@Composable
fun IndicadorEstado(estado: Estado, texto: String, modifier: Modifier = Modifier, pulsar: Boolean = false) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(Medida.ponto).pulsando(pulsar).background(estado.cor, Formas.Pilula))
        Spacer(Modifier.width(Espaco.s))
        Text(texto, color = EvelynCores.TextoSecundario, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun Carregando(modifier: Modifier = Modifier, texto: String? = null) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(Medida.carregando), strokeWidth = Medida.bordaForte, trackColor = EvelynCores.Borda)
        if (texto != null) {
            Spacer(Modifier.width(Espaco.m))
            Text(texto, color = EvelynCores.TextoSecundario)
        }
    }
}

@Composable
fun Dialogo(
    titulo: String,
    mensagem: String,
    confirmar: String,
    aoConfirmar: () -> Unit,
    aoFechar: () -> Unit,
    cancelar: String = "Cancelar",
    destrutivo: Boolean = false
) {
    AlertDialog(
        onDismissRequest = aoFechar,
        title = { Text(titulo) },
        text = { Text(mensagem) },
        confirmButton = {
            TextButton(aoConfirmar) { Text(confirmar, color = if (destrutivo) EvelynCores.Erro else EvelynCores.VioletaClaro) }
        },
        dismissButton = { TextButton(aoFechar) { Text(cancelar) } },
        shape = Formas.Dialogo,
        containerColor = EvelynCores.SuperficieSecundaria
    )
}

data class Destino(val icone: String, val nome: String)

@Composable
fun BarraNavegacao(destinos: List<Destino>, atual: Int, aoEscolher: (Int) -> Unit, modifier: Modifier = Modifier) {
    NavigationBar(modifier, containerColor = EvelynCores.Superficie) {
        destinos.forEachIndexed { i, d ->
            NavigationBarItem(
                selected = atual == i, onClick = { aoEscolher(i) },
                icon = { Text(d.icone, style = MaterialTheme.typography.titleLarge) },
                label = { Text(d.nome, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
            )
        }
    }
}
