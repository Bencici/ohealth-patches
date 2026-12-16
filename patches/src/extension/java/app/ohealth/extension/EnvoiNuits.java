package app.ohealth.extension;

import android.content.Context;
import android.util.Log;

import com.heytap.databaseengineservice.sync.responsebean.SleepDayStatPOJO;
import com.heytap.health.dataShare.healthconnect.HealthConnectDataManager;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * Envoie à Santé Connect les nuits qu'OHealth vient de recevoir du cloud.
 *
 * <p>OHealth le fait pour les nuits reçues de la montre, pas pour celles du cloud
 * ({@code SyncSleepDayStat.saveDownloadData} les range seulement dans sa base). Le patch appelle
 * {@link #recues} au début de cette méthode et {@link #enregistrees} à la fin.
 *
 * <p>Le cloud est lu une version de nuit à la fois, donc en rafale lors de la première synchronisation : l'envoi
 * attend que la rafale soit finie, puis part une seule fois depuis le jour de la plus ancienne nuit reçue.
 * Chaque nuit garde le même identifiant dans Santé Connect : la renvoyer la remplace.
 */
public final class EnvoiNuits {
    /** Ce qui reçoit les nuits comprises entre deux instants. */
    public interface Destination {
        void envoyer(long debut, long fin) throws Exception;
    }

    private static final String ETIQUETTE = "OHealthPatchs";
    /** Numéro des nuits (table SleepDayStat) dans OHealth. */
    private static final int TABLE_DES_NUITS = 1052;
    private static final long CALME_MS = 10_000;
    private static final long AUCUNE_NUIT = Long.MAX_VALUE;

    /** L'appli OHealth, notée à son démarrage. */
    static volatile Context contexte;

    private static final EnvoiNuits VERS_SANTE_CONNECT = new EnvoiNuits(CALME_MS, new Destination() {
        @Override
        public void envoyer(long debut, long fin) {
            HealthConnectDataManager santeConnect = new HealthConnectDataManager();
            santeConnect.init(contexte);
            santeConnect.insertData(TABLE_DES_NUITS, debut, fin);
        }
    });

    private final long calmeMs;
    private final Destination destination;
    private final ScheduledExecutorService fil = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
        @Override
        public Thread newThread(Runnable tache) {
            Thread thread = new Thread(tache, "EnvoiNuits");
            thread.setDaemon(true);
            return thread;
        }
    });

    private long debut = AUCUNE_NUIT;
    private ScheduledFuture<?> prevu;

    public EnvoiNuits(long calmeMs, Destination destination) {
        this.calmeMs = calmeMs;
        this.destination = destination;
    }

    /** Appelé avec les nuits reçues du cloud, avant leur enregistrement. Ne lève jamais d'exception. */
    public static void recues(List<?> nuits) {
        try {
            VERS_SANTE_CONNECT.noter(nuits);
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Nuits reçues du cloud illisibles", erreur);
        }
    }

    /** Appelé une fois ces nuits dans la base d'OHealth. Ne lève jamais d'exception. */
    public static void enregistrees() {
        try {
            VERS_SANTE_CONNECT.programmer();
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Envoi à Santé Connect non programmé", erreur);
        }
    }

    /** Retient le jour de la plus ancienne des nuits données. */
    public synchronized void noter(List<?> nuits) {
        if (nuits == null) {
            return;
        }
        for (Object nuit : nuits) {
            if (nuit instanceof SleepDayStatPOJO) {
                debut = Math.min(debut, minuit(((SleepDayStatPOJO) nuit).getDate()));
            }
        }
    }

    /** Programme l'envoi des nuits notées, après un moment sans nouvel appel. */
    public synchronized void programmer() {
        if (debut == AUCUNE_NUIT) {
            return;
        }
        if (prevu != null) {
            prevu.cancel(false);
        }
        prevu = fil.schedule(new Runnable() {
            @Override
            public void run() {
                envoyer();
            }
        }, calmeMs, TimeUnit.MILLISECONDS);
    }

    private void envoyer() {
        long depuis;
        synchronized (this) {
            depuis = debut;
            debut = AUCUNE_NUIT;
        }
        if (depuis == AUCUNE_NUIT) {
            return;
        }
        try {
            destination.envoyer(depuis, System.currentTimeMillis());
            Log.i(ETIQUETTE, "Nuits du cloud transmises à l'envoi vers Santé Connect");
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Envoi à Santé Connect impossible, nouvel essai aux prochaines nuits", erreur);
            synchronized (this) {
                debut = Math.min(debut, depuis);
            }
        }
    }

    /** Le début d'un jour donné sous la forme 20261216 : OHealth relit ses nuits par jour. */
    private static long minuit(int date) {
        try {
            return LocalDate.of(date / 10000, date / 100 % 100, date % 100)
                    .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        } catch (DateTimeException sansDate) {
            return AUCUNE_NUIT;
        }
    }
}
