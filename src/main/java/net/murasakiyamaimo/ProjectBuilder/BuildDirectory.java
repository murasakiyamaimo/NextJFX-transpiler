package net.murasakiyamaimo.ProjectBuilder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.Scanner;

public class BuildDirectory {
    private String packageName;
    private String appName;
    private int javaVersion;

    private static void writeUtf8(Path file, String content) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        Files.writeString(file, content, StandardCharsets.UTF_8);
    }

    public void buildProject(Path root, String projectName) throws IOException, InterruptedException {
        this.appName = projectName;
        ask();
        buildKorel(root);
        buildJava(root);
    }

    private void ask() {
        Scanner sc = new Scanner(System.in);
        System.out.println("Package Name?");
        packageName = sc.next();
        System.out.println("Java Version?");
        javaVersion = Integer.parseInt(sc.next());
    }

    private void buildKorel(Path root) throws IOException {
        List<String> directories = List.of(
                "src/main",
                "src/components",
                "src/java",
                "build"
        );
        Files.createDirectories(root);
        for (String relPath : directories) {
            Path target = root.resolve(relPath).normalize();
            if (!target.startsWith(root.normalize())) {
                throw new BuilderException("Illegal Path: " + relPath);
            }
            Files.createDirectories(target);
        }

        writeUtf8(root.resolve("settings.korel"), """
                [project]
                name = "%s"
                domain = "%s"
                version = 0.1.0
                entry = "src/main.krl"
                
                [toolchain]
                korel = "^0.1.0"
                elen = "^0.1.0"
                java = "%d"
                
                [dependencies.maven]
                
                [dependencies.korel]
                """.formatted(appName, packageName, javaVersion));
    }

    private void buildJava(Path root) throws IOException, InterruptedException {

        ProcessBuilder pb = new ProcessBuilder(
                "gradle", "init",
                "--type", "java-application",
                "--dsl", "kotlin",
                "--project-name", appName,
                "--package", packageName,
                "--test-framework", "junit-jupiter",
                "--no-incubating"
        );
        Path projectRoot = Path.of(root + "/build/generated");
        pb.directory(projectRoot.toFile());
        pb.inheritIO();
        int exitCode = pb.start().waitFor();
        if (exitCode != 0) {
            throw new BuilderException("Failed gradle init");
        }

        Path buildKts = projectRoot.resolve("build.gradle.kts");
        String customBuildKts = buildCustomGradleKts(packageName, "0.1.0", javaVersion);

        Files.writeString(
                buildKts,
                customBuildKts,
                StandardCharsets.UTF_8,
                StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING
        );

        System.out.println("Replaced build.gradle.kts: " + buildKts.toAbsolutePath());
    }

    private static String buildCustomGradleKts(String packageName, String version, int javaVersion) {
        return """
                plugins {
                    id("java")
                }
                
                group = "%s"
                version = "%s"
                
                repositories {
                    mavenCentral()
                }
                
                val lwjglVersion = "3.4.0"
                
                val osName = System.getProperty("os.name").lowercase()
                val osArch = System.getProperty("os.arch").lowercase()
                
                val lwjglNatives = when {
                    osName.contains("mac") || osName.contains("darwin") -> {
                        if (osArch.startsWith("aarch64") || osArch.startsWith("arm")) {
                            "natives-macos-arm64"
                        } else {
                            "natives-macos"
                        }
                    }
                    osName.contains("win") -> {
                        if (osArch.contains("64")) {
                            if (osArch.startsWith("aarch64")) "natives-windows-arm64" else "natives-windows"
                        } else {
                            "natives-windows-x86"
                        }
                    }
                    else -> {
                        if (osArch.startsWith("aarch64") || osArch.startsWith("arm")) {
                            "natives-linux-arm64"
                        } else {
                            "natives-linux"
                        }
                    }
                }
                
                dependencies {
                    implementation(platform("org.lwjgl:lwjgl-bom:$lwjglVersion"))
                
                    val lwjglModules = listOf("", "-nanovg", "-assimp", "-glfw", "-jemalloc", "-openal", "-opengl", "-stb", "-freetype")
                    lwjglModules.forEach {
                        implementation("org.lwjgl:lwjgl$it:$lwjglVersion")
                        runtimeOnly("org.lwjgl:lwjgl$it:$lwjglVersion:$lwjglNatives")
                    }
                
                    implementation("org.appliedenergistics.yoga:yoga:1.0.0")
                }
                
                java {
                    toolchain {
                        languageVersion.set(JavaLanguageVersion.of(%d))
                    }
                }
                """.formatted(packageName, version, javaVersion);
    }
}