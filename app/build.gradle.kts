import com.imeanttobe.wol.config.BuildConfig

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt.android)
    alias(libs.plugins.detekt)
}

val releaseAdMobAppId =
    providers
        .gradleProperty(
            "ADMOB_APP_ID",
        ).orElse(providers.environmentVariable("ADMOB_APP_ID"))
        .orElse("")
val releaseAdMobBannerId =
    providers
        .gradleProperty(
            "ADMOB_BANNER_AD_UNIT_ID",
        ).orElse(providers.environmentVariable("ADMOB_BANNER_AD_UNIT_ID"))
        .orElse("")
val validateReleaseAdMobIds =
    tasks.register<ValidateReleaseAdMobIds>("validateReleaseAdMobIds") {
        appId.set(releaseAdMobAppId)
        bannerId.set(releaseAdMobBannerId)
    }

tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    dependsOn(validateReleaseAdMobIds)
}

android {
    namespace = "com.imeanttobe.wol"
    compileSdk {
        version =
            release(BuildConfig.ANDROID_COMPILE_SDK) {
                minorApiLevel = BuildConfig.ANDROID_COMPILE_SDK_MINOR
            }
    }

    defaultConfig {
        applicationId = BuildConfig.APPLICATION_ID
        minSdk = BuildConfig.ANDROID_MIN_SDK
        targetSdk = BuildConfig.ANDROID_TARGET_SDK
        versionCode = BuildConfig.APPLICATION_VERSION_CODE
        versionName = BuildConfig.APPLICATION_VERSION_NAME

        testInstrumentationRunner = "com.imeanttobe.wol.AdMobDisabledTestRunner"
    }

    buildTypes {
        debug {
            manifestPlaceholders["admobAppId"] = "ca-app-pub-3940256099942544~3347511713"
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"ca-app-pub-3940256099942544/9214589741\"")
        }
        release {
            manifestPlaceholders["admobAppId"] = releaseAdMobAppId.get()
            val bannerId = releaseAdMobBannerId.get().takeIf(ValidateReleaseAdMobIds.bannerIdPattern::matches).orEmpty()
            buildConfigField("String", "ADMOB_BANNER_AD_UNIT_ID", "\"${bannerId}\"")
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = BuildConfig.JAVA_VERSION
        targetCompatibility = BuildConfig.JAVA_VERSION
    }
    androidResources {
        localeFilters += setOf("en", "ko")
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        lintConfig = rootProject.file("lint.xml")
        abortOnError = true
        enable += "ComposeM2Api"
    }
}

dependencies {
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":feature"))
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.google.play.services.ads)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.hilt.android)
    implementation(libs.kotlinx.serialization.core)
    ksp(libs.hilt.compiler)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
    lintChecks(libs.slack.compose.lint.checks)
}

detekt {
    buildUponDefaultConfig.set(true)
    config.setFrom(rootProject.layout.projectDirectory.file("detekt.yml"))
    basePath.set(rootProject.layout.projectDirectory)
}

tasks.withType<dev.detekt.gradle.Detekt>().configureEach {
    reports {
        html.required.set(true)
        sarif.required.set(true)
        checkstyle.required.set(false)
        markdown.required.set(false)
    }
}

@org.gradle.work.DisableCachingByDefault(because = "Validates release inputs without writing files")
abstract class ValidateReleaseAdMobIds : DefaultTask() {
    @get:Input
    abstract val appId: Property<String>

    @get:Input
    abstract val bannerId: Property<String>

    @TaskAction
    fun validate() {
        check(appIdPattern.matches(appId.get())) {
            "릴리스 빌드에 유효한 ADMOB_APP_ID가 필요합니다."
        }
        check(bannerIdPattern.matches(bannerId.get())) {
            "릴리스 빌드에 유효한 ADMOB_BANNER_AD_UNIT_ID가 필요합니다."
        }
    }

    companion object {
        private val appIdPattern = Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")
        val bannerIdPattern = Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")
    }
}
