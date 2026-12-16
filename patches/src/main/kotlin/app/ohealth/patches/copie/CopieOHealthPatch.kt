/*
 * Version modifiée du patch « Clone app » de Morphe (patches/all/misc/clone/CloneAppPatch.kt), réécrite et
 * complétée pour OHealth en décembre 2026 par ben-3. Ce n'est pas un fichier du projet Morphe. L'avis d'origine,
 * qu'il faut conserver en entier :
 *
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-patches
 *
 * Original code hard forked from:
 * https://github.com/ReVanced/revanced-patches/blob/724e6d61b2ecd868c1a9a37d465a688e83a74799/patches/src/main/kotlin/app/revanced/patches/all/misc/packagename/ChangePackageNamePatch.kt
 *
 * File-Specific License Notice (GPLv3 Section 7 Terms)
 *
 * This file is part of the Morphe project and is licensed under
 * the GNU General Public License version 3 (GPLv3), with the Additional
 * Terms under Section 7 described in the LICENSE file.
 *
 * https://www.gnu.org/licenses/gpl-3.0.html
 *
 * Section 7b: Notice Preservation
 * -------------------------------
 * This entire comment block must be preserved in all copies,
 * distributions, and derivative works of this file, in both
 * original and modified source forms.
 *
 * Portions of this software are provided "AS IS" by the Morphe software project.
 * Any express or implied warranties, including the implied warranties of
 * merchantability and fitness for a particular purpose, are disclaimed.
 */

package app.ohealth.patches.copie

import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.packageMetadata
import app.morphe.patcher.patch.patch
import app.morphe.patcher.patch.replaceStrings
import app.morphe.patcher.patch.resourceXml
import app.morphe.patcher.patch.stringOption
import app.morphe.patcher.string
import app.morphe.patcher.StringComparisonType
import app.morphe.patcher.xml.XmlElement
import app.ohealth.patches.shared.Compatibilite.OHEALTH
import app.ohealth.patches.shared.Compatibilite.PAQUET_OHEALTH
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.MethodReference
import java.util.logging.Logger

/** Règles d'Android : au moins deux segments, chacun commençant par une lettre. */
private val NOM_DE_PAQUET = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")

/** Attributs du manifeste qui désignent une permission. */
private val ATTRIBUTS_PERMISSION = listOf("android:permission", "android:readPermission", "android:writePermission")

@Suppress("unused")
val copieOHealthPatch = patch(
    name = "Copie à côté d'OHealth",
    description = "Installe l'appli patchée sous un autre nom de paquet, à côté de l'OHealth officiel " +
        "qui garde la montre. La copie n'a pas de montre : elle reprend l'historique du compte HeyTap " +
        "depuis le cloud. Sans ce patch, il faut d'abord désinstaller OHealth (et la montre est perdue).",
    default = false,
) {
    compatibleWith(OHEALTH)

    val paquet by stringOption(
        // Morphe Manager reconnaît une copie à cette clé : il la range à part de l'appli d'origine.
        key = "packageName",
        default = "$PAQUET_OHEALTH.phases",
        title = "Nom de paquet",
        description = "Nom de paquet de la copie. Doit être différent de celui d'OHealth.",
        required = true,
    ) { it != null && it.matches(NOM_DE_PAQUET) && it != PAQUET_OHEALTH }

    val nomAffiche by stringOption(
        key = "nomAffiche",
        default = "OHealth Phases",
        title = "Nom affiché",
        description = "Nom de la copie sur l'écran d'accueil et dans Santé Connect. Vide : garder « OHealth ».",
    )

    execute {
        val ancien = packageMetadata.packageName
        val nouveau = paquet!!

        // Ancien nom → nouveau nom, pour les permissions et les « authorities » des fournisseurs de contenu.
        val renommes = linkedMapOf<String, String>()
        fun renommer(nom: String) = renommes.getOrPut(nom) {
            if (nom.startsWith("$ancien.")) nom.replaceFirst(ancien, nouveau) else "${nouveau}_$nom"
        }

        val autoritesEnRessource = mutableSetOf<String>()

        resourceXml("AndroidManifest.xml").use { manifeste ->
            manifeste.root.setAttribute("package", nouveau)

            // Deux applis ne peuvent pas déclarer la même permission avec des signatures différentes :
            // toutes celles d'OHealth changent de nom, ainsi que leurs usages dans le manifeste.
            manifeste.elements("permission").forEach { permission ->
                val nom = permission.attribute("android:name") ?: return@forEach
                if (!nom.startsWith('.')) permission.setAttribute("android:name", renommer(nom))
            }
            val permissionsDeclarees = renommes.keys.toSet()
            manifeste.elements().forEach { element ->
                val attributs = if (element.tag == "uses-permission") listOf("android:name") else ATTRIBUTS_PERMISSION
                attributs.forEach { attribut ->
                    element.attribute(attribut)?.takeIf { it in permissionsDeclarees }?.let {
                        element.setAttribute(attribut, renommes.getValue(it))
                    }
                }
                // Processus nommés en entier : OHealth compare son nom de processus à getPackageName().
                element.attribute("android:process")?.takeIf { it.startsWith("$ancien:") }?.let {
                    element.setAttribute("android:process", it.replaceFirst(ancien, nouveau))
                }
                element.attribute("android:taskAffinity")?.takeIf { it == ancien || it.startsWith("$ancien.") }?.let {
                    element.setAttribute("android:taskAffinity", it.replaceFirst(ancien, nouveau))
                }
            }

            // Deux applis ne peuvent pas avoir le même fournisseur de contenu.
            manifeste.elements("provider").forEach { fournisseur ->
                val autorites = fournisseur.attribute("android:authorities") ?: return@forEach
                fournisseur.setAttribute(
                    "android:authorities",
                    autorites.split(';').joinToString(";") { autorite ->
                        if (autorite.startsWith("@string/")) {
                            autoritesEnRessource += autorite.removePrefix("@string/")
                            autorite
                        } else {
                            renommer(autorite)
                        }
                    },
                )
            }

            nomAffiche?.takeIf { it.isNotBlank() }?.let { nom ->
                manifeste.elements("application").forEach { it.setAttribute("android:label", nom) }
                manifeste.elements().filter { it.estUneEntreeDuLanceur() && it.hasAttribute("android:label") }
                    .forEach { it.setAttribute("android:label", nom) }
            }
        }

        if (autoritesEnRessource.isNotEmpty()) {
            resourceXml("res/values/strings.xml").use { chaines ->
                autoritesEnRessource.forEach { nom ->
                    val chaine = chaines.resourceOrNull(nom) ?: return@forEach
                    if (chaine.text.isNotEmpty()) chaine.text = renommer(chaine.text)
                }
            }
        }

        // Le nom d'origine est écrit en dur dans le code (constante BuildConfig.APPLICATION_ID recopiée par
        // le compilateur). Là où OHealth s'adresse à lui-même, il faut le nouveau nom : sinon la copie se
        // connecte au service de données de l'OHealth officiel, ce qu'Android refuse (SecurityException,
        // erreur 100015 : ni données affichées, ni synchronisation).
        val internes = replaceStrings(string(ancien)) { methode, _, _ ->
            if (methode.definingClass in IDENTITE_AUPRES_DES_SERVEURS) null else nouveau
        }

        // Le code d'OHealth écrit certains de ces noms en dur (fournisseurs de fichiers, permissions).
        val remplacements = renommes.flatMap { (avant, apres) ->
            listOf(
                string(avant) to apres,
                string("content://$avant", StringComparisonType.STARTS_WITH) to "content://$apres",
            )
        }
        val remplaces = replaceStrings(remplacements)

        // Après les remplacements ci-dessus, qui changeraient aussi ce nom d'origine-là.
        garderNomPourBuildConfig(ancien)

        Logger.getLogger("CopieOHealth").info(
            "Copie $nouveau : ${renommes.size} noms changés dans le manifeste, $remplaces textes dans le code, " +
                "$internes usages internes du nom d'origine",
        )
    }
}

/**
 * Classes où le nom d'origine sert d'identité de l'appli auprès d'un serveur (météo) ou de la montre (ticket de
 * compte) : il y reste tel quel, comme celui de l'OHealth officiel.
 */
private val IDENTITE_AUPRES_DES_SERVEURS = setOf(
    "Lcom/heytap/device/data/DeviceAccountServiceImpl;",
    "Lcom/heytap/wearable/watch/weather/WeatherDataClientWrap;",
)

/**
 * Au démarrage, OHealth lit ses constantes de compilation dans la classe « <nom du paquet>.BuildConfig ».
 * Cette classe s'appelle toujours com.heytap.health.international.BuildConfig : sous un autre nom de paquet,
 * elle est introuvable et l'appli plante aussitôt (ExceptionInInitializerError).
 *
 * Comme le patch « Clone app » de Morphe pour Reddit, le résultat de getPackageName() est remplacé par le nom
 * d'origine, mais seulement dans l'initialisation de cette classe : sa méthode qui lit les métadonnées du
 * manifeste doit garder le vrai nom, sinon les clés d'API seraient introuvables. Ce nom ne sert sinon qu'à
 * une requête au serveur (appPackName), où le nom d'origine est le bon.
 */
private fun garderNomPourBuildConfig(ancien: String) {
    val initialisation = LectureBuildConfigFingerprint.classDef.methods.firstOrNull { it.name == "<clinit>" }
        ?: throw PatchException("Initialisation de la classe qui lit BuildConfig introuvable")
    val instructions = initialisation.implementation!!.instructions
    val appels = instructions.indices.filter { i ->
        val appel = (instructions[i] as? ReferenceInstruction)?.reference as? MethodReference
        appel?.name == "getPackageName" && appel.parameterTypes.isEmpty() && appel.returnType == "Ljava/lang/String;"
    }
    if (appels.size != 1) {
        throw PatchException("Un seul getPackageName() attendu à l'initialisation de BuildConfig, ${appels.size} trouvés")
    }
    val resultat = instructions[appels.single() + 1]
    if (resultat.opcode != Opcode.MOVE_RESULT_OBJECT) {
        throw PatchException("getPackageName() sans move-result-object à l'initialisation de BuildConfig")
    }
    initialisation.replaceInstruction(
        appels.single() + 1,
        "const-string v${(resultat as OneRegisterInstruction).registerA}, \"$ancien\"",
    )
}

private fun XmlElement.estUneEntreeDuLanceur() =
    (tag == "activity" || tag == "activity-alias") &&
        elements("category").any { it.attribute("android:name") == "android.intent.category.LAUNCHER" }
