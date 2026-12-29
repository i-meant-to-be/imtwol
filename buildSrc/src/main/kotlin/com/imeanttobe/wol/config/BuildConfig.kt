package com.imeanttobe.wol.config

import org.gradle.api.JavaVersion

/**
 * 저장소 전역 빌드 설정값의 단일 기준점.
 *
 * SDK, JVM 버전, 애플리케이션 식별자 및 배포 버전을 한 곳에서 관리하며
 * 각 모듈의 `build.gradle.kts`는 이 값을 참조하고 직접 복제하지 않음.
 */
object BuildConfig {
    /** Android 모듈이 사용하는 compile SDK 주 버전. */
    const val ANDROID_COMPILE_SDK = 37

    /** Android 모듈이 사용하는 compile SDK 마이너 API 레벨. */
    const val ANDROID_COMPILE_SDK_MINOR = 1

    /** 앱이 지원하는 최소 Android SDK 버전. */
    const val ANDROID_MIN_SDK = 30

    /** `:app`이 대상으로 하는 Android SDK 버전. */
    const val ANDROID_TARGET_SDK = 37

    /** 모든 모듈이 공유하는 JVM 버전. */
    const val JVM_VERSION = 11

    /** Java compile option에 사용하는 JVM 버전 표현. */
    val JAVA_VERSION: JavaVersion = JavaVersion.toVersion(JVM_VERSION)

    /** `:app`의 Google Play 애플리케이션 ID. */
    const val APPLICATION_ID = "com.imeanttobe.wol"

    /** `:app` 배포 산출물의 version code. Play 업로드마다 1씩 증가하며 재사용하지 않음. */
    const val APPLICATION_VERSION_CODE = 2

    /** `:app` 배포 산출물의 version name. */
    const val APPLICATION_VERSION_NAME = "1.0.0"
}
