package com.heytap.databaseengine.model.sleepdaystat;

/** Copie minimale de la classe d'OHealth 5.1.16 : un segment de sommeil (une phase). */
public final class SleepPiece {
    private final String ssoid;
    private final String deviceUniqueId;
    private final long startTimestamp;
    private final long endTimestamp;
    private final int sleepType;
    private final boolean stageSleepEnd;

    public SleepPiece(String ssoid, String deviceUniqueId, long startTimestamp, long endTimestamp,
                      int sleepType, boolean stageSleepEnd) {
        this.ssoid = ssoid;
        this.deviceUniqueId = deviceUniqueId;
        this.startTimestamp = startTimestamp;
        this.endTimestamp = endTimestamp;
        this.sleepType = sleepType;
        this.stageSleepEnd = stageSleepEnd;
    }

    public String getSsoid() {
        return ssoid;
    }

    public String getDeviceUniqueId() {
        return deviceUniqueId;
    }

    public long getStartTimestamp() {
        return startTimestamp;
    }

    public long getEndTimestamp() {
        return endTimestamp;
    }

    public final int getSleepType() {
        return sleepType;
    }

    public final boolean getStageSleepEnd() {
        return stageSleepEnd;
    }
}
