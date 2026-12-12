package net.murasakiyamaimo.transpiler;

import java.util.List;

public class Settings {
    public float rem = 16f;
    public String packageName;
    public String projectName;
    public String projectVersion;
    public String entry;
    public String korelVersion;
    public String elenVersion;
    public String JavaVersion;
    List<SettingsParser.Directive> mavenDepends;
    List<SettingsParser.Directive> korelDepends;
    public Settings(Object packageName, Object projectName, Object projectVersion, Object entry, Object korelVersion, Object elenVersion, Object javaVersion, List<SettingsParser.Directive> mavenDepends, List<SettingsParser.Directive> korelDepends) {
        this.packageName = packageName.toString();
        this.projectName = projectName.toString();
        this.projectVersion = projectVersion.toString();
        this.entry = entry.toString();
        this.korelVersion = korelVersion.toString();
        this.elenVersion = elenVersion.toString();
        this.JavaVersion = javaVersion.toString();
        this.mavenDepends = mavenDepends;
        this.korelDepends = korelDepends;
    }
}
