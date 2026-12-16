package app.ohealth.extension;

import com.heytap.databaseengine.model.CommonBackBean;
import com.heytap.databaseengine.model.sleepdaystat.SleepDayFrgData;
import com.heytap.databaseengine.model.sleepdaystat.SleepDayStat;
import com.heytap.databaseengine.model.sleepdaystat.SleepMainData;
import com.heytap.databaseengine.model.sleepdaystat.SleepPiece;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Rend les phases de sommeil aux nuits qu'OHealth envoie à Santé Connect.
 *
 * <p>OHealth 5.1.16 range chaque nuit en deux parties : le sommeil principal ({@link SleepMainData}),
 * qui garde ses segments (léger, profond, paradoxal, éveil), et les morceaux de nuit
 * ({@link SleepDayFrgData}), qu'il crée toujours avec une liste de segments vide. Or l'envoi à
 * Santé Connect ({@code HCSleepDataStore}) ne lit que les morceaux : les nuits y arrivent sans phases.
 *
 * <p>Le patch appelle {@link #completer} avec le résultat de la lecture de la base, juste avant que
 * {@code HCSleepDataStore} ne crée les sessions de sommeil : chaque morceau sans segments reçoit ceux
 * du sommeil principal compris dans ses horaires. Rien n'est écrit dans la base d'OHealth ni dans le
 * cloud : seules les nuits envoyées à Santé Connect sont complétées.
 */
public final class PhasesSommeil {
    private static final Comparator<SleepPiece> PAR_DEBUT = new Comparator<SleepPiece>() {
        @Override
        public int compare(SleepPiece a, SleepPiece b) {
            long debutA = a.getStartTimestamp();
            long debutB = b.getStartTimestamp();
            return debutA < debutB ? -1 : (debutA == debutB ? 0 : 1);
        }
    };

    private PhasesSommeil() {
    }

    /**
     * Complète les nuits lues par {@code HCSleepDataStore}. Ne lève jamais d'exception : en cas de
     * problème, les nuits partent comme avant, sans phases.
     *
     * @param resultat le résultat de la lecture de la table des nuits, dont {@code getObj()} est la
     *                 liste des {@link SleepDayStat}.
     */
    public static void completer(CommonBackBean resultat) {
        try {
            if (resultat == null || !(resultat.getObj() instanceof List)) {
                return;
            }
            for (Object element : (List<?>) resultat.getObj()) {
                if (element instanceof SleepDayStat) {
                    completerNuit((SleepDayStat) element);
                }
            }
        } catch (Throwable ignoree) {
            // Mieux vaut des nuits sans phases qu'un envoi à Santé Connect interrompu.
        }
    }

    private static void completerNuit(SleepDayStat nuit) {
        List<SleepDayFrgData> morceaux = nuit.getSleepDayFrgDataList();
        if (morceaux == null) {
            return;
        }
        SleepMainData principal = nuit.getSleepMainData();
        List<SleepPiece> segments = principal == null ? null : principal.getSleepUnitDataList();

        for (SleepDayFrgData morceau : morceaux) {
            if (morceau == null) {
                continue;
            }
            List<SleepPiece> siens = morceau.getSleepUnitDataList();
            if (siens != null && !siens.isEmpty()) {
                continue;
            }
            List<SleepPiece> pris = segments == null
                    ? new ArrayList<SleepPiece>()
                    : segmentsEntre(segments, morceau.getSleepInTime(), morceau.getSleepOutTime());
            // Une liste absente ferait planter HCSleepDataStore : elle devient au moins une liste vide.
            if (siens == null || !pris.isEmpty()) {
                morceau.setSleepUnitDataList(pris);
            }
        }
    }

    /**
     * Les segments compris entre {@code debut} et {@code fin}, triés, rognés à ces bornes et sans
     * chevauchement. Santé Connect refuse une session dont une phase sort de la nuit ou en chevauche
     * une autre, et l'envoi s'arrêterait alors sur une exception.
     */
    private static List<SleepPiece> segmentsEntre(List<SleepPiece> segments, long debut, long fin) {
        List<SleepPiece> resultat = new ArrayList<SleepPiece>();
        if (debut >= fin) {
            return resultat;
        }

        List<SleepPiece> tries = new ArrayList<SleepPiece>(segments.size());
        for (SleepPiece segment : segments) {
            if (segment != null) {
                tries.add(segment);
            }
        }
        Collections.sort(tries, PAR_DEBUT);

        long finPrecedente = debut;
        for (SleepPiece segment : tries) {
            long debutSegment = Math.max(segment.getStartTimestamp(), finPrecedente);
            long finSegment = Math.min(segment.getEndTimestamp(), fin);
            if (debutSegment >= finSegment) {
                continue;
            }
            if (debutSegment == segment.getStartTimestamp() && finSegment == segment.getEndTimestamp()) {
                resultat.add(segment);
            } else {
                resultat.add(new SleepPiece(segment.getSsoid(), segment.getDeviceUniqueId(),
                        debutSegment, finSegment, segment.getSleepType(), segment.getStageSleepEnd()));
            }
            finPrecedente = finSegment;
        }
        return resultat;
    }
}
