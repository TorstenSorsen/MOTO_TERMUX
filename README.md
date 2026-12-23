# MOTO TERMUX

Terminal Web local, pensé pour mobile Android et utilisable depuis Chrome sans installer d'application.

## Ouvrir l'application

Après activation de GitHub Pages : https://torstensorsen.github.io/MOTO_TERMUX/

## Fonctionnalités

- Interface terminal responsive en français.
- Commandes locales : `help`, `date`, `echo`, `whoami`, `device`, `network`, `screen`, `storage`, `history`, `scripts`, `save`, `run`, `delete`, `export`, `import`, `limits`.
- Historique de commandes pendant la session.
- Scripts enregistrés dans le stockage local du navigateur.
- Import explicite de fichiers texte et export de scripts.
- Aucune commande envoyée à un serveur.

## Limites importantes

MOTO TERMUX est une application Web, pas Termux et pas un terminal Android natif. Une page ouverte dans Chrome ne reçoit pas les privilèges du système Android. Elle ne peut donc pas obtenir ROOT, lancer des commandes shell arbitraires, utiliser ADB sur le téléphone hôte, désinstaller librement des applications, lire les données privées d'autres applications, ni modifier les paramètres système ou les contrôles parentaux.

Les informations de l'appareil sont celles que le navigateur choisit d'exposer. Le quota de stockage concerne uniquement le stockage attribué à ce site, pas toute la mémoire du téléphone. Les fonctions disponibles varient selon le navigateur et les permissions.

## Sécurité et confidentialité

- Pas de backend, d'analytics ou de transmission de commandes.
- Les scripts restent dans le stockage local du navigateur.
- Les fichiers sont lus uniquement après une sélection explicite.
- Un script importé est stocké comme texte : il n'est pas exécuté automatiquement. `run` ne prend en charge que les commandes intégrées.
- Ne saisis pas de mots de passe, codes ou informations privées dans ce terminal.

## Déploiement GitHub Pages

Dans le dépôt : **Settings → Pages → Build and deployment → Deploy from a branch → main → /(root) → Save**. Attendre la fin du déploiement, puis ouvrir l'URL Pages indiquée par GitHub.

Licence : MIT.
