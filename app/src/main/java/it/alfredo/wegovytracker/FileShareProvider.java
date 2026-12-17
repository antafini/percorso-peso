package it.alfredo.wegovytracker;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;

import java.io.File;
import java.io.FileNotFoundException;

/**
 * Condivide due soli file della cache con altre app, solo con permesso temporaneo:
 * - pasto.jpg: la fotocamera ci salva la foto del pasto (lettura/scrittura);
 * - update.apk: l'installer di Android legge l'aggiornamento scaricato (sola lettura).
 * Non esportato: l'accesso passa solo tramite grantUriPermissions sull'intent.
 */
public class FileShareProvider extends ContentProvider {
    static final String AUTHORITY = "it.alfredo.wegovytracker.files";
    static final Uri PHOTO_URI = Uri.parse("content://" + AUTHORITY + "/pasto.jpg");
    static final Uri APK_URI = Uri.parse("content://" + AUTHORITY + "/update.apk");

    static File photoFile(Context ctx) { return file(ctx, "photo", "pasto.jpg"); }
    static File apkFile(Context ctx) { return file(ctx, "update", "update.apk"); }

    private static File file(Context ctx, String dirName, String name) {
        File dir = new File(ctx.getCacheDir(), dirName);
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, name);
    }

    @Override public boolean onCreate() { return true; }

    @Override public ParcelFileDescriptor openFile(Uri uri, String mode) throws FileNotFoundException {
        String path = uri.getPath();
        if ("/pasto.jpg".equals(path)) {
            int m = mode.contains("w") ? ParcelFileDescriptor.MODE_READ_WRITE | ParcelFileDescriptor.MODE_CREATE | ParcelFileDescriptor.MODE_TRUNCATE
                    : ParcelFileDescriptor.MODE_READ_ONLY;
            return ParcelFileDescriptor.open(photoFile(getContext()), m);
        }
        if ("/update.apk".equals(path)) {
            if (mode.contains("w")) throw new FileNotFoundException("sola lettura");
            return ParcelFileDescriptor.open(apkFile(getContext()), ParcelFileDescriptor.MODE_READ_ONLY);
        }
        throw new FileNotFoundException(String.valueOf(uri));
    }

    @Override public String getType(Uri uri) {
        return "/update.apk".equals(uri.getPath()) ? "application/vnd.android.package-archive" : "image/jpeg";
    }

    @Override public Cursor query(Uri uri, String[] projection, String sel, String[] args, String sort) {
        boolean apk = "/update.apk".equals(uri.getPath());
        File f = apk ? apkFile(getContext()) : photoFile(getContext());
        MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
        c.addRow(new Object[]{apk ? "PercorsoPeso.apk" : "pasto.jpg", f.length()});
        return c;
    }
    @Override public Uri insert(Uri uri, ContentValues v) { return null; }
    @Override public int delete(Uri uri, String s, String[] a) { return 0; }
    @Override public int update(Uri uri, ContentValues v, String s, String[] a) { return 0; }
}
