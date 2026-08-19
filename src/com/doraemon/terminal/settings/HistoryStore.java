package com.doraemon.terminal.settings;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.util.Vector;

import javax.microedition.rms.RecordStore;

/**
 * Persists the conversation so it survives app restarts. One RMS
 * record per message: (boolean fromAssistant, long timeMillis,
 * UTF text). Record IDs increase monotonically with addRecord, so
 * ascending-ID order is chronological order - used both for loading
 * and for trimming the oldest messages once the cap is exceeded.
 */
public final class HistoryStore {

    private static final String STORE_NAME = "DoraemonHistory";
    private static final int MAX_MESSAGES = 100;
    private static final int TRIM_SLACK = 20;

    public static final class Entry {
        public boolean fromAssistant;
        public long time;
        public String text;
    }

    public synchronized Vector loadAll() {
        Vector result = new Vector();
        RecordStore store = null;

        try {
            store = RecordStore.openRecordStore(STORE_NAME, true);

            int lastId = store.getNextRecordID() - 1;
            int id;

            for (id = 1; id <= lastId; id++) {
                byte[] data;

                try {
                    data = store.getRecord(id);
                } catch (Exception gone) {
                    continue;
                }

                DataInputStream input = new DataInputStream(
                        new ByteArrayInputStream(data));

                try {
                    Entry entry = new Entry();
                    entry.fromAssistant = input.readBoolean();
                    entry.time = input.readLong();
                    entry.text = input.readUTF();
                    result.addElement(entry);
                } catch (Exception corrupt) {
                    // Skip unreadable records rather than losing
                    // the whole history.
                } finally {
                    try { input.close(); } catch (Exception ignored) {}
                }
            }

        } catch (Exception e) {
            // Fall through with whatever was readable.

        } finally {
            closeQuietly(store);
        }

        // Cap what we hand back to the UI.
        while (result.size() > MAX_MESSAGES) {
            result.removeElementAt(0);
        }

        return result;
    }

    public synchronized void append(
            boolean fromAssistant, long time, String text) {

        RecordStore store = null;

        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(bytes);

            output.writeBoolean(fromAssistant);
            output.writeLong(time);
            output.writeUTF(text == null ? "" : text);
            output.flush();

            byte[] data = bytes.toByteArray();

            store = RecordStore.openRecordStore(STORE_NAME, true);
            store.addRecord(data, 0, data.length);

            if (store.getNumRecords() > MAX_MESSAGES + TRIM_SLACK) {
                trimOldest(store,
                        store.getNumRecords() - MAX_MESSAGES);
            }

        } catch (Exception e) {
            // History is best-effort; never let persistence break
            // the conversation itself.

        } finally {
            closeQuietly(store);
        }
    }

    public synchronized void clear() {
        try {
            RecordStore.deleteRecordStore(STORE_NAME);
        } catch (Exception e) {
            // Store may simply not exist yet.
        }
    }

    private static void trimOldest(RecordStore store, int count)
            throws Exception {

        int lastId = store.getNextRecordID() - 1;
        int removed = 0;
        int id;

        for (id = 1; id <= lastId && removed < count; id++) {
            try {
                store.getRecord(id);
            } catch (Exception gone) {
                continue;
            }

            store.deleteRecord(id);
            removed++;
        }
    }

    private static void closeQuietly(RecordStore store) {
        if (store != null) {
            try {
                store.closeRecordStore();
            } catch (Exception ignored) {
            }
        }
    }
}
