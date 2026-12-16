package com.heytap.databaseengine.model;

/** Copie minimale de la classe d'OHealth 5.1.16 : résultat d'une lecture de la base. */
public class CommonBackBean {
    private int errorCode;
    private Object obj;

    public CommonBackBean(int errorCode, Object obj) {
        this.errorCode = errorCode;
        this.obj = obj;
    }

    public int getErrorCode() {
        return errorCode;
    }

    public Object getObj() {
        return obj;
    }
}
