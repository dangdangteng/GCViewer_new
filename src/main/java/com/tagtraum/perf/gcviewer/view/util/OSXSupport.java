package com.tagtraum.perf.gcviewer.view.util;

import com.tagtraum.perf.gcviewer.util.LoggerHelper;

import javax.swing.Action;
import java.awt.Desktop;
import java.awt.Image;
import java.awt.Taskbar;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles macOS desktop integration via the standard {@link Desktop} and {@link Taskbar} APIs.
 */
public class OSXSupport {

    private static final Logger LOGGER = Logger.getLogger(OSXSupport.class.getName());

    /**
     * Registers system About/Quit/Preferences handlers and sets the dock icon.
     *
     * @param aboutAction       the action to use for the About menu item
     * @param quitAction        the action to use for the Quit menu item
     * @param preferencesAction the action to use for the Preferences menu item
     * @param iconImage         the icon image to use for the dock
     */
    public static void initializeMacOSX(Action aboutAction,
                                        Action quitAction,
                                        Action preferencesAction,
                                        Image iconImage) {
        try {
            if (!isOSX()) {
                return;
            }

            // Use the screen menu bar instead of the window menu bar
            System.setProperty("apple.laf.useScreenMenuBar", "true");

            if (!Desktop.isDesktopSupported()) {
                return;
            }
            Desktop desktop = Desktop.getDesktop();
            if (aboutAction != null && desktop.isSupported(Desktop.Action.APP_ABOUT)) {
                desktop.setAboutHandler(e -> aboutAction.actionPerformed(null));
            }
            if (quitAction != null && desktop.isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                desktop.setQuitHandler((e, response) -> quitAction.actionPerformed(null));
            }
            if (preferencesAction != null && desktop.isSupported(Desktop.Action.APP_PREFERENCES)) {
                desktop.setPreferencesHandler(e -> preferencesAction.actionPerformed(null));
            }
            if (iconImage != null && Taskbar.isTaskbarSupported()) {
                Taskbar.getTaskbar().setIconImage(iconImage);
            }
        } catch (Exception e) {
            LoggerHelper.logException(LOGGER, Level.SEVERE, "Failed to perform OS X initialization", e);
        }
    }

    /**
     * Determine whether we are running on Mac OS X or not.
     *
     * @return <code>true</code> if is running on Mac OS X
     */
    public static boolean isOSX() {
        return System.getProperty("os.name").startsWith("Mac OS X");
    }
}
