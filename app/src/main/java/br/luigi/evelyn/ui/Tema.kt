package br.luigi.evelyn.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val Esquema = with(EvelynCores) {
    darkColorScheme(
        primary = Violeta, onPrimary = Fundo,
        primaryContainer = RoxoProfundo, onPrimaryContainer = Texto,
        secondary = VioletaClaro, onSecondary = Fundo,
        secondaryContainer = SuperficieSecundaria, onSecondaryContainer = Brilho,
        tertiary = Brilho, onTertiary = Fundo,
        background = Fundo, onBackground = Texto,
        surface = Fundo, onSurface = Texto,
        surfaceVariant = SuperficieSecundaria, onSurfaceVariant = TextoSecundario,
        surfaceContainerLowest = Fundo, surfaceContainerLow = FundoSecundario,
        surfaceContainer = Superficie, surfaceContainerHigh = SuperficieSecundaria,
        surfaceContainerHighest = SuperficieSecundaria,
        outline = TextoSecundario, outlineVariant = Borda,
        error = Erro, onError = Fundo
    )
}

@Composable
fun EvelynTema(conteudo: @Composable () -> Unit) =
    MaterialTheme(colorScheme = Esquema, typography = EvelynTipografia, shapes = Formas.material, content = conteudo)
