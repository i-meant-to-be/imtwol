package com.imeanttobe.wol.feature.main

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.imeanttobe.wol.feature.R

enum class MainTab(
    @param:DrawableRes val iconResId: Int,
    @param:StringRes val labelResId: Int,
    @param:StringRes val titleResId: Int = labelResId,
) {
    CONNECT(
        iconResId = R.drawable.ic_bolt,
        labelResId = R.string.nav_connect,
        titleResId = R.string.connect_top_bar_title,
    ),
    HISTORY(
        iconResId = R.drawable.ic_history,
        labelResId = R.string.nav_history,
    ),
    SETTINGS(
        iconResId = R.drawable.ic_settings,
        labelResId = R.string.nav_settings,
    ),
}
