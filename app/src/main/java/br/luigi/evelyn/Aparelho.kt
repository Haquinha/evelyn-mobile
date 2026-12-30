package br.luigi.evelyn

import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.*
import android.provider.Settings
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.*

/** Informações e controles do celular, sem LLM. Devolve null quando o pedido não é local. */
object Aparelho {
    private var lanterna: Boolean? = null
    private var observando = false

    fun observar(ctx: Context) {
        if (observando) return
        observando = true
        ctx.applicationContext.getSystemService(android.hardware.camera2.CameraManager::class.java).registerTorchCallback(
            object : android.hardware.camera2.CameraManager.TorchCallback() {
                override fun onTorchModeChanged(id: String, ligada: Boolean) { if (id == "0") lanterna = ligada }
            }, Handler(Looper.getMainLooper()))
    }

    fun responder(ctx: Context, pedido: String): String? {
        val t = Normalizer.normalize(pedido.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}|[?!.,]"), "").replace("-", "").replace(Regex("\\bevelyn\\b"), "").trim()
        fun e(p: String) = Regex(p).matches(t)
        fun abrir(acao: String, dados: Uri? = null) =
            ctx.startActivity(Intent(acao, dados).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val pt = Locale("pt", "BR")
        return try {
            when {
                e("(que horas sao|que hora e|horas)( agora)?") -> "São " + SimpleDateFormat("HH:mm", pt).format(Date()) + "."
                e("(que|qual)( e o)? (dia|data)( e)?( hoje| de hoje)?") ->
                    "Hoje é " + SimpleDateFormat("EEEE, d 'de' MMMM 'de' yyyy", pt).format(Date()) + "."
                e("(quanto (tenho )?de |qual (e )?(a )?|como esta a )?bateria( eu tenho| tenho)?") -> bateria(ctx)
                e("(quanto |qual )?(de )?(espaco|armazenamento)( livre| disponivel)?( eu)?( tenho)?( livre| disponivel)?") -> {
                    val s = StatFs(Environment.getDataDirectory().path)
                    "%.1f GB livres de %.1f GB.".format(pt, s.availableBytes / 1e9, s.totalBytes / 1e9)
                }
                e("(estou |to )?(conectad[oa]|com)( a| na)? internet|(como esta a )?(internet|conexao)") -> internet(ctx)
                e("(o )?(meu )?wifi( esta)?( ligado)?") ->
                    if (ctx.getSystemService(WifiManager::class.java).isWifiEnabled) "O Wi-Fi está ligado." else "O Wi-Fi está desligado."
                e("(o )?(meu )?bluetooth( esta)?( ligado)?") -> {
                    val a = ctx.getSystemService(BluetoothManager::class.java).adapter
                    if (a?.isEnabled == true) "O Bluetooth está ligado." else "O Bluetooth está desligado."
                }
                e("(qual (e )?(o )?)?(modelo do (meu )?celular|meu celular|versao do android)") ->
                    "${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}."
                e("(aumenta|aumentar|sobe) o volume|mais volume") -> volume(ctx, AudioManager.ADJUST_RAISE)
                e("(abaixa|abaixar|diminui|diminuir) o volume|menos volume") -> volume(ctx, AudioManager.ADJUST_LOWER)
                e("(silencia|silenciar|muta)( o volume| o som)?") -> volume(ctx, AudioManager.ADJUST_MUTE)
                e("(qual (e )?(o )?)?volume") -> volume(ctx, AudioManager.ADJUST_SAME)
                e("(qual (e )?(o )?)?brilho") ->
                    "Brilho em cerca de ${Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) * 100 / 255}%."
                e("(coloca |ajusta |poe )?(o )?brilho (em |para |no )?\\d{1,3} ?%?") -> {
                    if (!Settings.System.canWrite(ctx)) {
                        abrir(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${ctx.packageName}"))
                        "Preciso da permissão para mudar o brilho. Ative na tela que abri e peça de novo."
                    } else {
                        val n = Regex("\\d+").find(t)!!.value.toInt().coerceIn(1, 100)
                        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
                        Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, n * 255 / 100)
                        "Brilho ajustado para $n%."
                    }
                }
                e("(a )?lanterna( esta)?( ligada| acesa)?") ->
                    when (lanterna) { true -> "A lanterna está ligada."; false -> "A lanterna está desligada."; null -> "Não consegui ler o estado da lanterna." }
                e("(liga|ligar|acende|desliga|desligar|apaga) a lanterna") -> {
                    val ligar = !(t.startsWith("des") || t.startsWith("apaga"))
                    val r = utilidade(ctx, "lanterna", obj("ligar" to ligar))
                    if (r != "ok") "Não consegui mexer na lanterna: $r" else if (ligar) "Lanterna ligada." else "Lanterna desligada."
                }
                e("(liga|ligar|desliga|desligar|abre|abrir)( o)? wifi") -> {
                    abrir(Settings.Panel.ACTION_WIFI); "Abri o painel. O Android exige que você toque para mudar o Wi-Fi."
                }
                e("(liga|ligar|desliga|desligar|abre|abrir)( o)? bluetooth") -> {
                    abrir(Settings.ACTION_BLUETOOTH_SETTINGS); "Abri o Bluetooth para você confirmar."
                }
                e("(abre|abrir)( as)? configuracoes( do android)?") -> { abrir(Settings.ACTION_SETTINGS); "Abri as configurações." }
                e("(abre|abrir)( as)? configuracoes rapidas") ->
                    if (Controle.ativo?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS) == true)
                        "Abri as configurações rápidas." else "Não consegui. Confira se a acessibilidade está ligada."
                else -> null
            }
        } catch (ex: Exception) { "Não consegui: ${ex.message}" }
    }

    private fun bateria(ctx: Context): String {
        val b = ctx.getSystemService(BatteryManager::class.java)
        return "Bateria em ${b.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%" +
            if (b.isCharging) ", carregando." else ", sem carregar."
    }

    private fun internet(ctx: Context): String {
        val cm = ctx.getSystemService(ConnectivityManager::class.java)
        val c = cm.getNetworkCapabilities(cm.activeNetwork)
        if (c?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) != true) return "Sem internet agora."
        return if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) "Conectado pelo Wi-Fi." else "Conectado, fora do Wi-Fi."
    }

    private fun volume(ctx: Context, direcao: Int): String {
        val a = ctx.getSystemService(AudioManager::class.java)
        a.adjustStreamVolume(AudioManager.STREAM_MUSIC, direcao, 0)
        return "Volume de mídia em ${a.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}%."
    }
}
