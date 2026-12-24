plugins {
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.maven.publish)
}

group = "io.github.waadarsh"
// The release workflow passes the tag's version.
version = providers.gradleProperty("VERSION_NAME").getOrElse("0.1.0")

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
}

kotlin { explicitApi() }

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.foundation)
    api(libs.compose.material3)
    testImplementation(libs.junit)
}

mavenPublishing {
    publishToMavenCentral(automaticRelease = true)
    // Signed only when a key is supplied, so publishToMavenLocal works for anyone.
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    coordinates(group.toString(), "expressive-charts", version.toString())
    pom {
        name = "Expressive Charts"
        description = "Material 3 Expressive charts for Jetpack Compose"
        inceptionYear = "2026"
        url = "https://github.com/waadarsh/expressive-charts"
        licenses {
            license {
                name = "Apache-2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "repo"
            }
        }
        developers {
            developer {
                id = "waadarsh"
                name = "waadarsh"
                email = "36239301+waadarsh@users.noreply.github.com"
                url = "https://github.com/waadarsh"
            }
        }
        scm {
            url = "https://github.com/waadarsh/expressive-charts"
            connection = "scm:git:https://github.com/waadarsh/expressive-charts.git"
            developerConnection = "scm:git:ssh://git@github.com/waadarsh/expressive-charts.git"
        }
    }
}
