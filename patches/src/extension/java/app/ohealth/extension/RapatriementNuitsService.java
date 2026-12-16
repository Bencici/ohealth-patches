package app.ohealth.extension;

import android.app.job.JobParameters;
import android.app.job.JobService;

/**
 * La tâche de {@link RapatriementNuits}. Le patch la déclare dans le processus « :SportDaemonService », celui où
 * OHealth garde sa base et dialogue avec le cloud.
 */
public final class RapatriementNuitsService extends JobService {
    /**
     * Le rapatriement et l'envoi se font en arrière-plan, sans prévenir de leur fin. La tâche reste donc ouverte
     * le temps qu'ils aboutissent, sinon Android pourrait figer le processus avant.
     */
    private static final long DUREE_MS = 90_000;

    private volatile Thread fil;

    @Override
    public boolean onStartJob(final JobParameters params) {
        fil = new Thread(new Runnable() {
            @Override
            public void run() {
                RapatriementNuits.lancer();
                try {
                    Thread.sleep(DUREE_MS);
                    jobFinished(params, false);
                } catch (InterruptedException arretParAndroid) {
                    // onStopJob : la tâche est déjà finie pour Android.
                }
            }
        }, "RapatriementNuits");
        fil.start();
        return true;
    }

    /** Android interrompt la tâche (réseau perdu…) : les nuits manquantes viendront à la période suivante. */
    @Override
    public boolean onStopJob(JobParameters params) {
        fil.interrupt();
        return false;
    }
}
