package android.os;

/** Copie minimale de l'API Android, pour compiler le code ajouté à OHealth. */
public class Build {
    public static class VERSION {
        // Valeurs non constantes : javac ne doit pas les recopier dans le code qui les lit.
        public static final int SDK_INT = Integer.valueOf(0);
        public static final String RELEASE = null;
    }
}
