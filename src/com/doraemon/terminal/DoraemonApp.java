package com.doraemon.terminal;

import net.rim.device.api.ui.UiApplication;

import com.doraemon.terminal.settings.SettingsStore;
import com.doraemon.terminal.ui.TerminalScreen;

public final class DoraemonApp extends UiApplication {

    public static void main(String[] args) {
        DoraemonApp app = new DoraemonApp();
        app.enterEventDispatcher();
    }

    public DoraemonApp() {
        pushScreen(new TerminalScreen(new SettingsStore()));
    }
}
