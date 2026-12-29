package com.imeanttobe.wol

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner

class AdMobDisabledTestRunner : AndroidJUnitRunner() {
    override fun newApplication(
        cl: ClassLoader,
        className: String,
        context: Context,
    ): Application =
        super.newApplication(cl, className, context).also {
            (it as? ImtwolApplication)?.adsDisabledForInstrumentation = true
        }
}
