package android.app.job;

/** Copie minimale de l'API Android, pour compiler et tester le code ajouté à OHealth. */
public abstract class JobScheduler {
    public static final int RESULT_SUCCESS = 1;

    public abstract int schedule(JobInfo job);

    public abstract JobInfo getPendingJob(int jobId);
}
