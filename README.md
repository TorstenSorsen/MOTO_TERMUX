# MOTO TERMUX

Terminal Web local, pensé pour mobile Android et utilisable depuis Chrome sans installer d'application.

## Ouvrir l'application

https://torstensorsen.github.io/MOTO_TERMUX/

## Version 2.0.0

- Interface responsive en français.
- Commandes locales : `help`, `clear`, `date`, `time`, `echo`, `whoami`, `device`, `network`, `screen`, `storage`, `status`, `uptime`, `pwd`, `ls`, `history`, `scripts`, `save`, `run`, `delete`, `export`, `import`, `limits`, `about`, `version`, `exit`.
- Scripts enregistrés localement dans le navigateur.
- Scripts importés depuis un fichier texte : plusieurs commandes, une par ligne.
- Export de scripts en fichiers texte.
- Validation des noms de scripts et limites de taille.
- Protection contre les appels récursifs et les séquences trop longues.
- Migration automatique des scripts de la clé de stockage v1 vers v2 lorsque possible.
- Détection du système basée sur les indications du navigateur, explicitement présentées comme déclaratives.
- Événements de connexion en ligne/hors ligne.

## Utilisation des scripts

Créer un script simple :

```text
save demo echo Bonjour
run demo
```

Pour un script à plusieurs lignes, prépare un fichier texte avec une commande par ligne, puis utilise `import`. Le script importé est stocké comme texte. Il n'exécute jamais de JavaScript arbitraire : seules les commandes intégrées à MOTO TERMUX sont interprétées.

## Limites importantes

MOTO TERMUX est une application Web, pas Termux et pas un terminal Android natif. Une page ouverte dans Chrome ne reçoit pas les privilèges du système Android. Elle ne peut donc pas obtenir ROOT, lancer des commandes shell arbitraires, utiliser ADB sur le téléphone hôte, désinstaller librement des applications, lire les données privées d'autres applications, ni modifier les paramètres système ou les contrôles parentaux.

Les informations de l'appareil sont celles que le navigateur choisit d'exposer. Une plateforme déclarée comme `Linux x86_64` ne prouve pas que le matériel utilise Linux : les navigateurs peuvent exposer des valeurs génériques ou modifiées. Le quota de stockage concerne uniquement le stockage attribué à ce site, pas toute la mémoire du téléphone.

## Sécurité et confidentialité

- Pas de backend, d'analytics ou de transmission de commandes.
- Les scripts restent dans le stockage local du navigateur.
- Les fichiers sont lus uniquement après une sélection explicite.
- Taille maximale d'un fichier importé : 64 Ko.
- Taille maximale d'un script : 12 000 caractères.
- Profondeur maximale des scripts imbriqués : 5.
- Maximum de 100 commandes exécutées dans une séquence de scripts.
- La sortie est insérée comme texte, pas comme HTML.
- Ne saisis pas de mots de passe, codes ou informations privées dans ce terminal.

Le stockage local peut être effacé par le navigateur, par les réglages de données du site ou en cas de manque d'espace. Exporte les scripts importants pour en conserver une copie.

## Déploiement

Le dépôt est publié avec GitHub Pages. Les changements poussés sur la branche publiée sont ensuite déployés par le workflow Pages configuré dans le dépôt.

Licence : MIT.


## Application Android compagnon

Le sous-dossier `android/` contient une application Android native distincte. Le workflow GitHub Actions compile un APK debug et le publie dans une préversion GitHub Release nommée `android-latest`.

Depuis le terminal Web, la commande `install moto-termux` ouvre le téléchargement. Android doit ensuite afficher son écran de confirmation : aucune installation silencieuse n'est possible.

Commandes natives : `help`, `clear`, `date`, `time`, `uptime`, `whoami`, `uname`, `env`, `history`, `pwd`, `ls`, `cd`, `mkdir`, `touch`, `cat`, `write`, `append`, `rm`, `device`, `battery`, `storage`, `open-settings`, `open-app-settings`, `share`, `web`, `version`. Les commandes de fichiers agissent uniquement dans le dossier privé `files/terminal` de cette application. Les fichiers sont séparés du stockage des autres applications ; `rm` supprime uniquement des fichiers, jamais des dossiers. La lecture de fichiers est limitée à 256 Ko. L'historique natif reste en mémoire pendant la session.

Cette version est un compagnon Android natif avec un mini-environnement de commandes et un système de fichiers privé isolé. Elle n'est toujours pas Termux : elle ne lance pas de processus shell, ne fournit pas Linux, `pkg` ou des paquets Debian, ne possède pas ROOT et ne contourne pas les contrôles parentaux ou les autorisations Android. Les commandes `open-settings` et `open-app-settings` ouvrent les écrans Android correspondants ; elles ne modifient pas silencieusement les réglages.
