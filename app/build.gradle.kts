plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}
android {
    namespace = "jp.kobun"
    compileSdk = 34
    defaultConfig {
        applicationId = "jp.kobun"
        minSdk = 26
        targetSdk = 34
        versionCode = 4
        versionName = "1.3"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { compose = true }
}
dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.2")
    testImplementation("junit:junit:4.13.2")
}

// 日本語のフォルダ名だと Windows で単体テストが動かないため、テスト時は英字のビルド先を指定する
// 例: gradlew testDebugUnitTest -PoutDir=C:/tmp/kobun-build
(findProperty("outDir") as String?)?.let { layout.buildDirectory.set(file(it)) }

// 単語データだけを変えたときも、単体テストをやり直す
tasks.withType<Test>().configureEach { inputs.dir("src/main/assets") }
