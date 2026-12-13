plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinxBenchmark)
}

kotlin {
    jvm()
    js {
        nodejs()
    }

    sourceSets {
        commonMain.dependencies {
            // substituted with the local library by includeBuild("lib")
            implementation("com.krossovochkin.chesskt:chesskt:0.1.1")
            implementation(libs.kotlinx.benchmark.runtime)
        }
    }
}

benchmark {
    targets {
        register("jvm")
        register("js")
    }
}
