import io.izzel.taboolib.gradle.Basic
import io.izzel.taboolib.gradle.Bukkit
import io.izzel.taboolib.gradle.Incision
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    java
    id("io.izzel.taboolib") version "3.0.4"
    id("org.jetbrains.kotlin.jvm") version "1.9.25"
}

kotlin { sourceSets.all { languageSettings { languageVersion = "2.0" } } }

taboolib {
    env {
        install(Basic)
        install(Bukkit)
        install(Incision)
        debug.set(true)
    }
    description {
        // Old Bukkit versions predate the plugin.yml api-version field.
        bukkitApi.unsetConvention()
        contributors { name("CSXFan_Meng") }
    }
    version { taboolib.set("6.5.0-3d05d45") }
}

repositories {
    mavenCentral()
    maven("https://nexus.maplex.top/repository/maven-releases/")
}

dependencies {
    // Match the ASM version used by the TabooLib shared runtime.
    compileOnly("org.ow2.asm:asm:9.8")
    compileOnly("org.ow2.asm:asm-tree:9.8")
    compileOnly("ink.ptms:nms-all:1.0.0")
    compileOnly("ink.ptms.core:v12004:12004:mapped")
    compileOnly("ink.ptms.core:v12004:12004:universal")
    compileOnly(fileTree("libs"))
    compileOnly(fileTree("G:/Verify-nettyLibs"))
}

tasks.withType<JavaCompile> { options.encoding = "UTF-8" }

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
