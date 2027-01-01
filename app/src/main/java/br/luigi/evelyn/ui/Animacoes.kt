package br.luigi.evelyn.ui

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.random.Random

object Duracao {
    const val rapida = 150
    const val media = 250
    const val pulso = 1400
    const val particulas = 12000
}

object Transicoes {
    val surgir = fadeIn(tween(Duracao.media, easing = FastOutSlowInEasing))
    val sumir = fadeOut(tween(Duracao.rapida))
    val crescer = surgir + scaleIn(tween(Duracao.media, easing = FastOutSlowInEasing), initialScale = 0.92f)
    val encolher = sumir + scaleOut(tween(Duracao.rapida), targetScale = 0.92f)
}

@Composable
fun Aparecer(visivel: Boolean, modifier: Modifier = Modifier, comEscala: Boolean = false, conteudo: @Composable () -> Unit) {
    AnimatedVisibility(
        visivel, modifier,
        enter = if (comEscala) Transicoes.crescer else Transicoes.surgir,
        exit = if (comEscala) Transicoes.encolher else Transicoes.sumir
    ) { conteudo() }
}

/** Respeita "remover animações" do Android. */
@Composable
fun animacoesLigadas(): Boolean {
    val contexto = LocalContext.current
    return remember {
        Settings.Global.getFloat(contexto.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
}

/** Vai e volta entre min e 1. Leia o valor no desenho para não recompor a cada quadro. */
@Composable
fun pulso(min: Float = 0.35f, ativo: Boolean = true): State<Float> {
    if (!ativo || !animacoesLigadas()) return remember { mutableStateOf(1f) }
    return rememberInfiniteTransition(label = "pulso").animateFloat(
        min, 1f, infiniteRepeatable(tween(Duracao.pulso), RepeatMode.Reverse), label = "pulso"
    )
}

fun Modifier.pulsando(ativo: Boolean = true) = composed {
    val valor = pulso(0.5f, ativo)
    graphicsLayer { alpha = valor.value }
}

/** Poeira violeta subindo devagar. Use só em telas em destaque. */
@Composable
fun Particulas(modifier: Modifier = Modifier, quantidade: Int = 18) {
    if (!animacoesLigadas()) return
    val pontos = remember(quantidade) { List(quantidade) { Triple(Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    val tempo = rememberInfiniteTransition(label = "particulas").animateFloat(
        0f, 1f, infiniteRepeatable(tween(Duracao.particulas, easing = LinearEasing)), label = "tempo"
    )
    Canvas(modifier) {
        val t = tempo.value
        pontos.forEach { (x, y, brilho) ->
            val altura = (y - t + 1f) % 1f
            // some perto das pontas, para não "pular" ao reiniciar
            val borda = (minOf(altura, 1f - altura) * 5f).coerceAtMost(1f)
            drawCircle(
                EvelynCores.Brilho.copy(alpha = (0.1f + brilho * 0.25f) * borda),
                radius = (1f + brilho).dp.toPx(),
                center = Offset(x * size.width, altura * size.height)
            )
        }
    }
}
