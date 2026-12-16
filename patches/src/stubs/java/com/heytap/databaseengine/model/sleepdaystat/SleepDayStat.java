package com.heytap.databaseengine.model.sleepdaystat;

import java.util.List;

/** Copie minimale de la classe d'OHealth 5.1.16 : le bilan de sommeil d'une journée. */
public final class SleepDayStat {
    private final SleepMainData sleepMainData;
    private final List<SleepDayFrgData> sleepDayFrgDataList;

    public SleepDayStat(SleepMainData sleepMainData, List<SleepDayFrgData> sleepDayFrgDataList) {
        this.sleepMainData = sleepMainData;
        this.sleepDayFrgDataList = sleepDayFrgDataList;
    }

    public final SleepMainData getSleepMainData() {
        return sleepMainData;
    }

    public final List<SleepDayFrgData> getSleepDayFrgDataList() {
        return sleepDayFrgDataList;
    }
}
