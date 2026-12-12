package net.murasakiyamaimo.transpiler;

import java.io.File;
import java.nio.file.Path;

public class ProjectLoader {
    public static SettingsParser.SettingsDocument loadSettings(Path root) {
        File settings = new File(root.resolve("settings.krl").toUri());
        SettingsParser sp = new SettingsParser();
        return sp.parse(settings.toString());
    }
}
