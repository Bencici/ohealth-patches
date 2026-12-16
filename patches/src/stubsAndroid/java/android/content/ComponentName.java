package android.content;

/** Copie minimale de l'API Android, pour compiler et tester le code ajouté à OHealth. */
public final class ComponentName {
    private final String nom;

    public ComponentName(Context pkg, Class<?> cls) {
        nom = pkg.getPackageName() + "/" + cls.getName();
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof ComponentName && ((ComponentName) autre).nom.equals(nom);
    }

    @Override
    public int hashCode() {
        return nom.hashCode();
    }

    @Override
    public String toString() {
        return nom;
    }
}
