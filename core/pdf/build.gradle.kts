plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.android)
}

android {
    namespace = "org.openreader.core.pdf"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.pdfbox.android)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.junit)
}

val pdfBoxTestArtifact = configurations.detachedConfiguration(
    dependencies.create(libs.pdfbox.android.get())
)
val unpackPdfBoxTestAssets = tasks.register<Copy>("unpackPdfBoxTestAssets") {
    from({ pdfBoxTestArtifact.map { zipTree(it) } }) {
        include("assets/**")
        includeEmptyDirs = false
        eachFile { path = path.removePrefix("assets/") }
    }
    into(layout.buildDirectory.dir("pdfbox-test-assets"))
}

android.sourceSets.getByName("test").resources.srcDir(
    unpackPdfBoxTestAssets.map { it.destinationDir }
)
tasks.matching {
    it.name == "testDebugUnitTest" || it.name == "processDebugUnitTestJavaRes"
}.configureEach {
    dependsOn(unpackPdfBoxTestAssets)
}
