import io.izzel.taboolib.gradle.*
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile


plugins {
    java
    id("io.izzel.taboolib") version "2.0.37"
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
}

kotlin {
    sourceSets.all {
        languageSettings {
            languageVersion = "2.0"
        }
    }
}

taboolib {
    env {
        // 安装模块
        install(Basic)
        install(Bukkit, BukkitUtil, BukkitHook, BukkitNMS, BukkitNMSUtil, BukkitUI, BukkitNMSEntityAI, BukkitNavigation)
        install(Incision)
        debug = true
    }
    description {
        contributors {
            name("CSXFan_Meng")
        }
    }
    version { taboolib = "6.3.0-932e79c" }
    relocate("ink.ptms.um", "csx.incision.um")
    relocate("top.maplex.arim", "csx.incision.arim")
}

repositories {
    mavenCentral()
    maven("https://nexus.maplex.top/repository/maven-releases/")
}

dependencies {
    taboo("ink.ptms:um:1.2.1")
    taboo("top.maplex.arim:Arim:1.3.12")
    compileOnly("ink.ptms:nms-all:1.0.0")
    compileOnly("ink.ptms.core:v12004:12004:mapped")
    compileOnly("ink.ptms.core:v12004:12004:universal")
    compileOnly(fileTree("libs"))
    compileOnly(fileTree("G:/Verify-nettyLibs"))
}

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

tasks.withType<KotlinCompile> {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_1_8)
        freeCompilerArgs.set(listOf("-Xjvm-default=all"))
    }
}

configure<JavaPluginExtension> {
    sourceCompatibility = JavaVersion.VERSION_1_8
    targetCompatibility = JavaVersion.VERSION_1_8
}