package app.ohealth.extension;

import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.util.Log;

import com.heytap.databaseengine.option.DataSyncOption;
import com.heytap.databaseengineservice.sync.syncdata.SyncSleepDayStat;

/**
 * Tire les nouvelles nuits du cloud HeyTap toutes les quelques heures, sans ouvrir l'appli.
 *
 * <p>La tâche est confiée directement au planificateur d'Android, et non à WorkManager, pourtant présent dans
 * OHealth : il y est réglé pour reprendre ses tâches après un redémarrage depuis le seul processus
 * « :transport », celui de la montre, que rien n'ouvre à coup sûr dans une copie sans montre.
 *
 * <p>{@link RapatriementNuitsService} exécute la tâche.
 */
public final class RapatriementNuits {
    private static final String ETIQUETTE = "OHealthPatchs";
    /** Numéro de la tâche, à l'écart de ceux d'OHealth (WorkManager numérote à partir de 0). */
    private static final int TACHE = 20261216;
    private static final long PERIODE_MS = 4 * 3_600_000L;
    /**
     * La tâche passe dans la seconde moitié de chaque période : jamais juste après l'installation, pendant la
     * connexion au compte.
     */
    private static final long MARGE_MS = PERIODE_MS / 2;

    private RapatriementNuits() {
    }

    /** Appelé au début de Application.onCreate d'OHealth, dans chaque processus. Ne lève jamais d'exception. */
    public static void demarrer(Context context) {
        EnvoiNuits.contexte = context;
        try {
            if (Processus.estPrincipal(context)) {
                planifier(context, (JobScheduler) context.getSystemService("jobscheduler"));
            }
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Rapatriement des nuits non planifié", erreur);
        }
    }

    /** Prévoit la tâche, sauf si elle l'est déjà : la prévoir à nouveau la repousserait à chaque ouverture. */
    public static void planifier(Context context, JobScheduler planificateur) {
        JobInfo prevue = planificateur.getPendingJob(TACHE);
        if (prevue != null && prevue.getIntervalMillis() == PERIODE_MS) {
            return;
        }
        planificateur.schedule(new JobInfo.Builder(TACHE, new ComponentName(context, RapatriementNuitsService.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(PERIODE_MS, MARGE_MS)
                .setPersisted(true)
                .build());
        Log.i(ETIQUETTE, "Rapatriement des nuits prévu toutes les " + PERIODE_MS / 3_600_000L + " heures");
    }

    /**
     * Demande au cloud les nuits nouvelles ou modifiées : une requête, plus une par nuit. Rend la main aussitôt ;
     * OHealth enregistre les nuits reçues, puis {@link EnvoiNuits} les envoie. À appeler dans le processus des
     * données d'OHealth. Ne lève jamais d'exception.
     */
    static void lancer() {
        try {
            Log.i(ETIQUETTE, "Rapatriement des nuits");
            new SyncSleepDayStat(new DataSyncOption()).b();
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Rapatriement des nuits impossible", erreur);
        }
    }
}
