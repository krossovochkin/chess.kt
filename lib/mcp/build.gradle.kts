plugins {
    alias(libs.plugins.kotlinJvm)
    application
}

version = providers.gradleProperty("releaseVersion").getOrElse("0.0.0-SNAPSHOT")

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":chesskt"))
    implementation(libs.mcp.server)
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.junit)
}

application {
    applicationName = "mcp"
    mainClass = "com.krossovochkin.chesskt.mcp.MainKt"
}

tasks.jar {
    manifest {
        attributes("Implementation-Version" to project.version)
    }
}
