package com.imeanttobe.wol.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.feature.R

object WolTargetFormatter {
    fun formatHost(
        host: TargetHost,
        broadcastLabel: String,
    ): String =
        when (host) {
            TargetHost.Broadcast -> broadcastLabel
            is TargetHost.Ipv4 -> host.address
            is TargetHost.Domain -> host.hostname
        }

    @Composable
    @ReadOnlyComposable
    fun formatHost(host: TargetHost): String =
        formatHost(
            host = host,
            broadcastLabel = stringResource(R.string.target_host_broadcast),
        )

    fun formatHostWithPort(
        host: TargetHost,
        port: Int,
        broadcastLabel: String,
    ): String = "${formatHost(host, broadcastLabel)}:$port"

    @Composable
    @ReadOnlyComposable
    fun formatHostWithPort(
        host: TargetHost,
        port: Int,
    ): String =
        formatHostWithPort(
            host = host,
            port = port,
            broadcastLabel = stringResource(R.string.target_host_broadcast),
        )

    fun formatSummary(
        target: WolTarget,
        broadcastLabel: String,
    ): String = "${target.macAddress} · ${formatHostWithPort(target.host, target.port, broadcastLabel)}"

    @Composable
    @ReadOnlyComposable
    fun formatSummary(target: WolTarget): String =
        formatSummary(
            target = target,
            broadcastLabel = stringResource(R.string.target_host_broadcast),
        )

    fun formatHostInput(host: TargetHost): String =
        when (host) {
            TargetHost.Broadcast -> ""
            is TargetHost.Ipv4 -> host.address
            is TargetHost.Domain -> host.hostname
        }
}
