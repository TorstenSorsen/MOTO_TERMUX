package com.torsten.mototermux

import android.app.Activity
import android.content.Intent
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.graphics.Typeface
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var input: EditText
    private val green = 0xFF75F0B0.toInt()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF090D12.toInt()
        window.navigationBarColor = 0xFF090D12.toInt()
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22,24,22,18); setBackgroundColor(0xFF090D12.toInt()) }
        root.addView(TextView(this).apply { text="MOTO TERMUX / ANDROID"; textSize=19f; setTextColor(green); typeface=Typeface.MONOSPACE })
        root.addView(TextView(this).apply { text="NATIVE COMPANION • NO ROOT • COMMAND WHITELIST"; textSize=10f; setTextColor(0xFF91A0AE.toInt()); setPadding(0,8,0,18) })
        output=TextView(this).apply { text="MOTO TERMUX Android 1.0.0\nFonctions natives autorisées initialisées.\nTape help.\n\n"; textSize=13f; setTextColor(0xFFE7EDF4.toInt()); typeface=Typeface.MONOSPACE; setPadding(12,12,12,12) }
        val scroll=ScrollView(this).apply { isFillViewport=true; addView(output) }
        input=EditText(this).apply {
            hint="commande…"; setTextColor(-1); setSingleLine(true); typeface=Typeface.MONOSPACE
            imeOptions=EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, action, _ -> if(action==EditorInfo.IME_ACTION_DONE || action==EditorInfo.IME_NULL){ execute(text.toString()); text.clear(); true } else false }
        }
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(input)
        root.addView(Button(this).apply { text="EXECUTER"; setOnClickListener { execute(input.text.toString()); input.text.clear() } })
        setContentView(root)
    }
    private fun line(s:String){ output.append(s+"\n"); (output.parent as? ScrollView)?.post { (output.parent as ScrollView).fullScroll(ScrollView.FOCUS_DOWN) } }
    private fun execute(raw:String) {
        val c=raw.trim(); if(c.isEmpty()) return
        line("guest@moto:~$ $c")
        val p=c.split(Regex("\\s+"),limit=2)
        when(p[0].lowercase(Locale.ROOT)) {
            "help" -> line("help, device, battery, storage, open-settings, open-app-settings, share <texte>, web, clear, version")
            "device" -> { line("Fabricant: ${Build.MANUFACTURER}"); line("Modèle: ${Build.MODEL}"); line("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"); line("Langue: ${Locale.getDefault().toLanguageTag()}") }
            "battery" -> {
                val b=registerReceiver(null,android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level=b?.getIntExtra(BatteryManager.EXTRA_LEVEL,-1) ?: -1
                val scale=b?.getIntExtra(BatteryManager.EXTRA_SCALE,-1) ?: -1
                val pct=if(level>=0 && scale>0) level*100/scale else -1
                line("Batterie: ${if(pct>=0) "$pct%" else "indisponible"}")
            }
            "storage" -> { line("Espace disponible pour l'application: ${filesDir.usableSpace/(1024*1024)} Mo"); line("Mesure limitée à l'espace de l'application.") }
            "open-settings" -> launch(Intent(Settings.ACTION_SETTINGS),"Ouverture des paramètres Android.")
            "open-app-settings" -> launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:$packageName")),"Paramètres de cette application.")
            "share" -> { val msg=p.getOrNull(1); if(msg.isNullOrBlank()) line("Usage: share <texte>") else { startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type="text/plain"; putExtra(Intent.EXTRA_TEXT,msg) },"Partager")); line("Dialogue de partage ouvert.") } }
            "web" -> launch(Intent(Intent.ACTION_VIEW,Uri.parse("https://torstensorsen.github.io/MOTO_TERMUX/")),"Ouverture du terminal Web.")
            "clear" -> output.text=""
            "version" -> line("MOTO TERMUX Android 1.0.0 • Android 8.0 minimum • aucune permission spéciale.")
            else -> line("Commande inconnue. Pas de shell système arbitraire. Tape help.")
        }
    }
    private fun launch(i:Intent,msg:String){ try { startActivity(i); line(msg) } catch(_:Exception){ line("Action indisponible sur cet appareil.") } }
}
