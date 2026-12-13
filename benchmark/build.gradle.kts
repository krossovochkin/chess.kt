plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.kotlinAllopen)
    alias(libs.plugins.kotlinxBenchmark)
}

// required by JMH: benchmark classes must be open
allOpen {
    annotation("org.openjdk.jmh.annotations.State")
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
    configurations {
        named("main") {
            // reports allocated bytes per operation (gc.alloc.rate.norm)
            advanced("jvmProfiler", "gc")
        }
    }
    targets {
        register("jvm")
        register("js")
    }
}
