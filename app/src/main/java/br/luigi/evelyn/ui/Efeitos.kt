package br.luigi.evelyn.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Brilho em volta da forma, sem blur: três contornos translúcidos. `forca` é lida só no desenho. */
fun Modifier.brilhoVioleta(
    forma: Shape = Formas.Pagina,
    raio: Dp = 8.dp,
    cor: Color = EvelynCores.Violeta,
    forca: () -> Float = { 1f }
) = drawBehind {
    val contorno = forma.createOutline(size, layoutDirection, this)
    val f = forca().coerceIn(0f, 1f)
    for (i in 3 downTo 1) {
        drawOutline(contorno, cor.copy(alpha = Transparencia.brilho * f / (i + 1)), style = Stroke(raio.toPx() * 2 * i / 3))
    }
}

fun Modifier.sombraSuave(forma: Shape = Formas.Pagina, elevacao: Dp = Elevacao.media) =
    shadow(elevacao, forma, clip = false, ambientColor = EvelynCores.RoxoProfundo, spotColor = EvelynCores.RoxoProfundo)

fun Modifier.bordaSutil(forma: Shape = Formas.Pagina, cor: Color = EvelynCores.Borda) =
    border(Medida.borda, cor, forma)

fun Modifier.superficieGradiente(
    forma: Shape = Formas.Pagina,
    cores: List<Color> = listOf(EvelynCores.SuperficieSecundaria, EvelynCores.Superficie)
) = background(Brush.linearGradient(cores), forma)

/** "Vidro escuro" por transparência; não desfoca o que está atrás (blur pesa em aparelho modesto). */
fun Modifier.vidroEscuro(forma: Shape = Formas.Pagina) =
    background(EvelynCores.Superficie.copy(alpha = Transparencia.vidro), forma)
        .border(Medida.borda, EvelynCores.VioletaClaro.copy(alpha = 0.18f), forma)

fun Modifier.fundoArcano() = drawWithCache {
    val aura = Brush.radialGradient(
        listOf(EvelynCores.RoxoProfundo.copy(alpha = 0.28f), Color.Transparent),
        center = Offset(size.width / 2, 0f),
        radius = size.maxDimension.coerceAtLeast(1f) * 0.6f
    )
    onDrawBehind {
        drawRect(EvelynCores.Fundo)
        drawRect(aura)
    }
}
