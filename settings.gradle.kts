pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/")
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10"
    // Aplica a variante certa do Fabric Loom (com/sem remapeamento) e os nomes da Mojang em cada versão
    id("dev.kikugie.loom-back-compat") version "0.4.3"
    // Baixa o JDK certo (21 ou 25) para compilar e rodar cada versão
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

stonecutter {
    create(rootProject) {
        // Um jar por versão listada; a faixa compatível de cada um fica em stonecutter.properties.toml
        versions("1.21.1", "1.21.3", "1.21.4", "1.21.5", "1.21.8", "1.21.10", "1.21.11", "26.1.2", "26.2", "26.3")
        vcsVersion = "1.21.1"
    }
}

rootProject.name = "door-surf"
