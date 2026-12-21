package com.vault.storage;

import android.database.Cursor;
import android.database.MatrixCursor;
import android.os.CancellationSignal;
import android.os.ParcelFileDescriptor;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/** Test-APK-only provider. Framework/Java dependencies let it run outside the instrumentation process. */
public final class SyntheticDocumentsProvider extends DocumentsProvider {
    @Override public boolean onCreate() { return true; }
    private static MatrixCursor cursor(String[] columns, Map<String, Object> values) {
        MatrixCursor result = new MatrixCursor(columns);
        MatrixCursor.RowBuilder row = result.newRow();
        for (String column : columns) row.add(values.get(column));
        return result;
    }
    @Override public Cursor queryRoots(String[] projection) {
        String[] columns = projection != null ? projection : new String[] {
            Root.COLUMN_ROOT_ID, Root.COLUMN_DOCUMENT_ID, Root.COLUMN_TITLE,
            Root.COLUMN_FLAGS, Root.COLUMN_MIME_TYPES
        };
        Map<String, Object> values = new HashMap<>();
        values.put(Root.COLUMN_ROOT_ID, "synthetic-root");
        values.put(Root.COLUMN_DOCUMENT_ID, "root");
        values.put(Root.COLUMN_TITLE, "Vault Test PDFs");
        values.put(Root.COLUMN_FLAGS, Root.FLAG_LOCAL_ONLY | Root.FLAG_SUPPORTS_IS_CHILD);
        values.put(Root.COLUMN_MIME_TYPES, "application/pdf");
        return cursor(columns, values);
    }
    private byte[] bytes(String id) throws IOException {
        // Tiny synthetic fixture only, never a real user's source document.
        try (InputStream input = getContext().getAssets().open("synthetic-multipage.pdf")) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int read;
            while ((read = input.read(buffer)) >= 0) output.write(buffer, 0, read);
            output.write(("\n% synthetic provider " + id + "\n").getBytes(StandardCharsets.US_ASCII));
            return output.toByteArray();
        }
    }
    private Map<String, Object> values(String id) {
        Map<String, Object> value = new HashMap<>();
        value.put(Document.COLUMN_DOCUMENT_ID, id);
        value.put(Document.COLUMN_DISPLAY_NAME, id.equals("root") ? "Vault Test PDFs" : id + ".pdf");
        value.put(Document.COLUMN_MIME_TYPE, id.equals("root") ? Document.MIME_TYPE_DIR : "application/pdf");
        try { value.put(Document.COLUMN_SIZE, id.equals("root") ? 0L : (long) bytes(id).length + (id.equals("sample-slow") ? 12L * 1024 * 1024 : 0)); }
        catch (IOException ignored) { value.put(Document.COLUMN_SIZE, null); }
        value.put(Document.COLUMN_FLAGS, 0);
        value.put(Document.COLUMN_LAST_MODIFIED, 1798588800000L);
        return value;
    }
    private String[] columns(String[] projection) {
        return projection != null ? projection : new String[] { Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE,
            Document.COLUMN_FLAGS, Document.COLUMN_LAST_MODIFIED };
    }
    @Override public Cursor queryDocument(String id, String[] projection) {
        return cursor(columns(projection), values(id));
    }
    @Override public Cursor queryChildDocuments(String parent, String[] projection, String sort) {
        String[] columns = columns(projection);
        MatrixCursor result = new MatrixCursor(columns);
        for (String id : new String[] {"sample-a", "sample-b", "sample-slow"}) {
            Map<String, Object> values = values(id);
            MatrixCursor.RowBuilder row = result.newRow();
            for (String column : columns) row.add(values.get(column));
        }
        return result;
    }
    @Override public boolean isChildDocument(String parent, String id) {
        return parent.equals("root") && (id.equals("sample-a") || id.equals("sample-b") || id.equals("sample-slow"));
    }
    @Override public ParcelFileDescriptor openDocument(String id, String mode, CancellationSignal signal)
            throws FileNotFoundException {
        if (!isChildDocument("root", id) || !mode.equals("r")) throw new FileNotFoundException();
        try {
            byte[] content = bytes(id);
            ParcelFileDescriptor[] pipe = ParcelFileDescriptor.createPipe();
            new Thread(() -> {
                try (ParcelFileDescriptor.AutoCloseOutputStream output =
                        new ParcelFileDescriptor.AutoCloseOutputStream(pipe[1])) {
                    output.write(content);
                    if (id.equals("sample-slow")) {
                        byte[] padding = new byte[64 * 1024];
                        java.util.Arrays.fill(padding, (byte) 32);
                        for (int index = 0; index < 192; index++) {
                            output.write(padding);
                            try { Thread.sleep(100); } catch (InterruptedException interrupted) {
                                Thread.currentThread().interrupt(); break;
                            }
                        }
                    }
                } catch (IOException ignored) { /* Consumer may cancel a synthetic import. */ }
            }, "synthetic-pdf-provider").start();
            return pipe[0];
        } catch (IOException ignored) { throw new FileNotFoundException(); }
    }
}
