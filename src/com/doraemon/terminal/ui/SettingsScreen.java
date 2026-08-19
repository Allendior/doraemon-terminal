package com.doraemon.terminal.ui;

import net.rim.device.api.ui.Field;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.MenuItem;
import net.rim.device.api.ui.UiApplication;
import net.rim.device.api.ui.component.BasicEditField;
import net.rim.device.api.ui.component.Dialog;
import net.rim.device.api.ui.component.LabelField;
import net.rim.device.api.ui.component.Menu;
import net.rim.device.api.ui.component.ObjectChoiceField;
import net.rim.device.api.ui.component.PasswordEditField;
import net.rim.device.api.ui.container.MainScreen;
import net.rim.device.api.ui.decor.BackgroundFactory;

import com.doraemon.terminal.net.DoraemonClient;
import com.doraemon.terminal.settings.DoraemonSettings;
import com.doraemon.terminal.settings.SettingsStore;

/**
 * Options screen in the same dark CRT style as the terminal: black
 * background, cyan-blue section titles over a thin green rule,
 * near-white values, dim hints. Menu-driven like a native BB app -
 * Save / Test Connection / Reveal API Key live on the Menu key and
 * the physical Back key cancels.
 */
public final class SettingsScreen extends MainScreen {

    private static final int COLOR_BG = 0x000000;
    private static final int COLOR_GREEN = 0x00E060;
    private static final int COLOR_BLUE = 0x38B0FF;
    private static final int COLOR_TEXT = 0xD8E8F0;
    private static final int COLOR_MUTED = 0x50707E;

    private static final String[] LANGUAGE_CHOICES = {
        "English", "Hindi", "Punjabi", "Spanish", "French"
    };

    private final TerminalScreen terminalScreen;
    private final SettingsStore store;
    private final DoraemonClient client;

    private final DarkEditField ownerField;
    private final DarkEditField hostField;
    private final DarkEditField portField;
    private final DarkEditField pathField;
    private final DarkPasswordField apiKeyField;
    private final DarkChoiceField languageField;

    public SettingsScreen(
            TerminalScreen terminalScreen,
            SettingsStore store,
            DoraemonSettings current) {

        super(MainScreen.VERTICAL_SCROLL
                | MainScreen.VERTICAL_SCROLLBAR);

        this.terminalScreen = terminalScreen;
        this.store = store;
        this.client = new DoraemonClient();

        getMainManager().setBackground(
                BackgroundFactory.createSolidBackground(COLOR_BG));

        setTitle(new OptionsHeaderField());

        add(new SectionTitleField("PROFILE"));

        ownerField = new DarkEditField(
                "Owner ", current.getOwnerName(), 64);

        add(ownerField);

        add(new HintField(
                "This name is also included in Doraemon's "
                + "system context."));

        add(new SectionTitleField("DORAEMON LINK"));

        hostField = new DarkEditField(
                "Host ", current.getHost(), 64);

        portField = new DarkEditField(
                "Port ", String.valueOf(current.getPort()), 8);

        pathField = new DarkEditField(
                "Chat path ", current.getPath(), 128);

        apiKeyField = new DarkPasswordField(
                "API key ", current.getApiKey(), 160);

        add(hostField);
        add(portField);
        add(pathField);
        add(apiKeyField);

        add(new ReadOnlyRowField(
                "Model", DoraemonSettings.MODEL));

        add(new SectionTitleField("EXPERIENCE"));

        languageField = new DarkChoiceField(
                "Reply language ",
                LANGUAGE_CHOICES,
                indexOfLanguage(current.getReplyLanguage()));

        add(languageField);

        add(new ReadOnlyRowField(
                "Emoji compatibility",
                "Safe fallback enabled"));

        add(new HintField(
                "Emoji and symbols this BlackBerry cannot display "
                + "are converted to [emoji]. Hindi and Punjabi text "
                + "render correctly when the installed device font "
                + "supports them."));

        add(new ReadOnlyRowField(
                "Microphone",
                "In chat menu (beta)"));

        add(new HintField(
                "Actual speech-to-text requires a small "
                + "transcription bridge on the Mac; text chat with "
                + "Doraemon is fully functional today."));

        add(new SectionTitleField("ABOUT"));

        add(new ReadOnlyRowField(
                "Application", "Doraemon Terminal 2.0"));

        add(new ReadOnlyRowField("Owner", "Allen Dior"));

        add(new ReadOnlyRowField(
                "Target", "BlackBerry Bold 9900 / OS 7.1"));

        add(new ReadOnlyRowField(
                "Backend", "Hermes LAN API (hermes-agent)"));
    }

    protected void makeMenu(Menu menu, int instance) {
        menu.add(new MenuItem("Save", 100, 10) {
            public void run() {
                saveAndClose();
            }
        });

        menu.add(new MenuItem("Test Connection", 200, 20) {
            public void run() {
                testConnection();
            }
        });

        menu.add(new MenuItem("Reveal API Key", 300, 30) {
            public void run() {
                Dialog.alert(
                        "API key:\n\n" + apiKeyField.getText());
            }
        });

        super.makeMenu(menu, instance);
    }

    private static int indexOfLanguage(String value) {
        if (value != null) {
            int i;

            for (i = 0; i < LANGUAGE_CHOICES.length; i++) {
                if (LANGUAGE_CHOICES[i].equalsIgnoreCase(value)) {
                    return i;
                }
            }
        }

        return 0;
    }

    private DoraemonSettings collectSettings() throws Exception {
        String owner = ownerField.getText().trim();
        String host = hostField.getText().trim();
        String path = pathField.getText().trim();
        String apiKey = apiKeyField.getText().trim();

        int languageIndex = languageField.getSelectedIndex();

        String language =
                (languageIndex >= 0
                        && languageIndex < LANGUAGE_CHOICES.length)
                ? LANGUAGE_CHOICES[languageIndex]
                : DoraemonSettings.DEFAULT_LANGUAGE;

        if (host.length() == 0) {
            throw new Exception("Enter the Mac Mini IP address.");
        }

        int port;

        try {
            port = Integer.parseInt(portField.getText().trim());

        } catch (Exception e) {
            throw new Exception("Port must be a number.");
        }

        if (port <= 0 || port > 65535) {
            throw new Exception("Port must be between 1 and 65535.");
        }

        return new DoraemonSettings(
                owner, host, port, path, apiKey, language);
    }

    private void saveAndClose() {
        DoraemonSettings settings;

        try {
            settings = collectSettings();

        } catch (Exception e) {
            Dialog.alert(e.getMessage());
            return;
        }

        try {
            store.save(settings);

        } catch (Exception e) {
            Dialog.alert("Could not save settings.");
            return;
        }

        terminalScreen.applySettings(settings);
        UiApplication.getUiApplication().popScreen(this);
    }

    private void testConnection() {
        final DoraemonSettings settings;

        try {
            settings = collectSettings();

        } catch (Exception e) {
            Dialog.alert(e.getMessage());
            return;
        }

        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    final String result =
                            client.testHealth(settings);

                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    Dialog.alert(
                                            "Doraemon link OK.\n\n"
                                            + result);
                                }
                            });

                } catch (final Exception e) {
                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    String detail = e.getMessage();

                                    if (detail == null
                                            || detail.length() == 0) {
                                        detail =
                                                "Connection failed.";
                                    }

                                    Dialog.alert(
                                            "Doraemon link "
                                            + "failed.\n\n"
                                            + detail);
                                }
                            });
                }
            }
        });

        worker.start();
    }

    public boolean onClose() {
        client.cancel();
        UiApplication.getUiApplication().popScreen(this);
        return true;
    }

    /** "DORAEMON://OPTIONS" band with the dual-tone signature rule. */
    private static final class OptionsHeaderField extends Field {

        private static final int PAD = 8;

        OptionsHeaderField() {
            super(Field.NON_FOCUSABLE | Field.USE_ALL_WIDTH);
        }

        protected void layout(int width, int height) {
            Font bold = getFont().derive(Font.BOLD);
            setExtent(width, bold.getHeight() + PAD + 4);
        }

        protected void paint(Graphics graphics) {
            int width = getWidth();
            int height = getHeight();

            graphics.setColor(COLOR_BG);
            graphics.fillRect(0, 0, width, height);

            graphics.setFont(getFont().derive(Font.BOLD));
            graphics.setColor(COLOR_BLUE);
            graphics.drawText(
                    "DORAEMON://OPTIONS", PAD, PAD / 2);

            graphics.setColor(COLOR_BLUE);
            graphics.drawLine(
                    0, height - 3, width, height - 3);
            graphics.setColor(COLOR_GREEN);
            graphics.drawLine(
                    0, height - 1, width, height - 1);
        }
    }

    private static final class SectionTitleField extends LabelField {

        SectionTitleField(String text) {
            super(text, Field.USE_ALL_WIDTH);
            setFont(getFont().derive(Font.BOLD));
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_BLUE);
            super.paint(graphics);

            int y = getHeight() - 1;
            graphics.setColor(COLOR_GREEN);
            graphics.drawLine(0, y, getWidth(), y);
        }
    }

    private static final class HintField extends LabelField {

        HintField(String text) {
            super(text,
                    Field.USE_ALL_WIDTH | LabelField.ELLIPSIS);
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_MUTED);
            super.paint(graphics);
        }
    }

    private static final class ReadOnlyRowField extends LabelField {

        ReadOnlyRowField(String label, String value) {
            super(label + ": " + value, Field.USE_ALL_WIDTH);
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_TEXT);
            super.paint(graphics);
        }
    }

    private static final class DarkEditField extends BasicEditField {

        DarkEditField(String label, String value, int maxChars) {
            super(label, value, maxChars,
                    Field.EDITABLE | Field.USE_ALL_WIDTH);
            setBackground(
                    BackgroundFactory.createSolidBackground(
                            COLOR_BG));
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_TEXT);
            super.paint(graphics);
        }
    }

    private static final class DarkPasswordField
            extends PasswordEditField {

        DarkPasswordField(String label, String value, int maxChars) {
            super(label, value, maxChars,
                    Field.EDITABLE | Field.USE_ALL_WIDTH);
            setBackground(
                    BackgroundFactory.createSolidBackground(
                            COLOR_BG));
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_TEXT);
            super.paint(graphics);
        }
    }

    private static final class DarkChoiceField
            extends ObjectChoiceField {

        DarkChoiceField(
                String label, Object[] choices, int initialIndex) {
            super(label, choices, initialIndex);
            setBackground(
                    BackgroundFactory.createSolidBackground(
                            COLOR_BG));
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_TEXT);
            super.paint(graphics);
        }
    }
}
