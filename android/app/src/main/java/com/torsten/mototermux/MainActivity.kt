package com.torsten.mototermux

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import android.graphics.Typeface
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.widget.*
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private lateinit var output: TextView
    private lateinit var input: EditText
    private lateinit var scroll: ScrollView
    private lateinit var home: File
    private var currentDir: File? = null
    private val history = mutableListOf<String>()
    private var historyIndex = 0
    private val startedAt = System.currentTimeMillis()
    private val green = 0xFF75F0B0.toInt()
    private val bgColor = 0xFF090D12.toInt()
    private val mainTextColor = 0xFFE7EDF4.toInt()
    private val mutedTextColor = 0xFF91A0AE.toInt()
    private val maxReadBytes = 256 * 1024

    private var termuxDownloadId = -1L
    private var pendingApkUri: Uri? = null
    private val termuxApkUrl = "https://github.com/termux/termux-app/releases/download/v0.118.3/termux-app_v0.118.3%2Bapt-android-7-github-debug_universal.apk"
    private val downloadReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != DownloadManager.ACTION_DOWNLOAD_COMPLETE) return
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id != termuxDownloadId) return
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (!cursor.moveToFirst()) {
                    line("Résultat du téléchargement introuvable.")
                    termuxDownloadId = -1L
                    return
                }
                val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                if (status != DownloadManager.STATUS_SUCCESSFUL) {
                    val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    line("Échec du téléchargement Termux (code $reason).")
                    termuxDownloadId = -1L
                    return
                }
            }
            pendingApkUri = manager.getUriForDownloadedFile(id)
            termuxDownloadId = -1L
            if (pendingApkUri == null) line("Android n'a pas fourni l'APK téléchargé.")
            else {
                line("APK Termux téléchargé. Ouverture de l'installateur Android…")
                openTermuxInstaller()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        home = File(filesDir, "terminal").apply { mkdirs() }
        currentDir = home
        window.statusBarColor = bgColor
        window.navigationBarColor = bgColor

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 22, 18, 16)
            setBackgroundColor(bgColor)
        }
        root.addView(TextView(this).apply {
            text = "MOTO TERMUX / ANDROID"
            textSize = 20f
            setTextColor(green)
            typeface = Typeface.MONOSPACE
        })
        root.addView(TextView(this).apply {
            text = "LOCAL COMMAND ENVIRONMENT • SANDBOXED FILESYSTEM • NO ROOT"
            textSize = 9f
            setTextColor(mutedTextColor)
            setPadding(0, 7, 0, 16)
        })

        output = TextView(this).apply {
            text = "MOTO TERMUX Android 1.1.0\nEnvironnement natif initialisé.\nTape help pour les commandes.\n\n"
            textSize = 13f
            setTextColor(mainTextColor)
            typeface = Typeface.MONOSPACE
            setPadding(12, 12, 12, 12)
        }
        scroll = ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(0xFF0D141A.toInt())
            addView(output)
        }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val prompt = TextView(this).apply {
            text = "guest@moto"
            textSize = 11f
            setTextColor(green)
            typeface = Typeface.MONOSPACE
            setPadding(0, 12, 0, 4)
        }
        root.addView(prompt)
        input = EditText(this).apply {
            hint = "commande…"
            setTextColor(mainTextColor)
            setHintTextColor(mutedTextColor)
            setSingleLine(true)
            textSize = 14f
            typeface = Typeface.MONOSPACE
            imeOptions = EditorInfo.IME_ACTION_DONE
            setOnEditorActionListener { _, action, _ ->
                if (action == EditorInfo.IME_ACTION_DONE || action == EditorInfo.IME_NULL) {
                    submitCommand()
                    true
                } else false
            }
            setOnKeyListener { _, keyCode, event ->
                if (event.action != KeyEvent.ACTION_DOWN) return@setOnKeyListener false
                when (keyCode) {
                    KeyEvent.KEYCODE_DPAD_UP -> {
                        if (history.isNotEmpty() && historyIndex > 0) {
                            historyIndex--
                            setText(history[historyIndex])
                            setSelection(text.length)
                        }
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (historyIndex < history.size - 1) {
                            historyIndex++
                            setText(history[historyIndex])
                        } else {
                            historyIndex = history.size
                            text.clear()
                        }
                        true
                    }
                    else -> false
                }
            }
        }
        root.addView(input)
        root.addView(Button(this).apply {
            text = "EXECUTER"
            setOnClickListener { submitCommand() }
        })
        setContentView(root)

        val downloadFilter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(downloadReceiver, downloadFilter, Context.RECEIVER_NOT_EXPORTED)
        else registerReceiver(downloadReceiver, downloadFilter)
        if (intent?.data?.scheme == "mototermux" && intent.data?.host == "install-termux") downloadTermux()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.data?.scheme == "mototermux" && intent.data?.host == "install-termux") downloadTermux()
    }

    override fun onDestroy() {
        try { unregisterReceiver(downloadReceiver) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun downloadTermux() {
        if (termuxDownloadId != -1L) {
            line("Téléchargement Termux déjà en cours.")
            return
        }
        try {
            val request = DownloadManager.Request(Uri.parse(termuxApkUrl))
                .setTitle("Termux")
                .setDescription("Téléchargement de l'application Termux")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, "termux-v0.118.3.apk")
            termuxDownloadId = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            line("Téléchargement de Termux lancé par Android.")
            line("L'installateur sera ouvert automatiquement à la fin du téléchargement.")
        } catch (e: Exception) {
            termuxDownloadId = -1L
            line("Impossible de lancer le téléchargement : " + (e.message ?: "erreur inconnue"))
        }
    }

    private fun openTermuxInstaller() {
        val uri = pendingApkUri ?: return
        if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
            line("Autorise MOTO TERMUX à installer des applications dans les paramètres Android.")
            startActivityForResult(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")), 4102)
            return
        }
        try {
            val install = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(install)
            line("Installateur Android ouvert : confirme l'installation de Termux.")
        } catch (e: Exception) {
            line("Impossible d'ouvrir l'installateur : " + (e.message ?: "erreur inconnue"))
        }
    }

    @Deprecated("Android settings return callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 4102) {
            if (Build.VERSION.SDK_INT < 26 || packageManager.canRequestPackageInstalls()) openTermuxInstaller()
            else line("Autorisation non accordée : installation non lancée.")
        }
    }

    private fun submitCommand() {
        val command = input.text.toString()
        input.text.clear()
        execute(command)
    }

    private fun line(value: String) {
        output.append(value + "\n")
        scroll.post { scroll.fullScroll(ScrollView.FOCUS_DOWN) }
    }

    private fun promptPath(): String {
        val relative = home.toPath().relativize((currentDir ?: home).toPath()).toString()
        return if (relative.isBlank()) "~" else "~/$relative"
    }

    private fun parse(raw: String): List<String> {
        val result = mutableListOf<String>()
        val token = StringBuilder()
        var quoted = false
        var escaped = false
        var active = false
        for (ch in raw) {
            when {
                escaped -> { token.append(ch); escaped = false; active = true }
                ch == '\\' && quoted -> escaped = true
                ch == '"' -> { quoted = !quoted; active = true }
                ch.isWhitespace() && !quoted -> {
                    if (active) { result.add(token.toString()); token.setLength(0); active = false }
                }
                else -> { token.append(ch); active = true }
            }
        }
        if (escaped) token.append('\\')
        require(!quoted) { "Guillemet double non fermé." }
        if (active) result.add(token.toString())
        return result
    }

    private fun resolvePath(rawPath: String): File {
        val base = currentDir ?: home
        val candidate = if (rawPath.startsWith("/")) {
            File(home, rawPath.removePrefix("/"))
        } else {
            File(base, rawPath)
        }.canonicalFile
        val rootPath = home.canonicalPath
        require(candidate.path == rootPath || candidate.path.startsWith(rootPath + File.separator)) {
            "Accès refusé : reste dans le dossier privé de MOTO TERMUX."
        }
        return candidate
    }

    private fun execute(raw: String) {
        val command = raw.trim()
        if (command.isEmpty()) return
        history.add(command)
        if (history.size > 100) history.removeAt(0)
        historyIndex = history.size
        line("guest@moto:${promptPath()}$ $command")

        val args = try { parse(command) } catch (e: Exception) {
            line("Erreur : ${e.message}")
            return
        }
        if (args.isEmpty()) return
        val cmd = args[0].lowercase(Locale.ROOT)
        val rest = args.drop(1)

        try {
            when (cmd) {
                "help" -> {
                    line("COMMANDES")
                    line("help, clear, date, time, uptime, whoami, uname, env, history")
                    line("pwd, ls [chemin], cd <dossier>, mkdir <dossier>, touch <fichier>")
                    line("cat <fichier>, write <fichier> <texte>, append <fichier> <texte>, rm <fichier>")
                    line("device, battery, storage, open-settings, open-app-settings, share <texte>, web, version")
                    line("Fichiers : accès limité à files/terminal de cette application. Pas de shell Linux, pkg, ROOT ou ADB.")
                    line("Astuce : utilise des guillemets pour les chemins ou textes contenant des espaces.")
                }
                "clear" -> output.text = ""
                "date", "time" -> line(SimpleDateFormat("EEE d MMM yyyy HH:mm:ss z", Locale.getDefault()).format(Date()))
                "uptime" -> {
                    val seconds = (System.currentTimeMillis() - startedAt) / 1000
                    line("Session active : ${seconds / 60} min ${seconds % 60} s")
                }
                "whoami" -> line("guest — utilisateur de l'application, pas un compte système Android.")
                "uname" -> line("Android ${Build.VERSION.RELEASE} • API ${Build.VERSION.SDK_INT} • ${Build.SUPPORTED_ABIS.firstOrNull() ?: "ABI inconnue"}")
                "env" -> {
                    line("HOME=${home.absolutePath}")
                    line("PWD=${(currentDir ?: home).absolutePath}")
                    line("SHELL=moto-termux-restricted")
                    line("TERM=android")
                }
                "history" -> if (history.isEmpty()) line("Historique vide.") else history.forEachIndexed { index, item -> line("${index + 1}  $item") }
                "pwd" -> line((currentDir ?: home).absolutePath)
                "ls" -> {
                    val target = resolvePath(rest.firstOrNull() ?: ".")
                    require(target.exists()) { "Chemin introuvable." }
                    if (target.isFile) line(target.name) else {
                        val entries = target.listFiles()?.sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) })
                        if (entries.isNullOrEmpty()) line("(dossier vide)")
                        else entries.forEach { line(it.name + if (it.isDirectory) "/" else "") }
                    }
                }
                "cd" -> {
                    require(rest.size <= 1) { "Usage : cd <dossier>" }
                    val target = if (rest.isEmpty()) home else resolvePath(rest[0])
                    require(target.exists() && target.isDirectory) { "Dossier introuvable." }
                    currentDir = target
                    line("Dossier courant : ${promptPath()}")
                }
                "mkdir" -> {
                    require(rest.size == 1) { "Usage : mkdir <dossier>" }
                    val target = resolvePath(rest[0])
                    require(!target.exists()) { "Ce chemin existe déjà." }
                    require(target.mkdirs()) { "Création impossible." }
                    line("Dossier créé : ${rest[0]}")
                }
                "touch" -> {
                    require(rest.size == 1) { "Usage : touch <fichier>" }
                    val target = resolvePath(rest[0])
                    require(!target.exists()) { "Le fichier existe déjà." }
                    require(target.parentFile?.isDirectory == true) { "Le dossier parent n'existe pas." }
                    require(target.createNewFile()) { "Création impossible." }
                    line("Fichier créé : ${rest[0]}")
                }
                "cat" -> {
                    require(rest.size == 1) { "Usage : cat <fichier>" }
                    val target = resolvePath(rest[0])
                    require(target.isFile) { "Fichier introuvable." }
                    require(target.length() <= maxReadBytes) { "Lecture refusée : limite de 256 Ko." }
                    line(target.readText(Charsets.UTF_8))
                }
                "write", "append" -> {
                    require(rest.size >= 2) { "Usage : $cmd <fichier> <texte>" }
                    val target = resolvePath(rest[0])
                    require(target.parentFile?.isDirectory == true) { "Le dossier parent n'existe pas." }
                    require(!target.exists() || target.isFile) { "La cible n'est pas un fichier." }
                    val text = rest.drop(1).joinToString(" ")
                    if (cmd == "write") target.writeText(text, Charsets.UTF_8) else target.appendText(text, Charsets.UTF_8)
                    line("Écriture terminée : ${rest[0]} (${target.length()} octets)")
                }
                "rm" -> {
                    require(rest.size == 1) { "Usage : rm <fichier>" }
                    val target = resolvePath(rest[0])
                    require(target.isFile) { "Seuls les fichiers peuvent être supprimés avec rm." }
                    require(target.delete()) { "Suppression impossible." }
                    line("Fichier supprimé : ${rest[0]}")
                }
                "device" -> {
                    line("Fabricant : ${Build.MANUFACTURER}")
                    line("Modèle : ${Build.MODEL}")
                    line("Android : ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                    line("ABI : ${Build.SUPPORTED_ABIS.joinToString()}")
                    line("Langue : ${Locale.getDefault().toLanguageTag()}")
                }
                "battery" -> {
                    val battery = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
                    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
                    val percent = if (level >= 0 && scale > 0) level * 100 / scale else -1
                    line("Batterie : ${if (percent >= 0) "$percent%" else "indisponible"}")
                }
                "storage" -> {
                    line("Dossier privé utilisé : ${home.walkTopDown().filter { it.isFile }.sumOf { it.length() }} octets")
                    line("Espace libre du volume : ${home.usableSpace / (1024 * 1024)} Mo")
                    line("Aucune mesure ni lecture du stockage privé des autres applications.")
                }
                "open-settings" -> launch(Intent(Settings.ACTION_SETTINGS), "Ouverture des paramètres Android.")
                "open-app-settings" -> launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")), "Paramètres de MOTO TERMUX.")
                "share" -> {
                    val message = rest.joinToString(" ")
                    require(message.isNotBlank()) { "Usage : share <texte>" }
                    startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, message)
                    }, "Partager"))
                    line("Dialogue de partage ouvert.")
                }
                "web" -> launch(Intent(Intent.ACTION_VIEW, Uri.parse("https://torstensorsen.github.io/MOTO_TERMUX/")), "Ouverture du terminal Web.")
                "version" -> line("MOTO TERMUX Android 1.1.0 • Android 8.0 minimum • aucun droit spécial.")
                else -> line("Commande inconnue : $cmd. Ce n'est pas un shell Linux. Tape help.")
            }
        } catch (e: Exception) {
            line("Erreur : ${e.message ?: "opération impossible"}")
        }
    }

    private fun launch(intent: Intent, message: String) {
        try {
            startActivity(intent)
            line(message)
        } catch (_: Exception) {
            line("Action indisponible sur cet appareil.")
        }
    }
}
