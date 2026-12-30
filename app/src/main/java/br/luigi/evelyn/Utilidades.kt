package br.luigi.evelyn

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.provider.AlarmClock
import org.json.JSONObject

fun utilidade(ctx: Context, nome: String, a: JSONObject): String? = try {
    fun abrir(i: Intent) = ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    when (nome) {
        "alarme" -> {
            val h = a.optInt("hora", -1); val m = a.optInt("minuto", 0)
            if (h !in 0..23 || m !in 0..59) "horário inválido" else {
                abrir(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h)
                    .putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                "pedido enviado ao relógio"
            }
        }
        "timer" -> {
            val s = a.optInt("segundos")
            if (s !in 1..86400) "duração inválida" else {
                abrir(Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, s)
                    .putExtra(AlarmClock.EXTRA_SKIP_UI, true))
                "pedido enviado ao relógio"
            }
        }
        "lanterna" -> {
            val cm = ctx.getSystemService(CameraManager::class.java)
            val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
            cm.setTorchMode(id, a.optBoolean("ligar"))
            "ok"
        }
        "pesquisar" -> {
            abrir(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(a.optString("termo")))))
            "busca aberta; use ler_tela para ver os resultados"
        }
        else -> null
    }
} catch (e: Exception) {
    "falhou: ${e.message}"
}
