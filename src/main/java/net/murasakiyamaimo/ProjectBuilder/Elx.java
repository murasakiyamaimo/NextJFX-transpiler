package net.murasakiyamaimo.ProjectBuilder;

import net.murasakiyamaimo.transpiler.SettingsParser;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Objects;

import static net.murasakiyamaimo.transpiler.ProjectLoader.loadSettings;

public class Elx {
    public static SettingsParser.SettingsDocument doc;

    private static void install() {

    }

    public static void main(String[] args) throws IOException, InterruptedException {
        Path currentDir = Path.of("").toAbsolutePath();
        if (Objects.equals(args[0], "init")) {
            BuildDirectory bd = new BuildDirectory();
            bd.buildProject(currentDir, args[1]);
        }
        doc = loadSettings(currentDir);
        if (Objects.equals(args[0], "install")) {
            install();
        }
    }
}
