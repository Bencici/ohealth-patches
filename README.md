# Patchs OHealth de ben-3

Patchs pour **OHealth** (`com.heytap.health.international`), l'appli de la OnePlus Watch : ils font arriver les
**phases de sommeil** (léger, profond, paradoxal, éveil) dans Santé Connect. Ils s'utilisent avec
[Morphe](https://morphe.software).

*Patches for OHealth, the OnePlus Watch app, for use with Morphe: they bring sleep stages to Health Connect.
Everything below is in French.*

Version d'OHealth étudiée et vérifiée : **5.1.16_6754b7e_261203** (APKM d'APKMirror, Android 10 et plus).

Projet personnel, sans lien avec OnePlus, HeyTap ni Morphe, fourni sans garantie. Ce dépôt ne contient ni OHealth
ni morceau d'OHealth : chacun télécharge l'appli d'origine et la patche sur son appareil.

<!-- PATCHES_START -->
> **[v1.0.0-dev.1](https://github.com/Bencici/ohealth-patches/releases/tag/v1.0.0-dev.1)**&nbsp;&nbsp;&middot;&nbsp;&nbsp;`dev`&nbsp;&nbsp;&middot;&nbsp;&nbsp;**7 patches** across **1 app**&nbsp;&nbsp;&middot;&nbsp;&nbsp;[Full details](PATCHES.md)

| # | App | Patches | Version | Package |
|---|---|---|---|---|
| 1 | [**OHealth**](PATCHES.md#ohealth-comheytaphealthinternational) | 7 | `5.1.16_6754b7e_261203` | [`com.heytap.health.international`](https://play.google.com/store/apps/details?id=com.heytap.health.international) |
<!-- PATCHES_END -->

## Le problème

OHealth envoie bien ses nuits à Santé Connect, mais sans phases. Ce n'est pas un réglage, c'est un bug :

- OHealth range chaque nuit en deux parties : le **sommeil principal**, qui garde ses segments de phases, et les
  **morceaux de nuit**, qu'il crée toujours avec une liste de segments vide.
- L'envoi à Santé Connect (`HCSleepDataStore`) ne lit que les morceaux de nuit : les sessions y arrivent vides.

Les segments existent pourtant dans la base du téléphone et dans le cloud HeyTap.

## Les patchs

| Patch | Par défaut | Rôle |
|---|---|---|
| Phases de sommeil dans Santé Connect | oui | Avant l'envoi, chaque morceau de nuit reçoit les segments du sommeil principal compris dans ses horaires, rognés et triés comme Santé Connect l'exige. Rien n'est modifié dans la base d'OHealth ni dans le cloud. |
| Envoi automatique des nuits | oui | Les nuits reçues du cloud partent aussitôt vers Santé Connect, avec leurs phases, et l'appli va chercher les nouvelles environ toutes les quatre heures, sans qu'on l'ouvre. Détails plus bas. |
| Renvoi complet vers Santé Connect | oui | OHealth n'envoie au fil de l'eau que ce qui vient de la montre ; ce qu'il reçoit du cloud ne part qu'au moment où l'on accorde les autorisations. Avec ce patch, le bouton de l'écran Santé Connect d'OHealth renvoie tout l'historique quand les autorisations sont déjà accordées, puis ouvre les réglages comme avant. Sert une fois à la copie, pour l'historique ; l'envoi automatique prend la suite. |
| Pas de fermeture une fois re-signé | oui | OHealth vérifie qu'il est signé par OnePlus (classe `EnvChecker`) et se ferme sinon. Une appli patchée est toujours re-signée : ce contrôle est retiré. |
| Signature d'origine | oui | Quand OHealth lit sa propre signature (compte HeyTap…), il voit celle de OnePlus. Reprend le patch « Spoof signature » de Morphe. |
| Copie à côté d'OHealth | non | Autre nom de paquet (`com.heytap.health.international.phases` par défaut), permissions et fournisseurs renommés, nom affiché « OHealth Phases ». |
| Journal de diagnostic | non | Active le journal détaillé d'OHealth (synchronisation avec le cloud, requêtes) et le recopie dans `Téléchargements/OHealth-journal` tant que l'appli tourne, pour chercher une panne sans ADB. **Le fichier contient les jetons du compte et des données de santé** : le garder pour soi, ne pas le joindre à un signalement public, et refaire l'appli sans ce patch après le diagnostic. |

Les nuits déjà envoyées sont remplacées : OHealth renvoie tout l'historique (depuis 2019) chaque fois qu'on
accorde les autorisations dans son écran Santé Connect, et chaque nuit garde le même identifiant.

## Avec ou sans la copie

L'appli patchée est signée avec une autre clé que celle de OnePlus. Android refuse donc de l'installer par-dessus
l'OHealth officiel.

- **Le téléphone a l'OHealth officiel** (avec ou sans la montre) : ajouter le patch « Copie à côté d'OHealth ».
  L'officiel garde la montre ; la copie reprend l'historique depuis le cloud et l'écrit dans Santé Connect sous son
  propre nom, « OHealth Phases ».
- **Le téléphone n'a pas la montre**, par exemple un ancien téléphone : on peut se passer de la copie, en
  désinstallant d'abord l'OHealth officiel s'il y est.

Ne pas remplacer l'OHealth qui gère la montre : la montre parle à OHealth par Wear OS, qui exige la signature de
OnePlus des deux côtés. Elle serait très probablement perdue.

Santé Connect est propre à chaque téléphone : les nuits arrivent dans celui où tourne l'appli patchée.

## Installer avec Morphe Manager

1. Installer Morphe Manager depuis [morphe.software](https://morphe.software), son site officiel.
2. Ajouter la source : ouvrir sur le téléphone le lien ci-dessous, ou dans Manager **Sources › + › Distante**, coller
   `github.com/Bencici/ohealth-patches`, puis **Ajouter**. Pour les préversions, activer **Patchs en préversion** sur la
   source (ou coller `github.com/Bencici/ohealth-patches/tree/dev`).

   <a href="https://morphe.software/add-source?github=Bencici/ohealth-patches">
     <img src=".github/assets/add-to-morphe.svg" alt="Ajouter à Morphe" height="48">
   </a>

3. Pour choisir les patchs, activer **Paramètres › Mode Expert**. Le mode simple n'applique que les patchs par
   défaut, donc **sans** la copie.
4. Sur l'accueil, toucher **OHealth**. Manager demande la version **5.1.16_6754b7e_261203** : soit il aide à la
   trouver sur APKMirror, soit on répond **Non, je l'ai déjà** et on choisit le fichier `.apkm`. Le laisser tel
   quel : c'est une archive en plusieurs morceaux, que Manager assemble.
5. Garder les patchs recommandés, et cocher **Copie à côté d'OHealth** si l'officiel est sur le téléphone.
6. **Patcher**, puis **Installer**. Si Android parle de conflit ou de désinstallation, voir
   [La clé de signature](#la-clé-de-signature).

Patcher demande environ 1 Go libre et plusieurs centaines de Mo de mémoire : fermer les autres applis, et garder
« Utiliser la machine virtuelle intégrée » activé dans **Paramètres › Patcheur**.

### La clé de signature

Android n'accepte une mise à jour que signée par la même clé. Morphe Manager signe avec la sienne, créée au premier
patch : elle diffère de celle d'un APK fabriqué [sur un PC](#fabriquer-lapk-sur-un-pc). Pour passer de l'un à
l'autre, au choix :

- **désinstaller** l'ancienne copie « OHealth Phases » (pas l'OHealth officiel), puis installer la nouvelle. Il faut
  alors se reconnecter au compte et redonner les autorisations ;
- ou **importer la clé du PC dans Manager**, de préférence avant le premier patch : copier
  `%USERPROFILE%\.ohealth-patchs\cle-ohealth.keystore` sur le téléphone, puis **Paramètres › Clé de signature ›
  Importer**. Le fichier est au format PKCS12, que Manager accepte tel quel ; il demande l'alias, `ohealth`, et le mot
  de passe, `ohealth-patchs`. Cette clé remplace celle de Manager : si d'autres applis ont déjà été patchées avec lui,
  **exporter** d'abord la sienne, sinon elles ne pourront plus être mises à jour.

Ce mot de passe est public, et ne protège donc rien : garder le fichier de clé pour soi, et l'effacer du téléphone
une fois importé.

## Après l'installation

Après chaque installation, vérifier que l'appli patchée est connectée au compte, et se reconnecter au besoin **avant**
d'envoyer quoi que ce soit à Santé Connect : sinon l'envoi part d'un utilisateur vide (« No Login »).

1. Ouvrir l'appli patchée et se connecter au compte HeyTap (celui de la montre). Activer « synchronisation avec le
   cloud », dans cette appli comme dans l'OHealth officiel.
2. Laisser l'appli récupérer l'historique depuis le cloud. Parcourir l'historique du sommeil peut en faire
   descendre davantage.
3. Dans l'écran Santé Connect d'OHealth (dans ses réglages), accorder les autorisations. Cocher au moins **Sommeil** ;
   aussi oxygène, variabilité cardiaque et exercices, qu'OHealth n'écrit que si leur case est cochée.
4. Dans les réglages Android de l'appli : batterie « Non restreinte », et désactiver la mise en pause des applis
   inutilisées. Sans cela, Android espace ou arrête la tâche de fond et finit par retirer les autorisations d'une
   appli qu'on n'ouvre jamais.

Ensuite, il n'y a plus à ouvrir la copie. « Forcer l'arrêt » supprime la tâche de fond : l'ouvrir une fois suffit
à la remettre.

### Vérifier que l'envoi automatique marche

Sans ADB : après une nuit, ouvrir l'OHealth officiel, attendre quelques heures sans ouvrir la copie, puis regarder les
accès récents dans Santé Connect : « OHealth Phases » doit y avoir écrit du sommeil.

Avec ADB (la tâche porte le numéro 20261216) :

```
adb logcat -s OHealthPatchs
adb shell cmd jobscheduler run -f com.heytap.health.international.phases 20261216
adb shell dumpsys jobscheduler com.heytap.health.international.phases
```

La première commande suit le journal, la deuxième lance la tâche tout de suite, la troisième montre si elle est
prévue. Le journal doit afficher « Rapatriement des nuits », puis, seulement s'il y avait des nuits nouvelles dans le
cloud, « Nuits du cloud transmises à l'envoi vers Santé Connect ».

## L'envoi automatique des nuits

Deux morceaux, dans le patch « Envoi automatique des nuits » :

1. **Cloud → Santé Connect.** Dès qu'OHealth range dans sa base des nuits venues du cloud, elles partent vers
   Santé Connect, depuis le jour de la plus ancienne. L'envoi attend 10 secondes de calme : une rafale de nuits
   (première synchronisation) ne fait qu'un envoi. Il a lieu aussi quand on ouvre l'appli.
2. **Rapatriement en arrière-plan.** Une tâche d'Android passe environ toutes les quatre heures, s'il y a du
   réseau, et survit au redémarrage du téléphone. Elle ne demande que les nuits nouvelles ou modifiées.

Pour le serveur HeyTap, un passage coûte un échange de clé et une requête, plus une requête par nuit nouvelle ou
modifiée : une quinzaine de petites requêtes par jour. Une synchronisation complète, à l'ouverture de l'appli,
en fait bien davantage.

**Ce que le patch ne peut pas faire : envoyer la nuit au cloud.** C'est l'OHealth officiel, celui de la montre,
qui s'en charge. D'après son code, il ne le fait que quand on l'ouvre (ou qu'on tire son écran d'accueil vers le
bas), et après une séance de sport ou un ECG. Tant qu'il n'a pas été ouvert le matin, la copie ne trouve donc
probablement rien de nouveau.

Il faut que « synchronisation avec le cloud » soit activée dans la copie comme dans l'officiel : sinon OHealth
bloque lui-même ces requêtes.

## Ce qui est vérifié, et ce qui ne l'est pas

Sur un téléphone Samsung récent, avec la copie fabriquée sur PC : elle démarre, le compte HeyTap accepte la connexion,
l'historique descend du cloud, et le bouton de l'écran Santé Connect y envoie les nuits.

Sur PC seulement : l'envoi automatique. Le patch s'applique au vrai OHealth 5.1.16, le bytecode et le manifeste
obtenus sont contrôlés, et le code ajouté est testé avec des nuits fabriquées. Viennent de la seule lecture du code :

- le rapatriement lancé sans écran ouvert aboutit (base, clé de chiffrement et compte sont prêts dans ce processus) ;
- la session se renouvelle sans écran : quand le serveur refuse le jeton (erreur 10101), OHealth réveille son
  processus principal, qui en demande un autre sans rien afficher. Ce passage-là est perdu, le suivant devrait réussir. Si
  le compte exige une vraie reconnexion, rien ne le signale : les nuits cessent d'arriver ;
- Santé Connect accepte l'écriture en arrière-plan ;
- le téléphone laisse passer la tâche à l'heure, batterie « Non restreinte » ;
- l'OHealth officiel n'envoie la nuit au cloud que dans les cas cités plus haut.

## Fabriquer l'APK sur un PC

Sous Windows, il faut Java 17 ou plus récent et l'APKM d'OHealth téléchargé sur APKMirror, rangé dans le dossier du
projet (`*.apkm` est exclu de git). Le plus récent est pris d'office.

```
fabriquer-apk.cmd
fabriquer-apk.cmd copie
fabriquer-apk.cmd copie journal
```

Sans argument, l'APK remplace OHealth ; `copie` l'installe à côté ; `journal` ajoute le journal de diagnostic.
On peut aussi donner le chemin d'un autre APKM, ou le glisser sur `fabriquer-apk.cmd`. L'APK signé
(`OHealth-phases.apk`, `OHealth-phases-copie.apk`, `OHealth-phases-copie-journal.apk`) est écrit dans ce dossier
(`*.apk` est exclu de git). L'outil le relit ensuite : signature acceptée par Android 10 et 14, correctifs présents.

La clé de signature est créée au premier usage dans `%USERPROFILE%\.ohealth-patchs\cle-ohealth.keystore`. Il faut la
garder : voir [La clé de signature](#la-clé-de-signature).

## Pour développer

- `./gradlew test buildAndroid` : tests, puis paquet de patchs dans `patches/build/libs/patches-*.mpp`. Ce fichier
  s'ajoute aussi à Morphe Manager comme source locale, ou s'utilise avec Morphe Desktop.
- Sous Windows, `construire.cmd` fait la même chose avec les sorties hors du projet, dans
  `%USERPROFILE%\.ohealth-patchs\build\patches\libs\` (variable `OHEALTH_PATCHS_BUILD`, voir `build.gradle.kts`) :
  utile quand le projet est dans un dossier synchronisé, comme OneDrive.
- Le test sur le vrai OHealth prend l'APKM rangé dans le dossier du projet (ou la variable `OHEALTH_APK`) ; sans APKM,
  il est ignoré. C'est le cas sur GitHub : le lancer sur PC avant de publier.
- Le code Java ajouté à OHealth (`patches/src/extension`) est compilé en DEX par D8, sans le SDK Android. Il
  s'appuie sur des copies minimales des classes d'OHealth (`patches/src/stubs` : noms et signatures, sans leur
  code) ; le test sur le vrai OHealth vérifie que chaque méthode utilisée existe bien dans l'appli.
- Copie : au démarrage, OHealth lit ses constantes dans « <nom du paquet>.BuildConfig » (classe masquée `tg0`).
  Le patch y remet le nom d'origine, sinon la copie plante aussitôt (`ExceptionInInitializerError`).
- Tâche de fond : `RapatriementNuitsService`, déclarée par le patch dans le processus `:SportDaemonService` (base et
  cloud d'OHealth). Elle appelle directement `SyncSleepDayStat.b()`, sans passer par la synchronisation générale
  (classe masquée `o2m`), qui s'arrête quand l'appli n'a pas été ouverte depuis 7 jours.
- Pas de WorkManager, pourtant présent : OHealth le règle sur le processus `:transport`, seul à reprogrammer les
  tâches après un redémarrage, et rien ne garantit que la copie l'ouvre. `JobScheduler` n'a pas ce défaut.
- Piège de Morphe 2.8.2 : un `invoke-static { pN }` dont le registre dépasse v15 est abandonné sans erreur.
  Utiliser la forme `invoke-static/range { pN .. pN }`.

### Publier une version

Comme dans le [modèle de Morphe](https://github.com/MorpheApp/morphe-patches-template), GitHub fabrique et publie
tout seul :

- travailler sur la branche `dev`. Un commit `feat: …` ou `fix: …` poussé sur `dev` publie une **préversion**
  (`1.1.0-dev.1`) ; un commit `chore: …` ne publie rien ;
- fusionner `dev` dans `main` publie la **version stable**. GitHub ouvre lui-même la demande de fusion ; la fusionner
  sans la condenser (« Create a merge commit », pas « Squash »), puis faire `git pull` sur le PC ;
- ne pas modifier à la main `patches-bundle.json` (ce que lit Morphe Manager), `patches-list.json`, `CHANGELOG.md` ni
  `PATCHES.md`, ni la liste entre les repères `PATCHES_START` et `PATCHES_END` : la publication les écrit ;
- ne pas forcer un `push` par-dessus un commit de publication.

## Licence

GPLv3, voir [LICENSE](LICENSE), avec les conditions supplémentaires de Morphe dans [NOTICE](NOTICE).

Le projet part de [morphe-patches-template](https://github.com/MorpheApp/morphe-patches-template). Le patch « Copie à
côté d'OHealth » est une version modifiée de « Clone app », de
[morphe-patches](https://github.com/MorpheApp/morphe-patches), lui-même tiré de ReVanced. Le paquet publié contient
[morphe-patches-library](https://github.com/MorpheApp/morphe-patches-library) (GPLv3) et
[Gson](https://github.com/google/gson) (Apache 2.0).

OHealth, OnePlus, HeyTap et Morphe sont des marques de leurs propriétaires, citées ici pour dire avec quoi ces patchs
fonctionnent.
