package com.doraemon.terminal.net;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

import javax.microedition.io.Connector;
import javax.microedition.io.HttpConnection;

import com.doraemon.terminal.json.SimpleJson;
import com.doraemon.terminal.settings.DoraemonSettings;

public final class DoraemonClient {

    private HttpConnection activeConnection;

    public String postMessage(
            DoraemonSettings settings, String message)
            throws IOException {

        HttpConnection connection = null;
        OutputStream output = null;
        InputStream input = null;

        try {
            connection = (HttpConnection) Connector.open(
                    settings.getBlackBerryConnectionUrl(),
                    Connector.READ_WRITE,
                    true);

            synchronized (this) {
                activeConnection = connection;
            }

            connection.setRequestMethod(HttpConnection.POST);
            connection.setRequestProperty(
                    "Content-Type", "application/json; charset=UTF-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Connection", "close");
            connection.setRequestProperty(
                    "User-Agent", "DoraemonTerminal/2.0");

            if (settings.getApiKey().length() > 0) {
                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + settings.getApiKey());
            }

            String json =
                    SimpleJson.makeMessageRequest(settings, message);

            byte[] payload;

            try {
                payload = json.getBytes("UTF-8");
            } catch (Exception e) {
                payload = json.getBytes();
            }

            connection.setRequestProperty(
                    "Content-Length",
                    String.valueOf(payload.length));

            output = connection.openOutputStream();
            output.write(payload);
            output.flush();

            int status = connection.getResponseCode();

            input = connection.openInputStream();

            String response = readUtf8(input);

            if (status < 200 || status >= 300) {
                String detail =
                        SimpleJson.extractResponseText(response);

                throw new IOException(
                        "HTTP " + status + ": " + detail);
            }

            return SimpleJson.extractResponseText(response);

        } finally {
            if (input != null) {
                try { input.close(); } catch (Exception ignored) {}
            }

            if (output != null) {
                try { output.close(); } catch (Exception ignored) {}
            }

            if (connection != null) {
                try { connection.close(); } catch (Exception ignored) {}
            }

            synchronized (this) {
                if (activeConnection == connection) {
                    activeConnection = null;
                }
            }
        }
    }

    public String testHealth(DoraemonSettings settings)
            throws IOException {

        HttpConnection connection = null;
        InputStream input = null;

        try {
            connection = (HttpConnection) Connector.open(
                    settings.getBlackBerryHealthUrl(),
                    Connector.READ_WRITE,
                    true);

            synchronized (this) {
                activeConnection = connection;
            }

            connection.setRequestMethod(HttpConnection.GET);
            connection.setRequestProperty(
                    "Accept", "application/json");
            connection.setRequestProperty(
                    "Connection", "close");
            connection.setRequestProperty(
                    "User-Agent", "DoraemonTerminal/2.0");

            if (settings.getApiKey().length() > 0) {
                connection.setRequestProperty(
                        "Authorization",
                        "Bearer " + settings.getApiKey());
            }

            int status = connection.getResponseCode();
            input = connection.openInputStream();

            String response = readUtf8(input);

            if (status < 200 || status >= 300) {
                throw new IOException(
                        "Health check returned HTTP " + status);
            }

            return response;

        } finally {
            if (input != null) {
                try { input.close(); } catch (Exception ignored) {}
            }

            if (connection != null) {
                try { connection.close(); } catch (Exception ignored) {}
            }

            synchronized (this) {
                if (activeConnection == connection) {
                    activeConnection = null;
                }
            }
        }
    }

    private String readUtf8(InputStream input)
            throws IOException {

        ByteArrayOutputStream received =
                new ByteArrayOutputStream();

        byte[] buffer = new byte[512];
        int count;

        while ((count = input.read(buffer)) != -1) {
            received.write(buffer, 0, count);

            if (received.size() > 65536) {
                throw new IOException("Response too large");
            }
        }

        byte[] responseBytes = received.toByteArray();

        try {
            return new String(responseBytes, "UTF-8");
        } catch (Exception e) {
            return new String(responseBytes);
        }
    }

    public synchronized void cancel() {
        if (activeConnection != null) {
            try {
                activeConnection.close();
            } catch (Exception ignored) {
            }

            activeConnection = null;
        }
    }
}
