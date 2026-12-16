package app.ohealth.patches.journal

import app.morphe.patcher.Fingerprint
import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.extensions.InstructionExtensions.replaceInstruction
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.mutableClassDefBy
import app.morphe.patcher.patch.patch
import app.ohealth.patches.shared.Compatibilite.OHEALTH
import app.ohealth.patches.shared.DemarrageApplicationFingerprint
import app.ohealth.patches.shared.Extension.EXTENSION
import app.ohealth.patches.shared.Extension.JOURNAL_DIAGNOSTIC
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.OneRegisterInstruction
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.iface.reference.MethodReference

@Suppress("unused")
val journalDiagnosticPatch = patch(
    name = "Journal de diagnostic",
    description = "Pour chercher une panne sur un téléphone sans ADB : active le journal détaillé d'OHealth " +
        "(synchronisation avec le cloud, requêtes) et le recopie dans Téléchargements/OHealth-journal tant que " +
        "l'appli tourne. Le fichier contient les jetons du compte et des données de santé : le garder pour soi, " +
        "et ne laisser ce patch que le temps du diagnostic.",
    default = false,
) {
    compatibleWith(OHEALTH)

    extendWith(EXTENSION)

    execute {
        // Forme « range » : p0 peut dépasser v15 (voir le patch des phases de sommeil).
        DemarrageApplicationFingerprint.method.addInstructions(
            0,
            "invoke-static/range { p0 .. p0 }, $JOURNAL_DIAGNOSTIC->demarrer(Landroid/content/Context;)V",
        )

        listOf(MessageJournalAppliFingerprint, MessageJournalBaseFingerprint).forEach { message ->
            activerJournalDetaille(classeDuJournal(message))
        }
    }
}

/** La classe dont la méthode statique (String, String) écrit le message trouvé par [message]. */
private fun classeDuJournal(message: Fingerprint): String {
    val instructions = message.originalMethod.implementation!!.instructions.toList()
    val texte = message.instructionMatches.first().index
    return instructions.drop(texte + 1).firstNotNullOfOrNull { instruction ->
        val appel = (instruction as? ReferenceInstruction)?.reference as? MethodReference
        appel?.takeIf {
            instruction.opcode in setOf(Opcode.INVOKE_STATIC, Opcode.INVOKE_STATIC_RANGE) &&
                it.parameterTypes == listOf("Ljava/lang/String;", "Ljava/lang/String;") &&
                it.returnType == "V"
        }?.definingClass
    } ?: throw PatchException("Classe du journal introuvable après « ${message.instructionMatches.first()} »")
}

/**
 * Les journaux d'OHealth n'écrivent leurs messages détaillés que dans une version de développement :
 * `static final boolean a = <version de développement ?>()`, calculé à l'initialisation de la classe.
 * Ce booléen devient vrai, sans toucher à la fonction elle-même, qui choisit aussi les serveurs de test.
 */
private fun activerJournalDetaille(classe: String) {
    val initialisation = mutableClassDefBy(classe).methods.firstOrNull { it.name == "<clinit>" }
        ?: throw PatchException("Initialisation de $classe introuvable")
    val instructions = initialisation.implementation!!.instructions
    val indices = instructions.indices.filter { i ->
        val ecriture = instructions.getOrNull(i + 1)
        val champ = (ecriture as? ReferenceInstruction)?.reference as? FieldReference
        val calcul = (instructions.getOrNull(i - 1) as? ReferenceInstruction)?.reference as? MethodReference
        instructions[i].opcode == Opcode.MOVE_RESULT &&
            calcul != null && calcul.parameterTypes.isEmpty() && calcul.returnType == "Z" &&
            ecriture?.opcode == Opcode.SPUT_BOOLEAN && champ?.definingClass == classe
    }
    if (indices.size != 1) {
        throw PatchException("Interrupteur du journal de $classe introuvable (${indices.size} candidats)")
    }
    val registre = (instructions[indices.single()] as OneRegisterInstruction).registerA
    initialisation.replaceInstruction(indices.single(), "const/16 v$registre, 0x1")
}
