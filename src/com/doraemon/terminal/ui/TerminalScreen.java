package com.doraemon.terminal.ui;

import java.util.Date;
import java.util.Timer;
import java.util.TimerTask;
import java.util.Vector;

import net.rim.device.api.i18n.SimpleDateFormat;
import net.rim.device.api.system.Bitmap;
import net.rim.device.api.system.Characters;
import net.rim.device.api.ui.Field;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.FontFamily;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.Manager;
import net.rim.device.api.ui.MenuItem;
import net.rim.device.api.ui.UiApplication;
import net.rim.device.api.ui.component.BasicEditField;
import net.rim.device.api.ui.component.Dialog;
import net.rim.device.api.ui.component.LabelField;
import net.rim.device.api.ui.component.Menu;
import net.rim.device.api.ui.container.MainScreen;
import net.rim.device.api.ui.container.VerticalFieldManager;
import net.rim.device.api.ui.decor.BackgroundFactory;

import com.doraemon.terminal.net.DoraemonClient;
import com.doraemon.terminal.settings.DoraemonSettings;
import com.doraemon.terminal.settings.HistoryStore;
import com.doraemon.terminal.settings.SettingsStore;
import com.doraemon.terminal.util.TextCompat;

/**
 * Doraemon Terminal - "22nd century pocket terminal".
 *
 * Dark CRT aesthetic (black, matrix green for Doraemon, cyan-blue
 * for the owner), persistent chat history restored on launch, a
 * falling-code screensaver after idle, and physical-key shortcuts
 * when the history list has focus:
 *
 *   T = top   B = bottom   M = mic   O = options   C = clear
 *
 * Enter always sends. The Menu key carries every action. The agent
 * is presented as DORAEMON; "Hermes" remains only as the backend
 * model name in Options.
 */
public final class TerminalScreen extends MainScreen {

    // CRT palette.
    private static final int COLOR_BG = 0x000000;
    private static final int COLOR_GREEN = 0x00E060;
    private static final int COLOR_GREEN_DIM = 0x0E6034;
    private static final int COLOR_BLUE = 0x38B0FF;
    private static final int COLOR_BLUE_DIM = 0x14486E;
    private static final int COLOR_TEXT = 0xD8E8F0;
    private static final int COLOR_MUTED = 0x50707E;
    private static final int COLOR_RED = 0xFF5040;
    private static final int COLOR_SEPARATOR = 0x122630;
    private static final int COLOR_FOCUS_BG = 0x0E2436;

    // Hermes loads a large context per request (25k+ prompt tokens
    // observed), so replies can take well over a minute on the LAN.
    private static final long REQUEST_TIMEOUT_MS = 180000L;
    private static final int SCROLL_STEP = 56;

    private static final long IDLE_SCREENSAVER_MS = 60000L;
    private static final long IDLE_CHECK_MS = 10000L;

    private final SettingsStore settingsStore;
    private final HistoryStore historyStore;
    private final DoraemonClient client;

    private DoraemonSettings settings;

    private final VerticalFieldManager historyManager;
    private final MessageInputField inputField;
    private final HeaderField header;

    private boolean requestInProgress;
    private int requestToken;
    private String lastDateHeader;
    private TypingRowField typingRow;

    private Timer idleTimer;
    private volatile long lastActivityMs;
    private volatile boolean screensaverUp;

    public TerminalScreen(SettingsStore settingsStore) {
        super(Manager.NO_VERTICAL_SCROLL);

        this.settingsStore = settingsStore;
        this.historyStore = new HistoryStore();
        this.settings = settingsStore.load();
        this.client = new DoraemonClient();

        getMainManager().setBackground(
                BackgroundFactory.createSolidBackground(COLOR_BG));

        header = new HeaderField();
        setTitle(header);
        updateHeader("LINK...", COLOR_MUTED);

        historyManager = new VerticalFieldManager(
                Manager.VERTICAL_SCROLL
                | Manager.VERTICAL_SCROLLBAR
                | Field.USE_ALL_WIDTH
                | Field.USE_ALL_HEIGHT);

        historyManager.setBackground(
                BackgroundFactory.createSolidBackground(COLOR_BG));

        add(historyManager);

        inputField = new MessageInputField();
        setStatus(inputField);

        restoreHistory();

        inputField.setFocus();
        noteActivity();
        startIdleTimer();
        startHealthCheck();
    }

    protected void makeMenu(Menu menu, int instance) {
        menu.add(new MenuItem("Send", 100, 10) {
            public void run() {
                noteActivity();
                sendCurrentMessage();
            }
        });

        menu.add(new MenuItem("Mic (Beta)", 200, 20) {
            public void run() {
                noteActivity();
                showMicInfo();
            }
        });

        menu.add(new MenuItem("Matrix Rain", 300, 30) {
            public void run() {
                startScreensaver();
            }
        });

        menu.add(new MenuItem("Clear Conversation", 400, 40) {
            public void run() {
                noteActivity();
                clearConversation();
            }
        });

        menu.add(new MenuItem("Reconnect", 500, 50) {
            public void run() {
                noteActivity();
                startHealthCheck();
            }
        });

        menu.add(new MenuItem("Shortcuts", 800, 80) {
            public void run() {
                noteActivity();
                showShortcuts();
            }
        });

        menu.add(new MenuItem("Options", 900, 90) {
            public void run() {
                noteActivity();
                openSettings();
            }
        });

        super.makeMenu(menu, instance);
    }

    /**
     * Physical-key shortcuts. Active only while a history row has
     * focus (trackpad up from the input line) so normal typing in
     * the input field is never intercepted.
     */
    protected boolean keyChar(char key, int status, int time) {
        noteActivity();

        if (getLeafFieldWithFocus() != inputField) {
            char lower = Character.toLowerCase(key);

            if (lower == 't') {
                historyManager.setVerticalScroll(0);
                return true;
            }

            if (lower == 'b') {
                scrollBottom();
                return true;
            }

            if (lower == 'm') {
                showMicInfo();
                return true;
            }

            if (lower == 'o') {
                openSettings();
                return true;
            }

            if (lower == 'c') {
                clearConversation();
                return true;
            }

            if (key == Characters.ENTER) {
                inputField.setFocus();
                return true;
            }
        }

        return super.keyChar(key, status, time);
    }

    private void showShortcuts() {
        Dialog.alert(
                "Physical keys\n\n"
                + "Enter sends. Trackpad up/down scrolls. With a "
                + "message row focused:\n\n"
                + "T - jump to top\n"
                + "B - jump to bottom\n"
                + "M - mic (beta)\n"
                + "O - options\n"
                + "C - clear conversation\n\n"
                + "The screensaver starts on its own after a "
                + "minute idle; any key wakes it.");
    }

    public void applySettings(DoraemonSettings newSettings) {
        settings = newSettings;
        updateHeader("LINK...", COLOR_MUTED);

        appendSystemMessage(
                "Settings saved. Endpoint is now "
                + settings.getConnectionLabel() + ".");

        startHealthCheck();
        inputField.setFocus();
    }

    private void openSettings() {
        UiApplication.getUiApplication().pushScreen(
                new SettingsScreen(this, settingsStore, settings));
    }

    private void showMicInfo() {
        Dialog.alert(
                "Mic (Beta)\n\n"
                + "Voice input is wired into the terminal but "
                + "speech-to-text still needs a small transcription "
                + "bridge on the Mac Mini. Text chat with Doraemon "
                + "is fully operational.");
    }

    // ---- Screensaver ----

    private void startIdleTimer() {
        idleTimer = new Timer();

        idleTimer.schedule(new TimerTask() {
            public void run() {
                // Waiting on a slow reply counts as activity, so the
                // screensaver never pops the moment one arrives.
                if (requestInProgress) {
                    noteActivity();
                }

                long idle =
                        System.currentTimeMillis() - lastActivityMs;

                if (idle >= IDLE_SCREENSAVER_MS
                        && !screensaverUp
                        && !requestInProgress
                        && isDisplayed()) {

                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    startScreensaver();
                                }
                            });
                }
            }
        }, IDLE_CHECK_MS, IDLE_CHECK_MS);
    }

    private void startScreensaver() {
        if (screensaverUp) {
            return;
        }

        screensaverUp = true;
        UiApplication.getUiApplication().pushScreen(
                new MatrixRainScreen(this));
    }

    public void screensaverClosed() {
        screensaverUp = false;
        noteActivity();
    }

    private void noteActivity() {
        lastActivityMs = System.currentTimeMillis();
    }

    // ---- Header / status ----

    private void updateHeader(String statusText, int statusColor) {
        header.setStatus(
                statusText,
                statusColor,
                settings.getConnectionLabel());
    }

    private void startHealthCheck() {
        final DoraemonSettings checkSettings = settings;

        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    client.testHealth(checkSettings);

                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    updateHeader(
                                            "LINK ESTABLISHED",
                                            COLOR_GREEN);
                                }
                            });

                } catch (Exception e) {
                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    updateHeader(
                                            "LINK DOWN",
                                            COLOR_RED);
                                }
                            });
                }
            }
        });

        worker.start();
    }

    // ---- Sending ----

    private void sendCurrentMessage() {
        if (requestInProgress) {
            appendSystemMessage(
                    "Doraemon is already processing a request.");
            return;
        }

        final String message = inputField.getText().trim();

        if (message.length() == 0) {
            return;
        }

        inputField.setText("");
        appendUserMessage(message);

        requestInProgress = true;
        updateHeader("TRANSMITTING...", COLOR_BLUE);
        showTyping();

        final int token = ++requestToken;
        final DoraemonSettings requestSettings = settings;

        Thread worker = new Thread(new Runnable() {
            public void run() {
                try {
                    final String reply =
                            client.postMessage(
                                    requestSettings, message);

                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    if (token != requestToken) {
                                        return;
                                    }

                                    requestInProgress = false;
                                    hideTyping();

                                    appendAssistantMessage(
                                            TextCompat.forDisplay(
                                                    reply));

                                    updateHeader(
                                            "LINK ESTABLISHED",
                                            COLOR_GREEN);

                                    inputField.setFocus();
                                }
                            });

                } catch (final Exception e) {
                    UiApplication.getUiApplication().invokeLater(
                            new Runnable() {
                                public void run() {
                                    if (token != requestToken) {
                                        return;
                                    }

                                    requestInProgress = false;
                                    hideTyping();

                                    String detail = e.getMessage();

                                    if (detail == null
                                            || detail.length() == 0) {
                                        detail =
                                                "Doraemon unreachable.";
                                    }

                                    appendSystemMessage(
                                            "Connection error: "
                                            + TextCompat.forDisplay(
                                                    detail));

                                    updateHeader(
                                            "LINK DOWN", COLOR_RED);

                                    inputField.setFocus();
                                }
                            });
                }
            }
        });

        worker.start();
        startWatchdog(token);
    }

    private void startWatchdog(final int token) {
        Thread watchdog = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(REQUEST_TIMEOUT_MS);
                } catch (InterruptedException e) {
                    return;
                }

                UiApplication.getUiApplication().invokeLater(
                        new Runnable() {
                            public void run() {
                                if (token != requestToken
                                        || !requestInProgress) {
                                    return;
                                }

                                requestToken++;
                                requestInProgress = false;
                                hideTyping();
                                client.cancel();

                                appendSystemMessage(
                                        "Doraemon timed out after "
                                        + "3 minutes.");

                                updateHeader(
                                        "LINK DOWN", COLOR_RED);

                                inputField.setFocus();
                            }
                        });
            }
        });

        watchdog.start();
    }

    private void showTyping() {
        if (typingRow == null) {
            typingRow = new TypingRowField();
            historyManager.add(typingRow);
            scrollBottom();
        }
    }

    private void hideTyping() {
        if (typingRow != null) {
            historyManager.delete(typingRow);
            typingRow = null;
        }
    }

    // ---- History rendering + persistence ----

    private void restoreHistory() {
        Vector entries = historyStore.loadAll();
        int count = entries.size();

        if (count == 0) {
            appendSystemMessage(
                    "Terminal online. Ready when you are, "
                    + settings.getOwnerName() + ".");
            return;
        }

        int i;

        for (i = 0; i < count; i++) {
            HistoryStore.Entry entry =
                    (HistoryStore.Entry) entries.elementAt(i);

            Date when = new Date(entry.time);
            maybeInsertDateHeader(when);

            historyManager.add(new MessageRowField(
                    entry.fromAssistant
                            ? "DORAEMON"
                            : settings.getOwnerName().toUpperCase(),
                    entry.text,
                    entry.fromAssistant,
                    when));
        }

        appendSystemMessage(
                count + " messages restored from memory.");

        // At construction time the manager has not been laid out yet,
        // so getVirtualHeight()/getHeight() are still 0 and an
        // immediate scrollBottom() would be a no-op. Defer it.
        UiApplication.getUiApplication().invokeLater(
                new Runnable() {
                    public void run() {
                        scrollBottom();
                    }
                });
    }

    private void maybeInsertDateHeader(Date when) {
        String label =
                new SimpleDateFormat("EEEE, MMMM d").format(when);

        if (lastDateHeader == null
                || !lastDateHeader.equals(label)) {

            lastDateHeader = label;
            historyManager.add(new DateHeaderField(label));
        }
    }

    private void appendUserMessage(String text) {
        String display = TextCompat.forDisplay(text);
        Date now = new Date();

        maybeInsertDateHeader(now);
        historyManager.add(
                new MessageRowField(
                        settings.getOwnerName().toUpperCase(),
                        display, false, now));

        historyStore.append(false, now.getTime(), display);
        scrollBottom();
    }

    private void appendAssistantMessage(String text) {
        String display = TextCompat.forDisplay(text);
        Date now = new Date();

        maybeInsertDateHeader(now);
        historyManager.add(
                new MessageRowField(
                        "DORAEMON", display, true, now));

        historyStore.append(true, now.getTime(), display);
        scrollBottom();
    }

    private void appendSystemMessage(String text) {
        historyManager.add(
                new SystemMessageField(TextCompat.forDisplay(text)));
        scrollBottom();
    }

    private void clearConversation() {
        historyManager.deleteAll();
        lastDateHeader = null;
        typingRow = null;
        historyStore.clear();

        appendSystemMessage("Conversation cleared.");
    }

    private void scrollBottom() {
        // Clamp explicitly - some OS7 firmwares do NOT clamp an
        // out-of-range setVerticalScroll value, which leaves the
        // viewport pinned far below the real content and every row
        // invisibly "above" the screen.
        int max = historyManager.getVirtualHeight()
                - historyManager.getHeight();

        if (max < 0) {
            max = 0;
        }

        historyManager.setVerticalScroll(max);
        historyManager.invalidate();
    }

    private void scrollHistory(int dy) {
        int next =
                historyManager.getVerticalScroll()
                + (dy * SCROLL_STEP);

        int max = historyManager.getVirtualHeight()
                - historyManager.getHeight();

        if (max < 0) {
            max = 0;
        }

        if (next > max) {
            next = max;
        }

        if (next < 0) {
            next = 0;
        }

        historyManager.setVerticalScroll(next);
    }

    public boolean onClose() {
        if (idleTimer != null) {
            idleTimer.cancel();
            idleTimer = null;
        }

        client.cancel();
        requestToken++;
        requestInProgress = false;
        return super.onClose();
    }

    /**
     * Monospace-leaning font when the device offers one, falling
     * back to the inherited font (firmware-dependent family name -
     * same proven pattern as the first build).
     */
    private static Font terminalFont(Font base) {
        try {
            FontFamily family = FontFamily.forName("Monospace");
            return family.getFont(Font.PLAIN, base.getHeight());
        } catch (Exception e) {
            return base;
        }
    }

    /**
     * Custom drawn header: mascot avatar, "DORAEMON TERMINAL" in
     * cyan-blue, live status line, and the dual-tone (blue over
     * green) signature rule.
     */
    private static final class HeaderField extends Field {

        private static final int PAD = 8;

        private final Bitmap avatar;

        private String statusText = "";
        private int statusColor = COLOR_MUTED;
        private String endpoint = "";

        HeaderField() {
            super(Field.NON_FOCUSABLE | Field.USE_ALL_WIDTH);
            avatar = Bitmap.getBitmapResource(
                    "doraemon_avatar_36.png");
        }

        void setStatus(String text, int color, String endpointText) {
            statusText = text;
            statusColor = color;
            endpoint = endpointText;
            invalidate();
        }

        protected void layout(int width, int height) {
            Font font = getFont();
            Font bold = font.derive(Font.BOLD);

            int textHeight =
                    bold.getHeight() + font.getHeight();

            int avatarHeight =
                    avatar != null ? avatar.getHeight() : 0;

            int contentHeight =
                    Math.max(textHeight, avatarHeight);

            setExtent(width, contentHeight + PAD + 4);
        }

        protected void paint(Graphics graphics) {
            int width = getWidth();
            int height = getHeight();

            graphics.setColor(COLOR_BG);
            graphics.fillRect(0, 0, width, height);

            int textX = PAD;
            int y = PAD / 2;

            if (avatar != null) {
                graphics.drawBitmap(
                        PAD, y, avatar.getWidth(),
                        avatar.getHeight(), avatar, 0, 0);
                textX = PAD + avatar.getWidth() + PAD;
            }

            Font font = getFont();
            Font bold = font.derive(Font.BOLD);

            graphics.setFont(bold);
            graphics.setColor(COLOR_BLUE);
            graphics.drawText("DORAEMON TERMINAL", textX, y);

            y += bold.getHeight();

            graphics.setFont(font);
            graphics.setColor(statusColor);
            graphics.drawText(statusText, textX, y);

            int statusWidth = font.getAdvance(statusText);
            graphics.setColor(COLOR_MUTED);
            graphics.drawText(
                    "  " + endpoint,
                    textX + statusWidth, y);

            graphics.setColor(COLOR_BLUE);
            graphics.drawLine(
                    0, height - 3, width, height - 3);
            graphics.setColor(COLOR_GREEN);
            graphics.drawLine(
                    0, height - 1, width, height - 1);
        }
    }

    private final class MessageInputField extends BasicEditField {

        MessageInputField() {
            super("> ", "", 512, Field.EDITABLE);
            setBackground(
                    BackgroundFactory.createSolidBackground(
                            COLOR_BG));
            setFont(terminalFont(getFont()));
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_BLUE_DIM);
            graphics.drawLine(0, 0, getWidth(), 0);

            graphics.setColor(COLOR_GREEN);
            super.paint(graphics);
        }

        protected boolean keyChar(char key, int status, int time) {
            noteActivity();

            if (key == Characters.ENTER) {
                sendCurrentMessage();
                return true;
            }

            return super.keyChar(key, status, time);
        }

        protected boolean navigationMovement(
                int dx, int dy, int status, int time) {

            noteActivity();

            if (dy != 0) {
                scrollHistory(dy);
                return true;
            }

            return super.navigationMovement(dx, dy, status, time);
        }

        protected boolean navigationClick(int status, int time) {
            noteActivity();
            setFocus();
            return true;
        }
    }

    private static final class DateHeaderField extends LabelField {

        DateHeaderField(String text) {
            super("-- " + text + " --",
                    Field.NON_FOCUSABLE | Field.USE_ALL_WIDTH);
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_GREEN_DIM);
            super.paint(graphics);
        }
    }

    private static final class SystemMessageField extends LabelField {

        SystemMessageField(String text) {
            super("[ " + text + " ]",
                    Field.NON_FOCUSABLE | Field.USE_ALL_WIDTH);
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_MUTED);
            super.paint(graphics);
        }
    }

    private static final class TypingRowField extends LabelField {

        TypingRowField() {
            super("[ DORAEMON is thinking... ]",
                    Field.NON_FOCUSABLE | Field.USE_ALL_WIDTH);
        }

        protected void paint(Graphics graphics) {
            graphics.setColor(COLOR_GREEN_DIM);
            super.paint(graphics);
        }
    }

    /**
     * One terminal log row: uppercase sender tag (green for
     * DORAEMON, cyan-blue for the owner) with a matching accent
     * bar, dim timestamp right-aligned, near-white message text,
     * dark separator rule, hand-drawn focus fill.
     */
    private static final class MessageRowField extends Field {

        private static final int PAD = 12;
        private static final int ACCENT_WIDTH = 3;

        private final String sender;
        private final String message;
        private final boolean fromAssistant;
        private final String timestamp;
        private final Vector lines;

        private int rowHeight;

        MessageRowField(
                String sender, String message,
                boolean fromAssistant, Date when) {

            super(Field.FOCUSABLE | Field.USE_ALL_WIDTH);

            this.sender = sender;
            this.message = message == null ? "" : message;
            this.fromAssistant = fromAssistant;
            this.lines = new Vector();
            this.timestamp =
                    new SimpleDateFormat("h:mm a").format(when);
        }

        protected void layout(int width, int height) {
            Font font = getFont();
            Font boldFont = font.derive(Font.BOLD);

            int textWidth = width - (PAD * 2) - ACCENT_WIDTH;

            lines.removeAllElements();
            wrap(message, textWidth, font, lines);

            int headerHeight =
                    Math.max(font.getHeight(), boldFont.getHeight());

            rowHeight =
                    headerHeight
                    + (lines.size() * font.getHeight())
                    + (PAD / 2) + PAD;

            setExtent(width, rowHeight);
        }

        protected void onFocus(int direction) {
            super.onFocus(direction);
            invalidate();
        }

        protected void onUnfocus() {
            super.onUnfocus();
            invalidate();
        }

        protected void paint(Graphics graphics) {
            int width = getWidth();
            int accentColor =
                    fromAssistant ? COLOR_GREEN : COLOR_BLUE;

            if (isFocus()) {
                graphics.setColor(COLOR_FOCUS_BG);
                graphics.fillRect(0, 0, width, rowHeight - 1);
            }

            graphics.setColor(accentColor);
            graphics.fillRect(0, 0, ACCENT_WIDTH, rowHeight - 1);

            Font font = getFont();
            Font boldFont = font.derive(Font.BOLD);

            int textX = ACCENT_WIDTH + PAD;
            int y = PAD / 2;

            graphics.setFont(boldFont);
            graphics.setColor(accentColor);
            graphics.drawText(sender, textX, y);

            int timeWidth = font.getAdvance(timestamp);
            graphics.setFont(font);
            graphics.setColor(COLOR_MUTED);
            graphics.drawText(
                    timestamp, width - PAD - timeWidth, y);

            y += Math.max(font.getHeight(), boldFont.getHeight());

            graphics.setColor(COLOR_TEXT);

            int i;

            for (i = 0; i < lines.size(); i++) {
                String line = (String) lines.elementAt(i);
                graphics.drawText(line, textX, y);
                y += font.getHeight();
            }

            graphics.setColor(COLOR_SEPARATOR);
            graphics.drawLine(
                    0, rowHeight - 1, width, rowHeight - 1);
        }

        private static void wrap(
                String text, int maxWidth, Font font, Vector target) {

            if (text == null || text.length() == 0) {
                target.addElement("");
                return;
            }

            int length = text.length();
            int start = 0;

            while (start < length) {
                if (text.charAt(start) == '\n') {
                    target.addElement("");
                    start++;
                    continue;
                }

                int end = start;
                int lastSpace = -1;

                while (end < length) {
                    char c = text.charAt(end);

                    if (c == '\n') {
                        break;
                    }

                    if (c == ' ') {
                        lastSpace = end;
                    }

                    String candidate = text.substring(start, end + 1);

                    if (font.getAdvance(candidate) > maxWidth) {
                        break;
                    }

                    end++;
                }

                if (end >= length) {
                    target.addElement(
                            trimRight(text.substring(start, length)));
                    break;
                }

                if (text.charAt(end) == '\n') {
                    target.addElement(
                            trimRight(text.substring(start, end)));

                    start = end + 1;
                    continue;
                }

                if (lastSpace >= start) {
                    target.addElement(
                            trimRight(
                                    text.substring(start, lastSpace)));

                    start = lastSpace + 1;

                    while (start < length
                            && text.charAt(start) == ' ') {
                        start++;
                    }

                } else {
                    if (end == start) {
                        end++;
                    }

                    target.addElement(text.substring(start, end));
                    start = end;
                }
            }

            if (target.size() == 0) {
                target.addElement("");
            }
        }

        private static String trimRight(String value) {
            int end = value.length();

            while (end > 0 && value.charAt(end - 1) == ' ') {
                end--;
            }

            return value.substring(0, end);
        }
    }
}
