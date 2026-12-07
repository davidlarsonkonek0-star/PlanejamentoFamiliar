import com.android.build.api.variant.BuildConfigField
import java.security.cert.CertificateFactory
import java.util.Base64

plugins {
    alias(libs.plugins.ksp)
    alias(libs.plugins.android.application)
}

android {
    namespace = "br.com.luminous.wallet"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "br.com.luminous.wallet"
        minSdk = 24
        targetSdk = 37
        versionCode = 6
        versionName = "0.5-piloto"

        testInstrumentationRunner = "br.com.luminous.wallet.PilotoTestRunner"
    }

    flavorDimensions.add("environment")
    productFlavors {
        create("local") {
            dimension = "environment"
        }
        create("remoto") {
            dimension = "environment"
            applicationIdSuffix = ".homologacao"
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "src/main/keepRules/rules.keep"
            )
            optimization {
                enable = true
            }
        }
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    sourceSets {
        getByName("main") {
            java.directories.add("src/main/meu-codigo")
        }
        getByName("androidTest") {
            assets.directories.add("$projectDir/schemas")
        }
    }
}

androidComponents {
    onVariants { variant ->
        val campos = requireNotNull(variant.buildConfigFields)
        val homologacao = variant.buildType == "debug" && ("environment" to "remoto") in variant.productFlavors
        val url = if (homologacao) providers.gradleProperty("walletHomologacaoUrl").getOrElse("https://localhost:17443/") else ""
        require(!homologacao || ((url.startsWith("https://") || url.startsWith("http://10.0.2.2:") || url.startsWith("http://localhost:")) && url.none { it == '"' || it == '\\' || it.isWhitespace() })) {
            "Configure walletHomologacaoUrl com uma URL HTTPS (ou http://10.0.2.2:8080/ para a API local)."
        }
        val certificado = (if (homologacao) providers.environmentVariable("WALLET_HOMOLOGACAO_CA").orNull else null)?.let { caminho ->
            val bytes = providers.fileContents(layout.projectDirectory.file(caminho)).asBytes.get()
            val x509 = CertificateFactory.getInstance("X.509").generateCertificate(bytes.inputStream())
            Base64.getEncoder().encodeToString(x509.encoded)
        }.orEmpty()
        campos.put("HOMOLOGACAO_URL", BuildConfigField("String", "\"$url\"", null))
        campos.put("HOMOLOGACAO_CERTIFICADO", BuildConfigField("String", "\"$certificado\"", null))
    }
}

val leitorQr = dependencies.create(libs.zxing.embedded.get())
configurations.configureEach {
    if (name == "remotoDebugImplementation") dependencies.add(leitorQr)
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.biometric)
    implementation("androidx.exifinterface:exifinterface:1.4.2")
    implementation(libs.androidx.constraintlayout)

    // Architecture Components & Lifecycle
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.savedstate)

    // Room Database
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // WorkManager & Background Tasks
    implementation(libs.androidx.work.runtime.ktx)

    // JSON & Serialization
    implementation(libs.gson)

    // Core Library Desugaring (java.time support for minSdk 24)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // Testing
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}
