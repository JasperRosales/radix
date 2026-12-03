import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.1.0"
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.0"
    id("org.jetbrains.compose") version "1.7.3"
}

group = "com.radix"
// CI passes -PappVersion=1.0.<run_number>; an MSI version must be MAJOR.MINOR.BUILD
val appVersion: String = (findProperty("appVersion") as String?) ?: "1.0.0"
version = appVersion

kotlin { jvmToolchain(17) }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.xerial:sqlite-jdbc:3.47.1.0")
    implementation("org.mindrot:jbcrypt:0.4")
    implementation("org.apache.pdfbox:pdfbox:3.0.3")
    implementation("org.slf4j:slf4j-nop:2.0.16")
    testImplementation(kotlin("test"))
}

tasks.test { useJUnitPlatform() }

compose.desktop {
    application {
        mainClass = "com.radix.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Radix"
            packageVersion = appVersion
            description = "Radix: prepare Philippine government requirements in the right order"
            vendor = "Radix"
            modules("java.instrument", "java.sql", "java.naming", "java.management", "jdk.unsupported")
            windows {
                iconFile.set(project.file("packaging/radix.ico"))
                menuGroup = "Radix"
                shortcut = true
                menu = true
                dirChooser = true
                perUserInstall = true
                // Kept from Requirement Tree so the Radix MSI upgrades (replaces) an installed Requirement Tree.
                upgradeUuid = "8f3d2a61-4c7b-4e0a-9d51-6b2f0c1e7a93"
            }
            linux { iconFile.set(project.file("src/main/resources/radix.png")) }
        }
    }
}

// Dev-only source set: headless screenshots, icon generation and demo data
sourceSets {
    create("preview") {
        compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
        runtimeClasspath += output + compileClasspath + sourceSets.main.get().runtimeClasspath
    }
}

// ./gradlew preview [-Pshots=login,home] renders screens to build/shots against a throwaway database
tasks.register<JavaExec>("preview") {
    group = "dev"
    classpath = sourceSets["preview"].runtimeClasspath
    mainClass.set("com.radix.PreviewKt")
    args((project.findProperty("shots") as String?)?.split(",") ?: emptyList<String>())
    environment("RADIX_HOME", layout.buildDirectory.dir("preview-home").get().asFile.path)
    jvmArgs("-Djava.awt.headless=true")
}

// ./gradlew icons regenerates the app icon files from LogoGeometry
tasks.register<JavaExec>("icons") {
    group = "dev"
    classpath = sourceSets["preview"].runtimeClasspath
    mainClass.set("com.radix.IconGenKt")
    workingDir = projectDir
    jvmArgs("-Djava.awt.headless=true")
}

// ./gradlew demoData adds sample applicants and folders to your local database (for demos)
tasks.register<JavaExec>("demoData") {
    group = "dev"
    classpath = sourceSets["preview"].runtimeClasspath
    mainClass.set("com.radix.DemoDataKt")
}
