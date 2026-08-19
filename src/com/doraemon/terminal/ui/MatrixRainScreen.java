package com.doraemon.terminal.ui;

import java.util.Random;
import java.util.Timer;
import java.util.TimerTask;

import net.rim.device.api.ui.Field;
import net.rim.device.api.ui.Font;
import net.rim.device.api.ui.Graphics;
import net.rim.device.api.ui.UiApplication;
import net.rim.device.api.ui.container.FullScreen;

/**
 * Falling-code screensaver. Launches from the chat screen's menu or
 * automatically after an idle period; any key press, trackpad move,
 * or click dismisses it and returns to the conversation.
 *
 * Pure Graphics primitives (fillRect + drawText) on a timer - about
 * 7 frames per second, which is deliberate: it keeps the CPU load
 * modest on the 9900 and gives the rain the slightly stuttery CRT
 * cadence of the films.
 */
public final class MatrixRainScreen extends FullScreen {

    private static final int COLOR_BG = 0x000000;
    private static final int COLOR_HEAD = 0xB8FFD0;
    private static final int COLOR_BODY = 0x00E060;
    private static final int COLOR_TAIL = 0x0E6034;

    private static final int FRAME_MS = 140;

    private final TerminalScreen owner;
    private final RainField rain;

    private Timer timer;
    private boolean dismissed;

    public MatrixRainScreen(TerminalScreen owner) {
        this.owner = owner;

        rain = new RainField();
        add(rain);

        timer = new Timer();
        timer.schedule(new TimerTask() {
            public void run() {
                UiApplication.getUiApplication().invokeLater(
                        new Runnable() {
                            public void run() {
                                rain.step();
                            }
                        });
            }
        }, FRAME_MS, FRAME_MS);
    }

    private void dismiss() {
        if (dismissed) {
            return;
        }

        dismissed = true;

        if (timer != null) {
            timer.cancel();
            timer = null;
        }

        owner.screensaverClosed();
        UiApplication.getUiApplication().popScreen(this);
    }

    protected boolean keyChar(char key, int status, int time) {
        dismiss();
        return true;
    }

    protected boolean navigationClick(int status, int time) {
        dismiss();
        return true;
    }

    protected boolean navigationMovement(
            int dx, int dy, int status, int time) {
        dismiss();
        return true;
    }

    public boolean onClose() {
        if (dismissed) {
            return super.onClose();
        }

        dismissed = true;

        if (timer != null) {
            timer.cancel();
            timer = null;
        }

        owner.screensaverClosed();
        return super.onClose();
    }

    private static final class RainField extends Field {

        private static final String GLYPHS =
                "01ABCDEFGHIJKLMNOPQRSTUVWXYZ#$%&*+<>=?";

        private final Random random = new Random();

        private int columnCount;
        private int rowCount;
        private int cellWidth;
        private int cellHeight;

        private int[] head;
        private int[] speed;
        private int[] trail;
        private char[][] glyphs;

        RainField() {
            super(Field.NON_FOCUSABLE
                    | Field.USE_ALL_WIDTH
                    | Field.USE_ALL_HEIGHT);
        }

        protected void layout(int width, int height) {
            setExtent(width, height);

            Font font = getFont();
            cellWidth = font.getAdvance('0') + 3;
            cellHeight = font.getHeight();

            if (cellWidth < 6) {
                cellWidth = 6;
            }

            columnCount = width / cellWidth;
            rowCount = (height / cellHeight) + 1;

            if (columnCount < 1) {
                columnCount = 1;
            }

            if (rowCount < 1) {
                rowCount = 1;
            }

            head = new int[columnCount];
            speed = new int[columnCount];
            trail = new int[columnCount];
            glyphs = new char[columnCount][];

            int c;

            for (c = 0; c < columnCount; c++) {
                glyphs[c] = new char[rowCount];
                resetColumn(c);

                // Stagger the starting positions so the screen
                // doesn't open with a synchronized wall of heads.
                head[c] = -nextInt(rowCount * 2);
            }
        }

        void step() {
            if (glyphs == null) {
                return;
            }

            int c;

            for (c = 0; c < columnCount; c++) {
                head[c] += speed[c];

                if (head[c] - trail[c] > rowCount) {
                    resetColumn(c);
                }

                // Shimmer: mutate one random glyph per column.
                glyphs[c][nextInt(rowCount)] = randomGlyph();
            }

            invalidate();
        }

        private void resetColumn(int c) {
            head[c] = -nextInt(rowCount);
            speed[c] = 1 + nextInt(2);
            trail[c] = 4 + nextInt(10);

            int r;

            for (r = 0; r < rowCount; r++) {
                glyphs[c][r] = randomGlyph();
            }
        }

        private char randomGlyph() {
            return GLYPHS.charAt(nextInt(GLYPHS.length()));
        }

        private int nextInt(int bound) {
            int value = random.nextInt() % bound;
            return value < 0 ? -value : value;
        }

        protected void paint(Graphics graphics) {
            int width = getWidth();
            int height = getHeight();

            graphics.setColor(COLOR_BG);
            graphics.fillRect(0, 0, width, height);

            if (glyphs == null) {
                return;
            }

            int c;
            int k;

            for (c = 0; c < columnCount; c++) {
                int x = c * cellWidth;
                int trailLength = trail[c];

                for (k = 0; k < trailLength; k++) {
                    int row = head[c] - k;

                    if (row < 0 || row >= rowCount) {
                        continue;
                    }

                    if (k == 0) {
                        graphics.setColor(COLOR_HEAD);
                    } else if (k < trailLength / 3) {
                        graphics.setColor(COLOR_BODY);
                    } else {
                        graphics.setColor(COLOR_TAIL);
                    }

                    graphics.drawText(
                            String.valueOf(glyphs[c][row]),
                            x, row * cellHeight);
                }
            }
        }
    }
}
