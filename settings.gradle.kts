pluginManagement {
    repositories {
        gradlePluginPortal()
        maven(url = "https://plugins.gradle.org/m2/")
        mavenCentral()
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        maven {
            url = uri("https://oss.sonatype.org/content/repositories/snapshots")
            name = "SonatypeSnapshots"
            mavenContent {
                snapshotsOnly()
            }
        }
        maven(url = "https://maven.aliyun.com/repository/gradle-plugin/")
        maven(url = "https://maven.aliyun.com/repository/spring-plugin/")
        maven(url = "https://jitpack.io")
        maven(url = "https://s3.amazonaws.com/repo.commonsware.com")
        maven(url = "https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven(url = "https://api.xposed.info/")
        maven(url = "https://jogamp.org/deployment/maven")
        maven(url = "https://developer.huawei.com/repo/")
        maven(url = "https://raw.githubusercontent.com/cybernhl/maven-repository/master/")
        maven(url = "https://maven.aliyun.com/repository/jcenter")
        maven(url = "https://maven.aliyun.com/repository/public/")
        maven(url = "https://maven.aliyun.com/repository/spring/")
        maven(url = "https://maven.aliyun.com/repository/google/")
        maven(url = "https://maven.aliyun.com/repository/grails-core/")
        maven(url = "https://maven.aliyun.com/repository/apache-snapshots/'")
    }
    plugins {

    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

val fullVersion = System.getProperty("java.version", "8.0.0")
val versionComponents = fullVersion
    .split(".")
    .take(2)
    .filter { it.isNotBlank() }
    .map { Integer.parseInt(it) }

val currentJdk = if (versionComponents[0] == 1) versionComponents[1] else versionComponents[0]

@Suppress("UnstableApiUsage")
dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google()
        maven {
            url = uri("https://oss.sonatype.org/content/repositories/snapshots")
            name = "SonatypeSnapshots"
            mavenContent {
                snapshotsOnly()
            }
        }
        maven(url = "https://jitpack.io")
        maven(url = "https://s3.amazonaws.com/repo.commonsware.com")
        maven(url = "https://maven.pkg.jetbrains.space/public/p/compose/dev")
        maven(url = "https://api.xposed.info/")
        maven(url = "https://jogamp.org/deployment/maven")
        maven(url = "https://raw.githubusercontent.com/cybernhl/maven-repository/master/")
        maven(url = "https://maven.aliyun.com/repository/jcenter")
        maven(url = "https://maven.aliyun.com/repository/public/")
        maven(url = "https://maven.aliyun.com/repository/spring/")
        maven(url = "https://maven.aliyun.com/repository/google/")
    }
}
rootProject.name = "AppDemo"

// ---------------------------------------------------------------------------
// 過渡嫁接（第二批）：shared / shared-communication 暫以 project 依賴接
// connectcmpbot_rust 原始碼。最終形態改 depend JitPack library：
//   implementation("com.github.cybernhl.connectcmpbot_rust:shared:0.0.A")
// 打 0.0.A tag 驗證 JitPack 後，移除下方外部 project include。
// 尋找順序：環境變數 CONNECTCMP_ROOT、CI checkout 的 ./connectcmpbot_rust、
// 本機同層目錄 ../connectcmpbot_rust。
// ---------------------------------------------------------------------------
val connectcmpCandidates = listOfNotNull(
    System.getenv("CONNECTCMP_ROOT")?.let { file(it) },
    file("connectcmpbot_rust"),
    file("../connectcmpbot_rust")
)
val connectcmpRoot = connectcmpCandidates.firstOrNull { it.resolve("shared/build.gradle.kts").exists() }
    ?: error("找不到 connectcmpbot_rust 原始碼（試過 CONNECTCMP_ROOT、./connectcmpbot_rust、../connectcmpbot_rust）")

include(":androidApp")
include(":desktopApp")
include(":shared")
project(":shared").projectDir = connectcmpRoot.resolve("shared")
include(":shared-communication")
project(":shared-communication").projectDir = connectcmpRoot.resolve("shared-communication")
