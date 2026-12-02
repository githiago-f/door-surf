plugins {
    // Aplica a variante correta do Loom conforme a versão do Minecraft
    id("dev.kikugie.loom-back-compat")
}

version = "${sc.properties["mod.version"]}+${sc.current.version}"
base.archivesName = sc.properties["mod.id"]

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    else -> JavaVersion.VERSION_21
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    // Nomes da Mojang nas versões ofuscadas (na 26.1+ o jogo já vem sem ofuscação)
    loomx.applyMojangMappings()

    // Use `mod*` mesmo na 26.1+: o loom-back-compat converte
    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")

    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run") // mundo de teste compartilhado entre as versões
    }
}

java {
    targetCompatibility = requiredJava
    sourceCompatibility = requiredJava
    toolchain {
        vendor = JvmVendorSpec.ADOPTIUM
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

tasks {
    processResources {
        val props = mapOf(
            "id" to sc.properties["mod.id"],
            "name" to sc.properties["mod.name"],
            "version" to version.toString(),
            "minecraft" to sc.properties["mod.mc_compat"],
            "java" to requiredJava.majorVersion,
        )
        inputs.properties(props)
        filesMatching("fabric.mod.json") { expand(props) }
        // Na 1.21.2+ os dados da prancha vão para o "render state" do jogador (mixin extra)
        val clientMixins = buildList {
            add("HumanoidModelMixin")
            add("LivingEntityRendererMixin")
            if (sc.current.parsed >= "1.21.2") add("LivingEntityRenderStateMixin")
        }.joinToString(", ") { "\"$it\"" }
        val mixinProps = mapOf("java" to "JAVA_${requiredJava.majorVersion}", "client_mixins" to clientMixins)
        inputs.properties(mixinProps)
        filesMatching("*.mixins.json") { expand(mixinProps) }
    }

    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
    }

    withType<Jar> {
        from("../../LICENSE") { rename { "${it}_doorsurf" } }
    }

    // Compila e junta o jar desta versão em build/libs/<versão do mod>/
    register<Copy>("buildAndCollect") {
        group = "build"
        description = "Builds the mod jar and copies it to build/libs/{mod version}/"
        inputs.property("version", sc.properties["mod.version"])
        from(loomx.modJar.flatMap { it.archiveFile })
        into(rootProject.layout.buildDirectory.dir("libs/${sc.properties["mod.version"]}"))
    }
}
