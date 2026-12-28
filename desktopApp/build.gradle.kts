import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.jetbrains.compose)
    alias(libs.plugins.compose.compiler)
}

group = "org.connectbot"
version = "1.0-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

dependencies {
    // ConnectBot 跨平台 UI library（connectcmpbot_rust，JitPack 發布）。
    // KMP metadata 會依 JVM variant 解析到 shared-jvm jar。
    implementation("com.github.cybernhl.connectcmpbot_rust:shared:0.A.F")
    // main 顯式指定 Transport.sshEngine = SshEngine.RUSSH 需要型別在 classpath。
    implementation("com.github.cybernhl.connectcmpbot_rust:shared-communication:0.A.F")
    implementation(compose.desktop.currentOs)
    implementation(libs.kotlinx.coroutines.swing)
}

compose.desktop {
    application {
        mainClass = "org.connectbot.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe, TargetFormat.Deb)
            // 安裝包顯示名就是 ConnectBot；applicationId/mainClass 仍 org.connectbot 不變。
            // deb 格式規範小寫，jpackage 會正規化為 connectbot_1.0.0_amd64.deb。
            packageName = "ConnectBot"
            packageVersion = "1.0.0"
            description = "ConnectBot SSH client"
            windows {
                // 安裝精靈/開始功能表顯示名 ConnectBot，不用 org.connectbot。
                menuGroup = "ConnectBot"
            }
            macOS {
                // .app/Dock 顯示名 ConnectBot；bundleID 是內部識別維持不變。
                dockName = "ConnectBot"
                bundleID = "org.connectbot"
            }
            linux {
                // desktop entry 顯示名由 packageName 衍生為 ConnectBot。
                menuGroup = "ConnectBot"
            }
        }
    }
}

// 0.A.F distributable macos capacity 再次重觸發（無行為變更）。
// distributable macos capacity 第二次重觸發。
