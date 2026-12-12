plugins {
    id("java")
}

group = "net.murasakiyamaimo"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

val lwjglVersion = "3.4.0"

// OSとアーキテクチャに応じたネイティブ分類子を決定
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
        languageVersion.set(JavaLanguageVersion.of(21)) // 環境に合わせて変更
    }
}