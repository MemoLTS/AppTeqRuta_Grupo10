import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

// Conexión REST: se configura sin tocar el código, en gradle.properties o con -P en la línea de comandos:
//   teqruta.usuariosUrl  microservicio usuarios-vehiculos (por defecto 10.0.2.2:8081, el PC visto desde el emulador)
//   teqruta.trasladosUrl microservicio traslados-catalogos (por defecto 10.0.2.2:8082)
//   teqruta.apiToken     token Bearer que aceptan los microservicios; vacío = sin Authorization
val usuariosUrl = (project.findProperty("teqruta.usuariosUrl") as String?) ?: "http://10.0.2.2:8081/api/v1/"
val trasladosUrl = (project.findProperty("teqruta.trasladosUrl") as String?) ?: "http://10.0.2.2:8082/api/v1/"
val apiToken = (project.findProperty("teqruta.apiToken") as String?) ?: ""

// Firma de la APK de release: los datos del .jks se leen de keystore.properties (que NO se sube a GitHub).
// Ver keystore.properties.example y docs/GUIA_APK_FIRMADA.md.
val keystoreProps = Properties().apply {
    val archivo = rootProject.file("keystore.properties")
    if (archivo.exists()) archivo.inputStream().use { load(it) }
}

// Room escribe el esquema SQL de la base (tablas, índices, claves foráneas) como JSON en app/schemas/ en cada compilación
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

android {
    namespace = "com.example.teqruta"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.teqruta"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        buildConfigField("String", "API_USUARIOS_URL", "\"$usuariosUrl\"")
        buildConfigField("String", "API_TRASLADOS_URL", "\"$trasladosUrl\"")
        buildConfigField("String", "API_TOKEN", "\"$apiToken\"")
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            // Solo firma si existe keystore.properties; sin él, assembleRelease genera una APK sin firmar
            if (keystoreProps.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // Datos de cobertura para el informe de JaCoCo
            enableUnitTestCoverage = true
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material3.window.size)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.kotlinx.coroutines.android)
    // Cliente REST: Retrofit + OkHttp (el JSON se lee con org.json, sin conversor extra)
    // Persistencia local: Room sobre SQLite (el compilador de Room corre con KSP)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    testImplementation(libs.junit)
    // Dobles de prueba (mocks) para los ViewModel y repositorios
    testImplementation(libs.mockk)
    // runTest y Dispatchers.setMain para probar los ViewModel (usan viewModelScope) en la JVM
    testImplementation(libs.kotlinx.coroutines.test)
    // org.json real para las pruebas en la JVM (el de android.jar no hace nada en tests locales)
    testImplementation(libs.org.json)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    // Pruebas instrumentadas (en emulador o dispositivo): ./gradlew connectedDebugAndroidTest
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.room.runtime)
    androidTestImplementation(libs.androidx.test.ext.junit)
    debugImplementation(libs.androidx.ui.tooling)
}

// Informe de cobertura de las pruebas unitarias: ./gradlew jacocoReport
// (queda en app/build/reports/jacoco/jacocoReport/html/index.html). Se excluye lo que no es lógica:
// pantallas Compose, navegación, tema y clases generadas.
tasks.register<JacocoReport>("jacocoReport") {
    dependsOn("testDebugUnitTest")
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
    val excluidos = listOf(
        "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
        "**/ui/**", "**/navigation/**", "**/MainActivity*", "**/TeqRutaApp*", "**/*ComposableSingletons*"
    )
    classDirectories.setFrom(
        fileTree("${layout.buildDirectory.get()}/tmp/kotlin-classes/debug") { exclude(excluidos) }
    )
    sourceDirectories.setFrom("src/main/java")
    executionData.setFrom(fileTree(layout.buildDirectory) { include("jacoco/testDebugUnitTest.exec", "outputs/unit_test_code_coverage/debugUnitTest/*.exec") })
}

tasks.withType<Test> {
    jvmArgs("--add-modules=jdk.httpserver")
}
