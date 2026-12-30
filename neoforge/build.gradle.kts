plugins {
    id("com.possible-triangle.neoforge")
}

neoforge {
    dependOn(project(":common"))
    accessWidener(project(":common"))
}

if (findProject(":vista-aero") != null) {
    evaluationDependsOn(":vista-aero")
    tasks.named("classes") { dependsOn(":vista-aero:classes") }
    neoForge {
        mods {
            register("vista_aero") {
                sourceSet(project(":vista-aero").sourceSets["main"])
            }
        }
    }
}

val moonlight_version: String by extra
val supplementaries_version: String by extra
val mixin_squared_version: String by extra
val sable_companion_version: String by extra
val codecui_version: String by extra
val courier_owls_version: String by extra

val sodiumWrapper: Configuration by configurations.creating

dependencies {

    modImplementation("net.mehvahdjukaar:moonlight-neoforge:${moonlight_version}")

    //modRuntimeOnly("net.mehvahdjukaar:codecui-neoforge:${codecui_version}")
    accessTransformers("net.mehvahdjukaar:moonlight-neoforge:${moonlight_version}")

    annotationProcessor("com.github.bawnorton.mixinsquared:mixinsquared-common:${mixin_squared_version}")
    implementation("com.github.bawnorton.mixinsquared:mixinsquared-common:${mixin_squared_version}")
    apiInclude("com.github.bawnorton.mixinsquared:mixinsquared-forge:${mixin_squared_version}")
    implementation("com.github.bawnorton.mixinsquared:mixinsquared-forge:${mixin_squared_version}")


    modImplementation("net.mehvahdjukaar:supplementaries-neoforge:1.21.1-4.1.0")
    modCompileOnly("curse.maven:quark-243121:7640331")
    modCompileOnly("curse.maven:zeta-968868:7640154")

    //modImplementation("cc.tweaked-cobalt:cobalt:0.93")
    modCompileOnly("curse.maven:exposure-871755:8223555")
    modCompileOnly("curse.maven:cc-tweaked-282001:5714512")
    modCompileOnly("curse.maven:jei-238222:7420587")
    modRuntimeOnly("curse.maven:jei-238222:7420587")
    //modRuntimeOnly("maven.modrinth:jade:15.10.5+neoforge")
    //modRuntimeOnly("net.mehvahdjukaar:courier_owls-neoforge:${courier_owls_version}")
    sodiumWrapper("maven.modrinth:sodium:mc1.21.1-0.8.13-neoforge")
    compileOnly(files(provider {
        zipTree(sodiumWrapper.singleFile).matching { include("META-INF/jarjar/*sodium-neoforge*-mod.jar") }.singleFile
    }))
    modCompileOnly("curse.maven:distant-horizons-508933:8908517")
    modCompileOnly("maven.modrinth:iris:1.8.14-beta.1+1.21.1-neoforge")
    modCompileOnly("maven.modrinth:joy-of-painting:73U02HbA")
    modCompileOnly("curse.maven:haunted-harvest-541753:8332283")

    modCompileOnly("curse.maven:geckolib-388172:7707149")
    modCompileOnly("maven.modrinth:watermedia:3.0.0")
    //modRuntimeOnly("maven.modrinth:watermedia-binaries:3.0.0")

    modCompileOnly("curse.maven:vampirism-become-a-vampire-233029:8105838")
    modCompileOnly("curse.maven:supernatural-610880:8275088")
    modCompileOnly("curse.maven:origins-neoforge-1375372:8179055")
    modCompileOnly("curse.maven:jupiter-1072905:7738312") // required by Origins

    //  modImplementation("cc.tweaked:cc-tweaked-1.21.1-forge:1.117.0")
    modCompileOnly("curse.maven:quark-243121:7640331")
    modCompileOnly("curse.maven:simple-clouds-1121215:6928979")

    modCompileOnly("curse.maven:refurbished-furniture-897116:7473565")
    modCompileOnly("curse.maven:framework-549225:7462477")

    modCompileOnly("curse.maven:lets-do-furniture-1062363:9203784")
    modCompileOnly("curse.maven:architectury-api-419699:8492726")
    modCompileOnly("curse.maven:cloth-config-348521:5729127")

    modCompileOnly("curse.maven:camera-mod-289310:6715623")

    modCompileOnly("foundry.veil:veil-neoforge-1.21.1:4.4.1")
    modCompileOnly("maven.modrinth:sable:vmXpTRHT")

    modCompileOnly("curse.maven:spotlights-or-something-1565038:8429512")
    modCompileOnly("curse.maven:headlight-1190219:6282140") // 2.0.1
    modCompileOnly("curse.maven:create-train-lights-1318080:7761822") // v1.1.1
    modCompileOnly("maven.modrinth:flare-guns:1.0.0")
    modCompileOnly("maven.modrinth:balm:21.0.66+neoforge-1.21.1")
    modCompileOnly("curse.maven:create-328085:7963363")
    modCompileOnly("curse.maven:create-aeronautics-676721:8240058")
    modRuntimeOnly("maven.modrinth:create:UjX6dr61") // 6.0.10
    modImplementation("maven.modrinth:createaddition:hsjVajlP") // 1.7.2
    modImplementation("maven.modrinth:tfmg-community-edition:o8aSx7yp") // 1.3.3a community
    modRuntimeOnly("maven.modrinth:power-grid:jCkPHjmP")
    modRuntimeOnly("curse.maven:architectury-api-419699:8492726") // for power grid
    modRuntimeOnly("maven.modrinth:create-electro-energetics:BY2BpwBL") // 1.1.5
    modRuntimeOnly("maven.modrinth:create-aeronautics-gadgets-and-gizmos:w3qG0M47") // 2.2.4
    modRuntimeOnly("maven.modrinth:sable:vmXpTRHT")
    modRuntimeOnly("maven.modrinth:create-aeronautics:demX2roU") // 1.3.3
    modRuntimeOnly("curse.maven:immersive-portals-aeronautics-1735987:10502738")
    modRuntimeOnly("maven.modrinth:veil:3EpovVRv")
    modRuntimeOnly("net.mehvahdjukaar:veil_bonk-neoforge:1.21.1-0.3.2") { isTransitive = false }
    modRuntimeOnly("maven.modrinth:suit-yourself:aH8BZhDd") // 0.2.0
    modRuntimeOnly("maven.modrinth:pym:EIED8zlc")
    modRuntimeOnly("maven.modrinth:creature-feature:WSnoKdtT") // 1.3.0
    modRuntimeOnly("maven.modrinth:blueprint:4uSapKaS") // 8.2.2
    modRuntimeOnly("maven.modrinth:entityculling:pp9lpd91") // 1.12.3
    modImplementation("maven.modrinth:the-beyond:95uJ5nid")
    modRuntimeOnly("curse.maven:nirvana-1278909:8164363")

    modRuntimeOnly("maven.modrinth:irons-artifice:ulTMIOdu")
    modRuntimeOnly("maven.modrinth:irons-spells-n-spellbooks:Gzh2DpBL")
    modRuntimeOnly("maven.modrinth:irons-lib:26w23ufT")
    modRuntimeOnly("maven.modrinth:create-teleporters:TuG81a9A") // 3.0.2
    modRuntimeOnly("maven.modrinth:createvoidway:OOJGfTtO") // 0.2.2
    modRuntimeOnly("maven.modrinth:geckolib:Grwn5rUB")
    modRuntimeOnly("maven.modrinth:curios:yohfFbgD")
    modRuntimeOnly("maven.modrinth:playeranimator:HJZB6bmA")

    modRuntimeOnly("maven.modrinth:simple-radio:L8SiUelt")
    modRuntimeOnly("maven.modrinth:phonos-reforged:WJY9eL3g") // 1.0.8
    modRuntimeOnly("maven.modrinth:forgified-fabric-api:C4eskNuR") // for phonos
    modRuntimeOnly("maven.modrinth:simple-voice-chat:1xbK8gcD")
    modRuntimeOnly("maven.modrinth:lexiconfig:gwSEA3qm")
    modRuntimeOnly("curse.maven:vista-head-1704103:8929133") // 1.0.1

    api("dev.ryanhcode.sable-companion:sable-companion-common-1.21.1:[${sable_companion_version},)")
    jarJar("dev.ryanhcode.sable-companion:sable-companion-common-1.21.1:[${sable_companion_version},)")

}
