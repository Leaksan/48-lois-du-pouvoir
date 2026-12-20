# 48 Lois du Pouvoir

Application Android (Kotlin) avec un widget d'écran d'accueil qui affiche **une des 48 lois du pouvoir chaque jour**.

- Numéro, titre et court résumé (résumés rédigés pour l'application, le texte du livre n'est pas reproduit).
- Widget sombre à coins arrondis, redimensionnable ; un appui ouvre l'application.
- Écran principal : la loi du jour en grand, un bouton **Partager**, une astuce pour ajouter le widget, puis la liste des 48 lois.
- minSdk 24, targetSdk 35. Interface entièrement en français.

## Loi du jour

La loi est choisie de façon déterministe à partir de la date locale :

```
index = (jours depuis le 1er janvier 1970, date locale) mod 48
```

Tout le monde voit donc la même loi le même jour, et les 48 lois défilent dans l'ordre avant de recommencer.

## Mise à jour quotidienne

Une alarme inexacte (`AlarmManager.setAndAllowWhileIdle`, `RTC_WAKEUP`) est programmée pour le prochain minuit local + 1 minute. À son déclenchement, le widget est rafraîchi et l'alarme du lendemain est reprogrammée. Elle est aussi reprogrammée au démarrage du téléphone, après une mise à jour de l'application, et lors d'un changement d'heure, de date ou de fuseau horaire. En secours, Android rafraîchit aussi le widget toutes les 30 minutes (`updatePeriodMillis`), et l'application le rafraîchit à chaque ouverture. Comme l'alarme est inexacte, la mise à jour peut arriver quelques minutes après minuit (économie de batterie).

## Compiler

```bash
./gradlew assembleDebug
# APK : app/build/outputs/apk/debug/app-debug.apk
```

Un workflow GitHub Actions (`.github/workflows/build.yml`) compile l'APK à chaque push.

## v1.2 : priorités et pauses

- Écran **Réglages** (bouton « ⚙ Réglages » en haut) : ordre d'affichage **Mélangé** (défaut, identique à la v1.1), **Toutes les lois d'abord, puis les citations**, **Citations d'abord**. L'écran Aujourd'hui et le widget suivent ce réglage.
- **Catégories en pause** : les 48 lois et chaque thème de citations peuvent être mis en pause 1 jour, 1 semaine, 1 mois ou jusqu'à réactivation ; le temps restant est affiché. Les entrées en pause sont sautées puis reviennent.
- L'état du cycle (entrées vues) est persisté ; à la mise à jour depuis la v1.1, l'état est reconstruit pour ne rien répéter.
- Vérification anti-répétition : `outils/verifier_cycle.sh`.

## v1.3 : ordre des lois, descriptions repliées, conseils business

- Option **Lois dans l'ordre (1 → 48)** dans les Réglages, activée par défaut : les lois défilent de la Loi 1 à la Loi 48 dans tous les modes (en mode Mélangé, à leurs emplacements habituels). Désactivée, les lois suivent un ordre aléatoire fixe.
- Dans l'application (carte du jour et liste des 48 lois), l'explication d'une loi est repliée par défaut et se déplie en la touchant. Le widget continue d'afficher le contenu complet.
- Le thème **Business** contient 75 conseils pratiques (badge « ✦ CONSEIL PRATIQUE », signature « Conseil »), sans auteur sauf attribution réelle.
