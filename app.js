(() => {
"use strict";

const $ = id => document.getElementById(id);
const output = $("output");
const form = $("command-form");
const input = $("command-input");
const history = [];
const STORE = "moto-termux-scripts-v2";
const LEGACY_STORE = "moto-termux-scripts-v1";
const MAX_FILE = 65536;
const MAX_SCRIPT_CHARS = 12000;
const MAX_SCRIPT_DEPTH = 5;
const MAX_SCRIPT_COMMANDS = 100;
let historyIndex = 0;
let sessionStarted = Date.now();

function print(value, type = "") {
  const p = document.createElement("p");
  if (type) p.className = type;
  p.textContent = String(value);
  output.appendChild(p);
  output.scrollTop = output.scrollHeight;
}
function section(title, rows) {
  print("— " + title + " —", "success");
  rows.forEach(row => print(row));
}
function parse(line) {
  const tokens = [];
  let token = "", quoted = false, active = false;
  for (let i = 0; i < line.length; i++) {
    const ch = line[i];
    if (ch === '"' && (i === 0 || line[i - 1] !== "\\")) {
      quoted = !quoted;
      active = true;
    } else if (/\s/.test(ch) && !quoted) {
      if (active) tokens.push(token);
      token = "";
      active = false;
    } else {
      token += ch;
      active = true;
    }
  }
  if (quoted) throw new Error("Guillemet double non fermé.");
  if (active) tokens.push(token);
  return tokens;
}
function hasShellOperators(line) {
  let quoted = false, escaped = false;
  for (const ch of line) {
    if (escaped) { escaped = false; continue; }
    if (ch === "\\") { escaped = true; continue; }
    if (ch === '"') { quoted = !quoted; continue; }
    if (!quoted && ["|", "<", ">", ";", "&"].includes(ch)) return true;
  }
  return false;
}
function validName(name) {
  return typeof name === "string" && /^[a-zA-Z0-9_-]{1,32}$/.test(name);
}
function getScripts() {
  try {
    let raw = localStorage.getItem(STORE);
    if (raw === null) {
      const legacy = localStorage.getItem(LEGACY_STORE);
      if (legacy !== null) {
        localStorage.setItem(STORE, legacy);
        raw = legacy;
      }
    }
    const value = JSON.parse(raw || "{}");
    if (!value || typeof value !== "object" || Array.isArray(value)) return {};
    return Object.fromEntries(Object.entries(value).filter(([name, body]) =>
      validName(name) && typeof body === "string" && body.length <= MAX_SCRIPT_CHARS
    ));
  } catch {
    print("Attention : stockage illisible ou indisponible.", "warning");
    return {};
  }
}
function saveScripts(scripts) {
  localStorage.setItem(STORE, JSON.stringify(scripts));
}
function browserPlatform() {
  const ua = navigator.userAgent || "";
  if (/CrOS/i.test(ua)) return "ChromeOS (déclaré par le navigateur)";
  if (/Android/i.test(ua)) return "Android (déclaré par le navigateur)";
  if (/iPhone|iPad|iPod/i.test(ua)) return "iOS/iPadOS (déclaré par le navigateur)";
  if (/Windows/i.test(ua)) return "Windows (déclaré par le navigateur)";
  if (/Macintosh|Mac OS/i.test(ua)) return "macOS (déclaré par le navigateur)";
  if (/Linux/i.test(ua)) return "Linux (déclaré par le navigateur)";
  return "Système non identifié";
}
function refreshLabels() {
  const android = /Android/i.test(navigator.userAgent || "");
  $("device-label").textContent = android ? "ANDROID BROWSER" : "WEB BROWSER";
  $("platform-label").textContent = browserPlatform();
}
function runScript(name, context) {
  const scripts = getScripts();
  if (!Object.prototype.hasOwnProperty.call(scripts, name)) {
    print("Script introuvable. Utilise scripts.", "error");
    return;
  }
  if (context.depth >= MAX_SCRIPT_DEPTH) {
    print("Arrêt de sécurité : profondeur maximale de scripts atteinte.", "error");
    return;
  }
  print(">> " + name, "success");
  const lines = scripts[name].split(/\r?\n/).map(x => x.trim()).filter(Boolean);
  for (const line of lines) {
    if (context.budget.count >= MAX_SCRIPT_COMMANDS) {
      print("Arrêt de sécurité : limite de " + MAX_SCRIPT_COMMANDS + " commandes atteinte.", "error");
      break;
    }
    executeLine(line, {
      recordHistory: false,
      depth: context.depth + 1,
      budget: context.budget
    });
  }
}
function executeLine(raw, context = { recordHistory: true, depth: 0, budget: { count: 0 } }) {
  const line = raw.trim();
  if (!line) return;
  if (context.recordHistory) {
    print("guest@moto:~$ " + line, "success");
    history.push(line);
    historyIndex = history.length;
  }
  context.budget.count++;
  if (hasShellOperators(line)) {
    print("Syntaxe Bash non prise en charge : &&, ||, |, ; et redirections ne sont pas exécutés dans la version Web.", "error");
    print("Cette interface ne lance aucun processus système. Utilise l’APK Android natif pour un vrai shell Termux.", "warning");
    return;
  }
  let parts;
  try { parts = parse(line); }
  catch (error) { print(error.message, "error"); return; }
  let cmd = (parts.shift() || "").toLowerCase();
  const args = parts;
  if (cmd === "bash/install") cmd = "install";

  switch (cmd) {
    case "install":
      if (!["termux", "moto-termux"].includes((args[0] || "").toLowerCase())) {
        print("Usage : install termux", "warning");
        print("Alias accepté : install moto-termux", "info");
        break;
      }
      if (!/Android/i.test(navigator.userAgent || "")) {
        print("Cette installation est destinée à Android. Ouvre cette PWA sur ton téléphone Android.", "warning");
        break;
      }
      print("Ouverture du téléchargement officiel de Termux…", "success");
      print("Chrome télécharge l’APK officiel. Selon Android/Chrome, il faudra toucher la notification du téléchargement pour ouvrir l’installateur, puis confirmer. Une PWA ne peut pas forcer cette ouverture ni réduire toutes les étapes à un seul Oui/Non.", "warning");
      const apk = document.createElement("a");
      apk.href = "https://github.com/termux/termux-app/releases/download/v0.118.3/termux-app_v0.118.3%2Bapt-android-7-github-debug_universal.apk";
      apk.target = "_blank";
      apk.rel = "noopener";
      apk.download = "termux-app_v0.118.3-universal.apk";
      document.body.appendChild(apk);
      apk.click();
      apk.remove();
      break;
    case "help":
      section("COMMANDES DISPONIBLES", [
        "help — afficher cette aide",
        "install termux — télécharger l’APK officiel Termux",
        "bash/install termux — alias d’installation Android de Termux",
        "install moto-termux — alias de install termux",
        "clear — effacer l'écran",
        "date / time — date et heure locales",
        "echo <texte> — afficher un texte",
        "whoami — identité de cette session Web",
        "device — informations navigateur/appareil déclarées",
        "network — état réseau déclaré par le navigateur",
        "screen — dimensions de la fenêtre et de l'écran",
        "storage — quota estimé du stockage de ce site",
        "status — résumé de la session",
        "uptime — durée de cette session",
        "pwd / ls — répertoire virtuel et éléments",
        "history — historique de cette session",
        "scripts — lister les scripts enregistrés",
        "save <nom> <cmd> — enregistrer une commande comme script",
        "run <nom> — exécuter un script enregistré",
        "delete <nom> — supprimer un script",
        "export <nom> — télécharger un script texte",
        "import — choisir un fichier texte (64 Ko max.)",
        "limits — afficher les limites de sécurité",
        "about / version — informations sur le projet",
        "selftest — vérifier les fonctions locales de la version Web",
        "exit — afficher le message de fin de session",
        "Astuce : un script importé peut contenir plusieurs commandes, une par ligne."
      ]);
      break;
    case "clear":
      output.replaceChildren();
      break;
    case "date":
    case "time":
      print(new Date().toString());
      break;
    case "echo":
      print(args.join(" "));
      break;
    case "whoami":
      print("guest — session dans une page Web, aucun compte système accessible.");
      break;
    case "pwd":
      print("/web/moto-termux");
      break;
    case "ls":
      section("ESPACE VIRTUEL", [
        "app/ — interface et commandes intégrées",
        "scripts/ — scripts enregistrés dans le stockage de ce site",
        "README.md — documentation du projet",
        "Note : ceci n'est pas la liste des fichiers Android."
      ]);
      break;
    case "device":
      section("NAVIGATEUR & APPAREIL", [
        "système déclaré: " + browserPlatform(),
        "userAgent: " + (navigator.userAgent || "indisponible"),
        "platform: " + (navigator.platform || "non communiqué"),
        "vendor: " + (navigator.vendor || "non communiqué"),
        "langue: " + (navigator.language || "inconnue"),
        "langues: " + ((navigator.languages || []).join(", ") || "non communiquées"),
        "cookies: " + (navigator.cookieEnabled ? "autorisés" : "désactivés"),
        "secureContext: " + (window.isSecureContext ? "oui" : "non"),
        "Attention : ces valeurs sont déclarées par le navigateur, pas une expertise matérielle."
      ]);
      refreshLabels();
      break;
    case "network":
      section("RÉSEAU", [
        "online: " + (navigator.onLine ? "oui (connexion déclarée)" : "non"),
        "type/IP/Wi-Fi détaillé: non exposé de façon fiable à cette page",
        "Une connexion déclarée ne garantit pas l'accès à Internet."
      ]);
      break;
    case "screen":
      section("AFFICHAGE", [
        "fenêtre: " + innerWidth + " × " + innerHeight + " CSS px",
        "écran: " + screen.width + " × " + screen.height + " px",
        "pixel ratio: " + devicePixelRatio,
        "orientation: " + (screen.orientation?.type || "inconnue")
      ]);
      break;
    case "storage":
      if (navigator.storage?.estimate) {
        navigator.storage.estimate().then(result => section("STOCKAGE DU SITE", [
          "utilisé: " + (result.usage ?? "inconnu") + " octets",
          "quota estimé: " + (result.quota ?? "inconnu") + " octets",
          "Il s'agit du stockage de ce site, pas de toute la mémoire du téléphone."
        ])).catch(() => print("Estimation indisponible.", "error"));
      } else print("API d'estimation du stockage indisponible.", "warning");
      break;
    case "status":
      section("ÉTAT DE LA SESSION", [
        "application: MOTO TERMUX Web 2.1.0",
        "connexion déclarée: " + (navigator.onLine ? "en ligne" : "hors ligne"),
        "contexte sécurisé: " + (window.isSecureContext ? "oui" : "non"),
        "scripts enregistrés: " + Object.keys(getScripts()).length,
        "commandes dans l'historique: " + history.length
      ]);
      break;
    case "uptime": {
      const seconds = Math.floor((Date.now() - sessionStarted) / 1000);
      print("Session active depuis " + Math.floor(seconds / 60) + " min " + (seconds % 60) + " s.");
      break;
    }
    case "history":
      if (!history.length) print("Historique vide.");
      else history.forEach((value, index) => print((index + 1) + "  " + value));
      break;
    case "scripts": {
      const scripts = getScripts();
      const names = Object.keys(scripts).sort();
      section("SCRIPTS ENREGISTRÉS", names.length
        ? names.map(name => name + " : " + scripts[name].replace(/\n/g, " ⏎ "))
        : ["Aucun script. Exemple : save test echo Bonjour"]);
      break;
    }
    case "save": {
      const name = args.shift();
      const body = args.join(" ");
      if (!validName(name) || !body) {
        print("Usage : save <nom> <commande> — nom : 1 à 32 caractères (lettres, chiffres, _ ou -).", "warning");
        break;
      }
      if (body.length > MAX_SCRIPT_CHARS) {
        print("Script trop long (limite : " + MAX_SCRIPT_CHARS + " caractères).", "error");
        break;
      }
      const scripts = getScripts();
      scripts[name] = body;
      try {
        saveScripts(scripts);
        print("Script enregistré : " + name, "success");
      } catch {
        print("Échec : stockage indisponible ou plein.", "error");
      }
      break;
    }
    case "run": {
      const name = args[0];
      if (!validName(name)) {
        print("Usage : run <nom>", "warning");
        break;
      }
      runScript(name, context);
      break;
    }
    case "delete": {
      const name = args[0];
      const scripts = getScripts();
      if (!validName(name) || !Object.prototype.hasOwnProperty.call(scripts, name)) {
        print("Script introuvable.", "error");
        break;
      }
      delete scripts[name];
      try {
        saveScripts(scripts);
        print("Script supprimé : " + name, "success");
      } catch { print("Impossible de mettre à jour le stockage.", "error"); }
      break;
    }
    case "export": {
      const name = args[0], scripts = getScripts();
      if (!validName(name) || !Object.prototype.hasOwnProperty.call(scripts, name)) {
        print("Script introuvable.", "error");
        break;
      }
      const blob = new Blob([scripts[name] + "\n"], { type: "text/plain;charset=utf-8" });
      const url = URL.createObjectURL(blob);
      const a = document.createElement("a");
      a.href = url;
      a.download = name + ".txt";
      a.click();
      setTimeout(() => URL.revokeObjectURL(url), 1000);
      print("Export préparé : " + a.download, "success");
      break;
    }
    case "import":
      $("file-picker").click();
      break;
    case "limits":
      section("LIMITES RÉELLES", [
        "Pas de shell Linux/Android, ROOT, ADB ou accès aux partitions.",
        "Pas d'inventaire complet des applications ni désinstallation.",
        "Pas de modification des paramètres système ou des contrôles parentaux.",
        "Pas de lecture silencieuse des SMS, appels, fichiers ou données privées d'autres applications.",
        "Accès aux fichiers uniquement après sélection explicite.",
        "Les API dépendent de Chrome, du contexte HTTPS et des autorisations."
      ]);
      break;
    case "about":
    case "version":
      section("MOTO TERMUX", [
        "Version 2.1.0 — interface Web locale, sans shell système.",
        "Les commandes exécutent uniquement du JavaScript dans cette page.",
        "Aucun serveur distant ne reçoit les commandes.",
        "Les scripts sont des séquences de commandes intégrées, jamais du JavaScript arbitraire.",
        "Dépôt : github.com/TorstenSorsen/MOTO_TERMUX"
      ]);
      break;
    case "selftest": {
      const checks = [];
      try {
        const sample = parse('echo "MOTO TERMUX"');
        checks.push(["analyse des arguments", sample.length === 2 && sample[1] === "MOTO TERMUX"]);
      } catch { checks.push(["analyse des arguments", false]); }
      try {
        const key = "__moto_termux_test__";
        localStorage.setItem(key, "ok");
        checks.push(["stockage local", localStorage.getItem(key) === "ok"]);
        localStorage.removeItem(key);
      } catch { checks.push(["stockage local", false]); }
      checks.push(["contexte HTTPS", window.isSecureContext]);
      checks.push(["service worker", "serviceWorker" in navigator]);
      section("AUTO-TEST WEB (PAS UN TEST DU SHELL NATIF)", checks.map(([name, ok]) =>
        (ok ? "OK  " : "ECHEC  ") + name
      ));
      print("Résultat : " + checks.filter(([, ok]) => ok).length + "/" + checks.length + " contrôles Web réussis.");
      print("Ce test ne valide ni Bash, ni l’accès aux fichiers Android, ni l’installation de l’APK.", "warning");
      break;
    }
    case "exit":
      print("Session Web toujours active. Ferme l'onglet pour quitter.");
      break;
    default:
      print("Commande inconnue : " + cmd + " — tape help.", "error");
  }
}

form.addEventListener("submit", event => {
  event.preventDefault();
  const value = input.value;
  input.value = "";
  executeLine(value);
});
input.addEventListener("keydown", event => {
  if (event.key === "ArrowUp") {
    event.preventDefault();
    if (historyIndex > 0) input.value = history[--historyIndex];
  }
  if (event.key === "ArrowDown") {
    event.preventDefault();
    if (historyIndex < history.length - 1) input.value = history[++historyIndex];
    else { historyIndex = history.length; input.value = ""; }
  }
});
$("clear-btn").addEventListener("click", () => { output.replaceChildren(); input.focus(); });
document.querySelectorAll("[data-command]").forEach(button =>
  button.addEventListener("click", () => executeLine(button.dataset.command))
);
$("import-btn").addEventListener("click", () => $("file-picker").click());
$("file-picker").addEventListener("change", async event => {
  const file = event.target.files?.[0];
  if (!file) return;
  try {
    if (file.size > MAX_FILE) throw new Error("Fichier refusé : limite de 64 Ko.");
    const content = (await file.text()).trim();
    if (!content) throw new Error("Fichier vide.");
    if (content.length > MAX_SCRIPT_CHARS) throw new Error("Script trop long.");
    const name = file.name.replace(/\.[^.]+$/, "").replace(/[^a-z0-9_-]/gi, "_").slice(0, 32) || "import";
    if (!validName(name)) throw new Error("Nom de fichier invalide.");
    const scripts = getScripts();
    scripts[name] = content;
    saveScripts(scripts);
    print("Script importé : " + name + " (" + content.split(/\r?\n/).filter(Boolean).length + " ligne(s)).", "success");
  } catch (error) {
    print(error.message || "Impossible d'importer ce fichier.", "error");
  } finally {
    event.target.value = "";
  }
});

window.addEventListener("online", () => print("Événement navigateur : connexion déclarée en ligne.", "success"));
window.addEventListener("offline", () => print("Événement navigateur : connexion déclarée hors ligne.", "warning"));
refreshLabels();
let deferredInstallPrompt = null;
const pwaButton = $("pwa-install");
const pwaStatus = $("pwa-status");
pwaButton.disabled = false;
pwaButton.textContent = "VOIR LES OPTIONS D’INSTALLATION";
window.addEventListener("beforeinstallprompt", event => {
  event.preventDefault();
  deferredInstallPrompt = event;
  pwaButton.disabled = false;
  pwaButton.textContent = "INSTALLER MOTO TERMUX WEB";
  pwaStatus.textContent = "Chrome propose l’installation de la version Web.";
});
pwaButton.addEventListener("click", async () => {
  if (!deferredInstallPrompt) {
    pwaStatus.textContent = "Dans Chrome : menu ⋮ > Installer l’application, ou Ajouter à l’écran d’accueil.";
    return;
  }
  deferredInstallPrompt.prompt();
  const choice = await deferredInstallPrompt.userChoice;
  pwaStatus.textContent = choice.outcome === "accepted" ? "Installation Web acceptée." : "Installation Web annulée.";
  deferredInstallPrompt = null;
  pwaButton.disabled = true;
});
window.addEventListener("appinstalled", () => {
  pwaStatus.textContent = "MOTO TERMUX Web est installée.";
  pwaButton.textContent = "APPLICATION WEB INSTALLÉE";
  pwaButton.disabled = true;
});
if ("serviceWorker" in navigator && window.isSecureContext) {
  navigator.serviceWorker.register("./sw.js").then(() => {
    pwaStatus.textContent = "Application Web prête. Utilise le menu Chrome pour l’installer si le bouton n’apparaît pas.";
  }).catch(() => {
    pwaStatus.textContent = "Mode hors ligne indisponible dans ce navigateur.";
  });
} else {
  pwaStatus.textContent = "Cette page doit être ouverte en HTTPS pour l’installation Web.";
}
if (!window.isSecureContext) print("Attention : certaines API nécessitent HTTPS.", "warning");
})();