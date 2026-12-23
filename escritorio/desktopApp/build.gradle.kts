plugins { kotlin("jvm"); kotlin("plugin.compose"); id("org.jetbrains.compose") }
kotlin { jvmToolchain(21) }
repositories { google(); mavenCentral() }
dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")
    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.2.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
    implementation("org.json:json:20250107")
    implementation("uk.co.caprica:vlcj:4.8.3")
}
compose.desktop {
    application {
        mainClass = "com.nuevaiptv.app.MainKt"
        nativeDistributions {
            targetFormats(org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg)
            packageName = "EP"; packageVersion = "1.0.0"
            includeAllModules = true
            macOS { iconFile.set(project.file("packaging/EP.icns")); bundleID = "com.nuevaiptv.ep.desktop" }
        }
    }
}

// Dirección del servicio integrada al compilar: ./gradlew run -PnovaServerUrl=https://host:puerto  (no se guarda en archivos del proyecto)
val epServer = (project.findProperty("novaServerUrl") as String?) ?: ""
val genDir = layout.buildDirectory.dir("generated/ep")
val genConfig = tasks.register("genEpConfig") {
    val out = genDir.map { it.file("ep-config.properties") }
    inputs.property("server", epServer)
    outputs.file(out)
    doLast { out.get().asFile.parentFile.mkdirs(); out.get().asFile.writeText("server=$epServer\n") }
}
sourceSets["main"].resources.srcDir(genDir)
tasks.named("processResources") { dependsOn(genConfig) }
