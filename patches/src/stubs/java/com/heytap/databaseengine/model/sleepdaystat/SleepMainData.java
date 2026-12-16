package com.heytap.databaseengine.model.sleepdaystat;

import java.util.List;

/** Copie minimale de la classe d'OHealth 5.1.16 : le sommeil principal d'une journée. */
public final class SleepMainData {
    private List<SleepPiece> sleepUnitDataList;

    public SleepMainData(List<SleepPiece> sleepUnitDataList) {
        this.sleepUnitDataList = sleepUnitDataList;
    }

    public final List<SleepPiece> getSleepUnitDataList() {
        return sleepUnitDataList;
    }
}
