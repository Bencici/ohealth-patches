package app.ohealth.extension;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.util.Log;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Recopie le journal Android d'OHealth dans Téléchargements/OHealth-journal, pour chercher une panne sur un
 * téléphone sans ADB.
 *
 * <p>Une appli peut lire son propre journal sans autorisation : « logcat » lancé par l'appli ne montre que les
 * lignes de ses processus. Le processus principal suffit donc, il voit aussi ceux de la synchronisation.
 * La copie dure tant que le processus principal vit, dans la limite de {@link #TAILLE_MAX}.
 */
public final class JournalDiagnostic {
    private static final String ETIQUETTE = "OHealthPatchs";
    private static final long TAILLE_MAX = 200L * 1024 * 1024;
    private static final Charset UTF8 = Charset.forName("UTF-8");

    private static boolean demarre;

    private JournalDiagnostic() {
    }

    /** Appelé au début de Application.onCreate d'OHealth. Ne lève jamais d'exception. */
    public static synchronized void demarrer(Context context) {
        if (demarre || context == null) {
            return;
        }
        try {
            if (!Processus.estPrincipal(context)) {
                return;
            }
            final String paquet = context.getPackageName();
            demarre = true;
            final ContentResolver resolver = context.getContentResolver();
            Thread fil = new Thread(new Runnable() {
                @Override
                public void run() {
                    copierJournal(resolver, paquet);
                }
            }, "JournalDiagnostic");
            fil.setDaemon(true);
            fil.start();
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Journal de diagnostic non démarré", erreur);
        }
    }

    private static void copierJournal(ContentResolver resolver, String paquet) {
        Process logcat = null;
        OutputStream sortie = null;
        try {
            String horodatage = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(new Date());
            ContentValues valeurs = new ContentValues();
            valeurs.put("_display_name", "OHealth-journal-" + horodatage + ".txt");
            valeurs.put("mime_type", "text/plain");
            valeurs.put("relative_path", "Download/OHealth-journal");
            // MediaStore.Downloads.EXTERNAL_CONTENT_URI, écrit en clair : la constante date d'Android 10.
            Uri fichier = resolver.insert(Uri.parse("content://media/external/downloads"), valeurs);
            if (fichier == null) {
                Log.w(ETIQUETTE, "Fichier du journal non créé", null);
                return;
            }
            sortie = resolver.openOutputStream(fichier);
            if (sortie == null) {
                return;
            }
            Writer ecrivain = new OutputStreamWriter(sortie, UTF8);
            ecrivain.write("Journal de diagnostic de " + paquet + ", Android " + Build.VERSION.RELEASE
                    + " (API " + Build.VERSION.SDK_INT + "), commencé le " + horodatage + "\n");
            ecrivain.flush();
            Log.i(ETIQUETTE, "Journal de diagnostic : Download/OHealth-journal/OHealth-journal-" + horodatage + ".txt");

            logcat = Runtime.getRuntime().exec(new String[]{"logcat", "-v", "threadtime"});
            BufferedReader lecteur = new BufferedReader(new InputStreamReader(logcat.getInputStream(), UTF8));
            long ecrits = 0;
            String ligne;
            while ((ligne = lecteur.readLine()) != null) {
                ecrivain.write(ligne);
                ecrivain.write('\n');
                ecrits += ligne.length() + 1;
                if (ecrits > TAILLE_MAX) {
                    ecrivain.write("[journal arrêté : taille maximale atteinte]\n");
                    break;
                }
                // Écrire chaque rafale de lignes, pour ne rien perdre si l'appli est tuée.
                if (!lecteur.ready()) {
                    ecrivain.flush();
                }
            }
            ecrivain.flush();
        } catch (Throwable erreur) {
            Log.w(ETIQUETTE, "Journal de diagnostic interrompu", erreur);
        } finally {
            if (logcat != null) {
                logcat.destroy();
            }
            if (sortie != null) {
                try {
                    sortie.close();
                } catch (Throwable ignoree) {
                    // Rien à faire de plus.
                }
            }
        }
    }
}
