import com.android.build.api.variant.BuildConfigField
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
val debugUmpForceEea =
    providers
        .gradleProperty("UMP_DEBUG_GEOGRAPHY_EEA")
        .map { it.trim().equals("true", ignoreCase = true) }
        .orElse(false)
val debugUmpTestDeviceHashedId =
    providers
        .gradleProperty("UMP_DEBUG_TEST_DEVICE_HASHED_ID")
        .map { it.trim().filter(Char::isLetterOrDigit) }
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
            buildConfigField("boolean", "UMP_DEBUG_FORCE_EEA", debugUmpForceEea.get().toString())
            buildConfigField("String", "UMP_DEBUG_TEST_DEVICE_HASHED_ID", "\"${debugUmpTestDeviceHashedId.get()}\"")
        }
        release {
            buildConfigField("boolean", "UMP_DEBUG_FORCE_EEA", "false")
            buildConfigField("String", "UMP_DEBUG_TEST_DEVICE_HASHED_ID", "\"\"")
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

androidComponents {
    onVariants(selector().withBuildType("release")) { variant ->
        variant.manifestPlaceholders.put(
            "admobAppId",
            releaseAdMobAppId.map { value ->
                value.takeIf(ValidateReleaseAdMobIds.appIdPattern::matches).orEmpty()
            },
        )
        variant.buildConfigFields?.put(
            "ADMOB_BANNER_AD_UNIT_ID",
            releaseAdMobBannerId.map { value ->
                val sanitized = value.takeIf(ValidateReleaseAdMobIds.bannerIdPattern::matches).orEmpty()
                BuildConfigField("String", "\"$sanitized\"", null)
            },
        )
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
    implementation(libs.google.user.messaging.platform)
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
        val currentAppId = appId.get()
        check(appIdPattern.matches(currentAppId) && !currentAppId.startsWith(TEST_PUBLISHER_PREFIX)) {
            "릴리스 빌드에 유효한 ADMOB_APP_ID가 필요합니다. Google 테스트 ID는 사용할 수 없습니다."
        }
        val currentBannerId = bannerId.get()
        check(bannerIdPattern.matches(currentBannerId) && !currentBannerId.startsWith(TEST_PUBLISHER_PREFIX)) {
            "릴리스 빌드에 유효한 ADMOB_BANNER_AD_UNIT_ID가 필요합니다. Google 테스트 ID는 사용할 수 없습니다."
        }
    }

    companion object {
        private const val TEST_PUBLISHER_PREFIX = "ca-app-pub-3940256099942544"
        val appIdPattern = Regex("ca-app-pub-[0-9]{16}~[0-9]{10}")
        val bannerIdPattern = Regex("ca-app-pub-[0-9]{16}/[0-9]{10}")
    }
}
