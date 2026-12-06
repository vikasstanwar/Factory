plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.sqldelight)
}

kotlin {
    androidTarget()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.sqldelight.runtime)
        }
        androidMain.dependencies {
            implementation(libs.sqldelight.android.driver)
            implementation(libs.postgres.jdbc)
        }
        iosMain.dependencies {
            implementation(libs.sqldelight.native.driver)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

android {
    namespace = "factory.ops.shared"
    compileSdk = libs.versions.android.compileSdk.get().toInt()
    buildFeatures {
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    defaultConfig {
        minSdk = libs.versions.android.minSdk.get().toInt()
        val env = rootProject.file(".env").takeIf { it.exists() }?.readLines().orEmpty()
            .mapNotNull { line ->
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) null
                else trimmed.substringBefore("=") to trimmed.substringAfter("=")
            }
            .toMap()
        fun required(key: String) = env[key] ?: error("$key is missing from .env")
        fun quoted(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
        val jdbcUrl = "jdbc:postgresql://${required("FACTORY_DB_HOST")}:${required("FACTORY_DB_PORT")}/${required("FACTORY_DB_NAME")}?sslmode=${required("FACTORY_DB_SSLMODE")}"
        buildConfigField("String", "FACTORY_DB_URL", quoted(jdbcUrl))
        buildConfigField("String", "FACTORY_DB_USER", quoted(required("FACTORY_DB_USER")))
        buildConfigField("String", "FACTORY_DB_PASSWORD", quoted(required("FACTORY_DB_PASSWORD")))
    }
}

sqldelight {
    databases {
        create("FactoryDatabase") {
            packageName.set("factory.ops.db")
        }
    }
}
