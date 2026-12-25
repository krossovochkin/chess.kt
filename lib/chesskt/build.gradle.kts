import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.androidLibrary)
    alias(libs.plugins.mavenPublish)
    alias(libs.plugins.kover)
}

group = "com.krossovochkin.chesskt"
// set from the release tag by the publish workflow
version = providers.gradleProperty("releaseVersion").getOrElse("0.0.0-SNAPSHOT")

kotlin {
    android {
        compileSdk = libs.versions.android.compileSdk.get().toInt()
        kotlin {
            jvmToolchain(21)
        }
        namespace = "com.krossovochkin.chesskt"
        withHostTest {}
    }

    jvm()

    listOf(
        iosX64(),
        iosArm64(),
        iosSimulatorArm64()
    ).forEach { iosTarget ->
        iosTarget.binaries.framework {
            baseName = "chesskt"
            isStatic = true
        }
    }

    js(IR) {
        nodejs {
            testTask {
                useMocha {
                    timeout = "60s"
                }
            }
        }
    }

    wasmJs {
        nodejs {
            testTask {
                useMocha {
                    timeout = "60s"
                }
            }
        }
    }

    sourceSets {
        val commonMain by getting
        val commonTest by getting {
            dependencies {
                implementation(kotlin("test-common"))
                implementation(kotlin("test-annotations-common"))
            }
        }
        val androidMain by getting
        val androidHostTest by getting {
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.junit)
            }
        }
        val jvmMain by getting
        val jvmTest by getting {
            dependencies {
                implementation(kotlin("test-junit"))
                implementation(libs.junit)
            }
        }
        val wasmJsMain by getting
        val wasmJsTest by getting {
            dependencies {
                implementation(kotlin("test-common"))
                implementation(kotlin("test-annotations-common"))
            }
        }
    }
}

tasks.withType<AbstractTestTask>().configureEach {
    testLogging {
        events("failed")
        exceptionFormat = TestExceptionFormat.FULL
        showCauses = true
    }
}

mavenPublishing {
    publishToMavenCentral()
    signAllPublications()

    coordinates(group.toString(), "chesskt", version.toString())

    pom {
        name.set("chesskt")
        description.set("Kotlin multiplatform chess backend")
        inceptionYear.set("2022")
        url.set("https://github.com/krossovochkin/chess.kt")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("http://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("krossovochkin")
                name.set("Vasya Drobushkov")
                url.set("https://github.com/krossvochkin/")
            }
        }
        scm {
            url.set("https://github.com/krossovochkin/chess.kt/")
            connection.set("scm:git:git://github.com/krossovochkin/chess.kt.git")
            developerConnection.set("scm:git:ssh://git@github.com/krossovochkin/chess.kt.git")
        }
    }
}
