plugins {
    alias(libs.plugins.mdg)
    alias(libs.plugins.configure.platform)
}

neoForge {
    enable {
        version = libs.versions.neoforge.get()
        setDisableRecompilation(true)
    }

    runs {
        create("client") {
            client()
        }

        create("server") {
            server()

            gameDirectory = project.file("run/server")
        }

        configureEach {
            jvmArgument("-Dmixin.debug.export=true")
            jvmArgument("-XX:+IgnoreUnrecognizedVMOptions")
            jvmArgument("-XX:+AllowEnhancedClassRedefinition")
        }
    }

    mods.register("catnip") {
        sourceSet(sourceSets.main.get())
    }
}

dependencies {
    api(libs.flywheel.neoforge.api)
    runtimeOnly(libs.flywheel.neoforge.asProvider())
}

tasks.withType<Jar>().configureEach {
    exclude("net/minecraft/**")
}
