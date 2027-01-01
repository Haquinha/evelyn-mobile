package br.luigi.evelyn.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object Espaco {
    val xxs = 2.dp
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object Medida {
    val borda = 1.dp
    val bordaForte = 2.dp
    val toqueMinimo = 48.dp
    val ponto = 8.dp
    val carregando = 24.dp
}

object Elevacao {
    val nenhuma = 0.dp
    val baixa = 2.dp
    val media = 6.dp
    val alta = 12.dp
}

object Transparencia {
    const val vidro = 0.72f
    const val brilho = 0.35f
    const val desativado = 0.38f
}

object Formas {
    /** Canto cortado em diagonal: a "página do grimório" que o app já usa. */
    val Pagina = CutCornerShape(topStart = 12.dp, bottomEnd = 12.dp)
    val Suave = RoundedCornerShape(12.dp)
    val Dialogo = CutCornerShape(topStart = 20.dp, bottomEnd = 20.dp)
    val Pilula = CircleShape

    val material = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = Suave,
        large = RoundedCornerShape(16.dp),
        extraLarge = RoundedCornerShape(24.dp)
    )
}
