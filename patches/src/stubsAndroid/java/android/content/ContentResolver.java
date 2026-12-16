package android.content;

import android.net.Uri;

import java.io.FileNotFoundException;
import java.io.OutputStream;

/** Copie minimale de l'API Android, pour compiler le code ajouté à OHealth. */
public abstract class ContentResolver {
    public final Uri insert(Uri url, ContentValues values) {
        throw new UnsupportedOperationException();
    }

    public final OutputStream openOutputStream(Uri uri) throws FileNotFoundException {
        throw new UnsupportedOperationException();
    }
}
