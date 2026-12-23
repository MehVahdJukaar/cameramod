
plugins {
    id("com.possible-triangle.core") version "1.4.259"
    id("com.possible-triangle.common") version "1.4.259" apply false
    id("com.possible-triangle.fabric") version "1.4.259" apply false
    id("com.possible-triangle.neoforge") version "1.4.259" apply false
    id("net.mehvahdjukaar.candlelight") version "1.2.7" apply false
}

mod {
    additional.add("mod_description")
    additional.add("mod_credits")
    additional.add("mod_license")
    additional.add("mod_homepage")
    additional.add("mod_authors")
    additional.add("mod_github")
    additional.add("moonlight_min_version")
    additional.add("vista_min_version")
}


subprojects {

    apply(plugin = "com.possible-triangle.core")
    apply(plugin = "net.mehvahdjukaar.candlelight")

    dependencies {
        compileOnly("net.mehvahdjukaar:candlelight:1.2.7")
    }

    repositories {
        nexus()
    }



    upload {
        val modLoader = project.name

        //maven {
        //    nexus()
        //}
        curseforge {
            if (modLoader != "vista-aero") dependencies {
                required("selene")

                optional("exposure")
                optional("distant-horizons")
                optional("cc-tweaked")
                optional("irisshaders")
                optional("sodium")
                optional("entityculling")
                optional("watermedia")
                optional("simple-clouds")
                optional("veil-lib")
                optional("refurbished-furniture")
                optional("lets-do-furniture")
                optional("supernatural")
                optional("jei")

                if (modLoader == "neoforge") {
                    optional("oculus")
                    optional("embeddium")
                    optional("alexs-caves")
                    optional("vampirism-become-a-vampire")
                    optional("create")
                    optional("camera-mod")
                }
                if (modLoader == "fabric") {
                    optional("joy-of-painting")
                }
            }
        }
        modrinth {
            dependencies {
                required("moonlight")

                optional("exposure")
                optional("distanthorizons")
                optional("cc-tweaked")
                optional("iris")
                optional("sodium")
                optional("entityculling")
                optional("watermedia")
                optional("simple-clouds")
                optional("veil")
                optional("supernatural")
                optional("jei")
                optional("flashback")
                // Refurbished Furniture is CurseForge only
                optional("lets-do-furniture")

                if (modLoader == "neoforge") {
                    optional("oculus")
                    optional("embeddium")
                    optional("alexs-caves")
                    optional("vampirism")
                    optional("create")
                    optional("camera-mod")
                }
                if (modLoader == "fabric") {
                    optional("joy-of-painting")
                }
            }
        }

        forEach {
            changelog = rootProject.file("changelog.md").readText()
            versionName = "${mod.id.get()}-${mod.version.get()}-${project.name}"
        }
    }

    tasks.withType<JavaCompile> {
        options.compilerArgs.addAll(listOf("-Xmaxerrs", "4000", "-Xlint:-missing-explicit-ctor", "-Xdoclint:-missing"))
    }

    tasks.withType<Javadoc> {
        (options as StandardJavadocDocletOptions).addStringOption("Xdoclint:none", "-quiet")
    }


    repositories {
        // Standard repositories
        mavenLocal()
        mavenCentral()

        flatDir {
            dirs("mods")
        }

        maven { url = uri("https://jitpack.io") }

        maven { url = uri("https://maven.neoforged.net/releases") }
        maven { url = uri("https://maven.architectury.dev") }
        maven { url = uri("https://maven.parchmentmc.org") }
        maven { url = uri("https://maven.neoforged.net") }

        maven { url = uri("https://maven.createmod.net") } // Create Mod, Ponder, Flywheel
        maven { url = uri("https://maven.blamejared.com") } // JEI, Vazkii's Mods
        maven { url = uri("https://maven.ladysnake.org/releases") } // Ladysnake mods
        maven { url = uri("https://maven.tterrag.com/") } // Flywheel, EnderIO
        maven { url = uri("https://mvn.devos.one/releases/") } // Registrate, Porting Lib (releases)
        maven { url = uri("https://mvn.devos.one/snapshots/") } // Registrate, Porting Lib (snapshots)
        // maven { url = uri("https://maven.terraformersmc.com/") } // TerraformersMC mods
        maven { url = uri("https://maven.saps.dev/releases") } // FTB Mods
        maven { url = uri("https://dl.cloudsmith.io/public/tslat/sbl/maven/") }
        maven { url = uri("https://maven.theillusivec4.top/") } // Curios API
        maven { url = uri("https://maven.squiddev.cc") } // CC: Tweaked
        maven { url = uri("https://maven.su5ed.dev/releases") } // SU5ED mods
        maven { url = uri("https://harleyoconnor.com/maven") } // Dynamic Trees
        maven { url = uri("https://maven.misterpemodder.com/libs-release/") } // ShulkerBoxTooltip
        maven { url = uri("https://maven.firstdarkdev.xyz/snapshots") } // FirstDarkDev (snapshots)
        maven { url = uri("https://raw.githubusercontent.com/Fuzss/modresources/main/maven") } // Fuzss' Mod Resources
        maven { url = uri("https://maven.jamieswhiteshirt.com/libs-release") } // Jamie's Mods
        maven { url = uri("https://maven.ryanhcode.dev/releases") }

    }
}
