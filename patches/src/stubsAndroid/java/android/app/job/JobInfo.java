package android.app.job;

import android.content.ComponentName;

/** Copie minimale de l'API Android, pour compiler et tester le code ajouté à OHealth. */
public class JobInfo {
    public static final int NETWORK_TYPE_NONE = 0;
    public static final int NETWORK_TYPE_ANY = 1;

    private final Builder reglages;

    private JobInfo(Builder reglages) {
        this.reglages = reglages;
    }

    public int getId() {
        return reglages.id;
    }

    public ComponentName getService() {
        return reglages.service;
    }

    public int getNetworkType() {
        return reglages.reseau;
    }

    public boolean isPersisted() {
        return reglages.persistante;
    }

    public long getIntervalMillis() {
        return reglages.periode;
    }

    public long getFlexMillis() {
        return reglages.marge;
    }

    public static final class Builder {
        private final int id;
        private final ComponentName service;
        private int reseau = NETWORK_TYPE_NONE;
        private boolean persistante;
        private long periode;
        private long marge;

        public Builder(int jobId, ComponentName jobService) {
            id = jobId;
            service = jobService;
        }

        public Builder setRequiredNetworkType(int networkType) {
            reseau = networkType;
            return this;
        }

        public Builder setPersisted(boolean isPersisted) {
            persistante = isPersisted;
            return this;
        }

        public Builder setPeriodic(long intervalMillis, long flexMillis) {
            periode = intervalMillis;
            marge = flexMillis;
            return this;
        }

        public JobInfo build() {
            return new JobInfo(this);
        }
    }
}
