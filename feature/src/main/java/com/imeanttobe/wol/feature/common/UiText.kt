package com.imeanttobe.wol.feature.common

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource

sealed interface UiText {
    data class StringResource(
        @param:StringRes val resId: Int,
        val args: List<Any> = emptyList(),
    ) : UiText {
        constructor(
            @StringRes resId: Int,
            vararg args: Any,
        ) : this(resId, args.toList())
    }

    data class DynamicString(
        val value: String,
    ) : UiText
}

@Composable
@ReadOnlyComposable
fun UiText.asString(): String =
    when (this) {
        is UiText.DynamicString -> {
            value
        }

        is UiText.StringResource -> {
            if (args.isEmpty()) {
                stringResource(id = resId)
            } else {
                // Compose stringResource requires a vararg array for format arguments.
                @Suppress("SpreadOperator")
                stringResource(id = resId, *args.toTypedArray())
            }
        }
    }

fun UiText.asString(context: Context): String =
    when (this) {
        is UiText.DynamicString -> {
            value
        }

        is UiText.StringResource -> {
            if (args.isEmpty()) {
                context.getString(resId)
            } else {
                // Android Context.getString requires a vararg array for format arguments.
                @Suppress("SpreadOperator")
                context.getString(resId, *args.toTypedArray())
            }
        }
    }
