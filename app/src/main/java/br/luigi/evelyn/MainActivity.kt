package br.luigi.evelyn

import android.os.Bundle
import android.content.Intent
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFFB18CFF), background = Color(0xFF121015), surface = Color(0xFF121015)
            )) { Surface(Modifier.fillMaxSize()) { Tela() } }
        }
    }

    @Composable
    fun Tela() {
        val prefs = remember { getSharedPreferences("evelyn", MODE_PRIVATE) }
        var chave by remember { mutableStateOf(prefs.getString("chave", "")!!) }
        var modelo by remember { mutableStateOf(prefs.getString("modelo", "gemini-flash-latest")!!) }
        var persona by remember { mutableStateOf(prefs.getString("persona", "")!!) }
        var config by remember { mutableStateOf(chave.isBlank()) }
        var entrada by remember { mutableStateOf("") }
        LaunchedEffect(Unit) { Agente.carregar(this@MainActivity) }
        val ouvir = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
            it.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
                ?.let { dito -> Agente.enviar(this@MainActivity, dito) }
        }

        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
            Row {
                TextButton(onClick = { config = !config }) { Text("Configurar") }
                TextButton(onClick = { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Acessibilidade") }
                TextButton(onClick = { Agente.parar() }) { Text("Parar") }
            }
            if (config) {
                OutlinedTextField(chave, { chave = it }, Modifier.fillMaxWidth(), label = { Text("Chave do Gemini") }, singleLine = true)
                OutlinedTextField(modelo, { modelo = it }, Modifier.fillMaxWidth(), label = { Text("Modelo") }, singleLine = true)
                OutlinedTextField(persona, { persona = it }, Modifier.fillMaxWidth().weight(1f), label = { Text("Persona (cole aqui)") })
                Button(onClick = {
                    prefs.edit().putString("chave", chave.trim()).putString("modelo", modelo.trim())
                        .putString("persona", persona).apply()
                    config = false
                }) { Text("Salvar") }
            } else {
                LazyColumn(Modifier.weight(1f), reverseLayout = true) {
                    items(Agente.historico.asReversed()) { (papel, msg) ->
                        Text((if (papel == "user") "Você: " else "Evelyn: ") + msg, Modifier.padding(vertical = 6.dp))
                    }
                }
                if (Agente.erro.isNotEmpty()) Text(Agente.erro, color = MaterialTheme.colorScheme.error)
                OutlinedTextField(entrada, { entrada = it }, Modifier.fillMaxWidth(), label = { Text("Fala com ela") })
                Row {
                    Button(enabled = !Agente.ocupada && entrada.isNotBlank(), onClick = {
                        Agente.enviar(this@MainActivity, entrada); entrada = ""
                    }) { Text(if (Agente.ocupada) "..." else "Enviar") }
                    TextButton(enabled = !Agente.ocupada, onClick = {
                        try {
                            ouvir.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR"))
                        } catch (e: Exception) { Agente.erro = "Sem reconhecimento de voz" }
                    }) { Text("🎤 Falar") }
                }
            }
        }
    }
}
