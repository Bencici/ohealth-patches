package android.content;

/** Copie minimale de l'API Android, pour compiler le code ajouté à OHealth. */
public abstract class Context {
    public abstract ContentResolver getContentResolver();

    public abstract String getPackageName();

    public abstract Object getSystemService(String name);
}
