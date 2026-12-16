package app.ohealth.extension;

import android.content.Context;

import java.io.FileInputStream;
import java.io.IOException;
import java.nio.charset.Charset;

/** OHealth tourne en plusieurs processus, qui exécutent tous le démarrage de l'appli. */
final class Processus {
    private Processus() {
    }

    /** Vrai dans le processus de l'interface, qui porte le nom du paquet. */
    static boolean estPrincipal(Context context) throws IOException {
        return context.getPackageName().equals(nom());
    }

    private static String nom() throws IOException {
        FileInputStream entree = new FileInputStream("/proc/self/cmdline");
        try {
            byte[] octets = new byte[256];
            int lus = entree.read(octets);
            int fin = 0;
            while (fin < lus && octets[fin] != 0) {
                fin++;
            }
            return new String(octets, 0, fin, Charset.forName("UTF-8"));
        } finally {
            entree.close();
        }
    }
}
