package app.ohealth.patches.sommeil

import app.morphe.patcher.extensions.InstructionExtensions.addInstructions
import app.morphe.patcher.patch.PatchException
import app.morphe.patcher.patch.patch
import app.ohealth.patches.shared.Compatibilite.OHEALTH
import com.android.tools.smali.dexlib2.Opcode
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction
import com.android.tools.smali.dexlib2.iface.reference.FieldReference
import com.android.tools.smali.dexlib2.immutable.reference.ImmutableMethodReference

@Suppress("unused")
val renvoiCompletPatch = patch(
    name = "Renvoi complet vers Santé Connect",
    description = "OHealth n'envoie à Santé Connect au fil de l'eau que ce qui vient de la montre ; ce qu'il " +
        "reçoit du cloud n'y part qu'au moment où l'on accorde les autorisations. Avec ce patch, le bouton de " +
        "l'écran Santé Connect d'OHealth renvoie tout l'historique quand les autorisations sont déjà accordées, " +
        "puis ouvre les réglages de Santé Connect comme avant. Indispensable pour la copie, qui n'a pas de montre.",
    default = true,
) {
    compatibleWith(OHEALTH)

    execute {
        // Ce que fait OHealth quand on vient d'accorder les autorisations : vérifier qu'elles y sont toutes,
        // puis lancer l'envoi complet. On l'appelle avec l'ensemble des autorisations que l'écran demande.
        val reponse = AutorisationsAccordeesFingerprint.originalMethod
        val autorisationsDemandees = reponse.implementation!!.instructions.firstNotNullOfOrNull { instruction ->
            ((instruction as? ReferenceInstruction)?.reference as? FieldReference)?.takeIf {
                instruction.opcode == Opcode.IGET_OBJECT && it.type == "Ljava/util/Set;"
            }
        } ?: throw PatchException("Champ des autorisations demandées introuvable")
        val appelReponse = ImmutableMethodReference.of(reponse)

        BoutonSanteConnectFingerprint.let { bouton ->
            val avant = bouton.method.implementation!!.instructions.size
            bouton.method.addInstructions(
                bouton.instructionMatches.first().index,
                """
                    iget-object t0, p0, $autorisationsDemandees
                    invoke-static { p0, t0 }, $appelReponse
                """,
            )
            // Morphe 2.8.2 peut abandonner sans erreur un appel dont il ne sait pas coder les registres.
            if (bouton.method.implementation!!.instructions.size < avant + 2) {
                throw PatchException("Renvoi complet non ajouté au bouton Santé Connect")
            }
        }
    }
}
