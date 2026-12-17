# Patches

> Generated from `patches-list.json` — **v1.0.0-dev.1** (`dev`) · **7 patches** across **1 app** · back to [README](README.md)

---

## OHealth (com.heytap.health.international)

**Supported versions:** `5.1.16_6754b7e_261203`

| Patch | Details |
|---|---|
| **Copie à côté d'OHealth** | Installe l'appli patchée sous un autre nom de paquet, à côté de l'OHealth officiel qui garde la montre. La copie n'a pas de montre : elle reprend l'historique du compte HeyTap depuis le cloud. Sans ce patch, il faut d'abord désinstaller OHealth (et la montre est perdue).<br><sub>Options: Nom de paquet, Nom affiché</sub> |
| **Envoi automatique des nuits** | Les nuits reçues du cloud HeyTap partent aussitôt vers Santé Connect, avec leurs phases, et l'appli va chercher les nouvelles toutes les quatre heures environ, sans qu'on l'ouvre. Utile surtout à la copie, qui n'a pas de montre. Autoriser l'appli à fonctionner en arrière-plan sans restriction de batterie. |
| **Journal de diagnostic** | Pour chercher une panne sur un téléphone sans ADB : active le journal détaillé d'OHealth (synchronisation avec le cloud, requêtes) et le recopie dans Téléchargements/OHealth-journal tant que l'appli tourne. Le fichier contient les jetons du compte et des données de santé : le garder pour soi, et ne laisser ce patch que le temps du diagnostic. |
| **Pas de fermeture une fois re-signé** | Une appli patchée est signée avec une autre clé que celle de OnePlus. OHealth le détecte quand il a besoin d'une de ses clés d'API (réglages, compte, Strava…) et se ferme aussitôt. Ce patch retire ce contrôle. |
| **Phases de sommeil dans Santé Connect** | OHealth envoie ses nuits à Santé Connect sans les phases (léger, profond, paradoxal, éveil) : il les garde pour le sommeil principal mais crée chaque morceau de nuit sans elles. Ce patch donne à chaque morceau les phases du sommeil principal sur ses horaires. Les nuits déjà envoyées sont remplacées à la prochaine synchronisation complète. |
| **Renvoi complet vers Santé Connect** | OHealth n'envoie à Santé Connect au fil de l'eau que ce qui vient de la montre ; ce qu'il reçoit du cloud n'y part qu'au moment où l'on accorde les autorisations. Avec ce patch, le bouton de l'écran Santé Connect d'OHealth renvoie tout l'historique quand les autorisations sont déjà accordées, puis ouvre les réglages de Santé Connect comme avant. Indispensable pour la copie, qui n'a pas de montre. |
| **Signature d'origine** | Quand OHealth lit sa propre signature, par exemple pour le compte HeyTap, il obtient celle de OnePlus et non celle de la clé du patch. Augmente les chances que la connexion au compte soit acceptée. Utilise le patch « Spoof signature » de Morphe. |

---
