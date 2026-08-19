package com.doraemon.terminal.settings;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;

import javax.microedition.rms.RecordStore;

public final class SettingsStore {

    private static final String STORE_NAME = "DoraemonTerminalSettings";

    public synchronized DoraemonSettings load() {
        RecordStore store = null;
        DataInputStream input = null;

        try {
            store = RecordStore.openRecordStore(STORE_NAME, true);

            if (store.getNumRecords() == 0) {
                return DoraemonSettings.defaults();
            }

            byte[] data = store.getRecord(1);
            input = new DataInputStream(new ByteArrayInputStream(data));

            // Existing Hermes-ready builds stored these four fields.
            String host = input.readUTF();
            int port = input.readInt();
            String path = input.readUTF();
            String apiKey = input.readUTF();

            String owner = DoraemonSettings.DEFAULT_OWNER_NAME;
            String language = DoraemonSettings.DEFAULT_LANGUAGE;

            // v2 adds owner/language. If the installed record is older,
            // keep its working network values and use safe defaults here.
            try {
                owner = input.readUTF();
                language = input.readUTF();
            } catch (Exception ignored) {
            }

            if (port <= 0 || port > 65535) {
                port = DoraemonSettings.DEFAULT_PORT;
            }

            return new DoraemonSettings(
                    owner, host, port, path, apiKey, language);

        } catch (Exception e) {
            return DoraemonSettings.defaults();

        } finally {
            if (input != null) {
                try { input.close(); } catch (Exception ignored) {}
            }

            if (store != null) {
                try { store.closeRecordStore(); } catch (Exception ignored) {}
            }
        }
    }

    public synchronized void save(DoraemonSettings settings) throws Exception {
        RecordStore store = null;
        DataOutputStream output = null;

        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            output = new DataOutputStream(bytes);

            // Preserve the legacy field order first for simple migration.
            output.writeUTF(settings.getHost());
            output.writeInt(settings.getPort());
            output.writeUTF(settings.getPath());
            output.writeUTF(settings.getApiKey());

            // v2 fields.
            output.writeUTF(settings.getOwnerName());
            output.writeUTF(settings.getReplyLanguage());
            output.flush();

            byte[] data = bytes.toByteArray();
            store = RecordStore.openRecordStore(STORE_NAME, true);

            if (store.getNumRecords() == 0) {
                store.addRecord(data, 0, data.length);
            } else {
                store.setRecord(1, data, 0, data.length);
            }

        } finally {
            if (output != null) {
                try { output.close(); } catch (Exception ignored) {}
            }

            if (store != null) {
                try { store.closeRecordStore(); } catch (Exception ignored) {}
            }
        }
    }
}
