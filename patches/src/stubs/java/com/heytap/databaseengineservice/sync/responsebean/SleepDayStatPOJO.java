package com.heytap.databaseengineservice.sync.responsebean;

/** Copie minimale de la classe d'OHealth 5.1.16 : une nuit telle que le cloud la renvoie. */
public final class SleepDayStatPOJO {
    private int date;

    /** Jour de la nuit, sous la forme 20261216. */
    public final int getDate() {
        return date;
    }

    public final void setDate(int date) {
        this.date = date;
    }
}
