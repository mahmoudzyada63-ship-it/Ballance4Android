package com.biocolab.ballance;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.DocumentsContract;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Handles importing and verifying original Ballance game assets
 * from user storage (Folder via SAF or ZIP archive) into internal app storage.
 * Designed with a low memory footprint (streaming I/O).
 */
public class AssetImporter {
    private static final String TAG = "BallanceAssetImporter";
    public static final String MARKER_FILE = "_installed_marker_";

    public interface Callback {
        void onProgress(String currentFile, int filesCopied);
        void onSuccess(File targetDir);
        void onError(String errorMessage);
    }

    /**
     * Checks whether the target directory contains the essential Ballance files.
     */
    public static boolean hasValidAssets(File targetDir) {
        if (targetDir == null || !targetDir.isDirectory()) {
            return false;
        }
        File baseCmo = new File(targetDir, "base.cmo");
        File databaseTdb = new File(targetDir, "Database.tdb");
        File marker = new File(targetDir, MARKER_FILE);

        // Accept if marker exists or if key game files exist
        if (marker.exists()) {
            return true;
        }
        return baseCmo.exists() && baseCmo.length() > 0 &&
               databaseTdb.exists() && databaseTdb.length() > 0;
    }

    /**
     * Imports assets from a selected ZIP archive using streaming decompression.
     */
    public static void importFromZip(Context context, Uri zipUri, File targetDir, Callback callback) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                if (!targetDir.exists()) {
                    targetDir.mkdirs();
                }

                ContentResolver resolver = context.getContentResolver();
                InputStream inStream = resolver.openInputStream(zipUri);
                if (inStream == null) {
                    mainHandler.post(() -> callback.onError("Cannot open selected ZIP file."));
                    return;
                }

                ZipInputStream zis = new ZipInputStream(inStream);
                ZipEntry entry;
                byte[] buffer = new byte[64 * 1024]; // 64 KB streaming buffer
                int count = 0;

                while ((entry = zis.getNextEntry()) != null) {
                    String name = entry.getName();
                    // Skip MacOS metadata and directory entries
                    if (name.startsWith("__MACOSX") || name.endsWith("/")) {
                        zis.closeEntry();
                        continue;
                    }

                    // Strip leading parent directory if user zipped a top folder
                    if (name.toLowerCase().startsWith("ballance/")) {
                        name = name.substring("ballance/".length());
                    }

                    File outFile = new File(targetDir, name);
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) {
                        parent.mkdirs();
                    }

                    FileOutputStream fos = new FileOutputStream(outFile);
                    int len;
                    while ((len = zis.read(buffer)) > 0) {
                        fos.write(buffer, 0, len);
                    }
                    fos.flush();
                    fos.close();
                    zis.closeEntry();

                    count++;
                    final int currentCount = count;
                    final String currentName = name;
                    if (currentCount % 10 == 0) {
                        mainHandler.post(() -> callback.onProgress(currentName, currentCount));
                    }
                }

                zis.close();
                inStream.close();

                // Validate and write marker
                if (hasValidAssets(targetDir)) {
                    createMarker(targetDir);
                    mainHandler.post(() -> callback.onSuccess(targetDir));
                } else {
                    mainHandler.post(() -> callback.onError("ZIP archive does not contain base.cmo or Database.tdb."));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error importing from ZIP", e);
                mainHandler.post(() -> callback.onError("Import error: " + e.getMessage()));
            }
        }).start();
    }

    /**
     * Imports assets from a user-selected folder via Storage Access Framework (SAF).
     */
    public static void importFromTreeUri(Context context, Uri treeUri, File targetDir, Callback callback) {
        Handler mainHandler = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            try {
                if (!targetDir.exists()) {
                    targetDir.mkdirs();
                }

                ContentResolver resolver = context.getContentResolver();
                Uri docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri));

                int[] count = new int[]{0};
                copyDocumentTree(resolver, docUri, treeUri, targetDir, count, (file, num) -> {
                    if (num % 10 == 0) {
                        mainHandler.post(() -> callback.onProgress(file, num));
                    }
                });

                if (hasValidAssets(targetDir)) {
                    createMarker(targetDir);
                    mainHandler.post(() -> callback.onSuccess(targetDir));
                } else {
                    mainHandler.post(() -> callback.onError("The selected folder does not contain required Ballance files (base.cmo, Database.tdb)."));
                }
            } catch (Exception e) {
                Log.e(TAG, "Error importing from Tree Uri", e);
                mainHandler.post(() -> callback.onError("Folder import failed: " + e.getMessage()));
            }
        }).start();
    }

    private interface InternalProgress {
        void update(String file, int count);
    }

    private static void copyDocumentTree(ContentResolver resolver, Uri parentDocUri, Uri treeUri,
                                         File targetDir, int[] count, InternalProgress progress) throws Exception {
        String parentDocId = DocumentsContract.getDocumentId(parentDocUri);
        Uri childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId);

        String[] projection = new String[]{
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
        };

        Cursor cursor = resolver.query(childrenUri, projection, null, null, null);
        if (cursor == null) return;

        byte[] buffer = new byte[64 * 1024];

        while (cursor.moveToNext()) {
            String docId = cursor.getString(0);
            String name = cursor.getString(1);
            String mime = cursor.getString(2);

            if (DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)) {
                File subDir = new File(targetDir, name);
                if (!subDir.exists()) subDir.mkdirs();
                Uri subDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                copyDocumentTree(resolver, subDocUri, treeUri, subDir, count, progress);
            } else {
                File outFile = new File(targetDir, name);
                Uri fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId);
                InputStream in = resolver.openInputStream(fileUri);
                if (in != null) {
                    OutputStream out = new FileOutputStream(outFile);
                    int len;
                    while ((len = in.read(buffer)) > 0) {
                        out.write(buffer, 0, len);
                    }
                    out.flush();
                    out.close();
                    in.close();
                    count[0]++;
                    progress.update(name, count[0]);
                }
            }
        }
        cursor.close();
    }

    public static void createMarker(File targetDir) {
        try {
            File marker = new File(targetDir, MARKER_FILE);
            marker.createNewFile();
        } catch (Exception ignored) {}
    }
}
