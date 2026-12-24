plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    `maven-publish`
}

group = "io.github.waadarsh"
version = "0.1.0"

android {
    namespace = "io.github.waadarsh.expressivecharts"
    compileSdk { version = release(37) { minorApiLevel = 1 } }
    defaultConfig { minSdk = 24 }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    lint {
        warningsAsErrors = false
        abortOnError = true
    }
    publishing { singleVariant("release") { withSourcesJar() } }
}

kotlin { explicitApi() }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    testImplementation(libs.junit)
}

publishing {
    publications {
        register<MavenPublication>("release") {
            artifactId = "expressive-charts"
            pom {
                name = "Expressive Charts"
                description = "Material 3 Expressive charts for Jetpack Compose"
                url = "https://github.com/waadarsh/expressive-charts"
                licenses {
                    license {
                        name = "Apache-2.0"
                        url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                    }
                }
            }
            afterEvaluate { from(components["release"]) }
        }
    }
}
