package it.alfredo.wegovytracker;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Espone un solo file temporaneo (cache/photo/pasto.jpg) all'app fotocamera, che ci salva
 * la foto del pasto a piena risoluzione. Non esportato: l'accesso è concesso solo
 * temporaneamente all'intent della fotocamera (grantUriPermissions).
 */
public class PhotoProvider extends ContentProvider {
    static final String AUTHORITY = "it.alfredo.wegovytracker.photo";
    static final Uri URI = Uri.parse("content://" + AUTHORITY + "/pasto.jpg");

    static File file(android.content.Context ctx) {
        File dir = new File(ctx.getCacheDir(), "photo");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "pasto.jpg");
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        if (!"/pasto.jpg".equals(uri.getPath())) throw new FileNotFoundException(uri.toString());
        File f = file(getContext());
        int m = mode.contains("w") ? ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE
                : ParcelFileDescriptor.MODE_READ_ONLY;
        return ParcelFileDescriptor.open(f, m);
    }

    @Override public String getType(Uri uri) { return "image/jpeg"; }

    @Override public Cursor query(Uri uri, String[] projection, String sel, String[] args, String sort) {
        File f = file(getContext());
        MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        c.addRow(new Object[]{"pasto.jpg", f.length()});
        return c;
    }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
