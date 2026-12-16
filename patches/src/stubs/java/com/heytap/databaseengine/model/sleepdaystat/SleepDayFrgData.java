package com.heytap.databaseengine.model.sleepdaystat;

import java.util.List;

/** Copie minimale de la classe d'OHealth 5.1.16 : un morceau de nuit, envoyé à Santé Connect. */
public final class SleepDayFrgData {
    private final long sleepInTime;
    private final long sleepOutTime;
    private List<SleepPiece> sleepUnitDataList;

    public SleepDayFrgData(long sleepInTime, long sleepOutTime, List<SleepPiece> sleepUnitDataList) {
        this.sleepInTime = sleepInTime;
        this.sleepOutTime = sleepOutTime;
        this.sleepUnitDataList = sleepUnitDataList;
    }

    public final long getSleepInTime() {
        return sleepInTime;
    }

    public final long getSleepOutTime() {
        return sleepOutTime;
    }

    public final List<SleepPiece> getSleepUnitDataList() {
        return sleepUnitDataList;
    }

    public final void setSleepUnitDataList(List<SleepPiece> list) {
        this.sleepUnitDataList = list;
    }
}
