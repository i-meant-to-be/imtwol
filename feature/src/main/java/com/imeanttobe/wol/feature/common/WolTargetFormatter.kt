package com.imeanttobe.wol.feature.common

import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.WolTarget

object WolTargetFormatter {
    const val BROADCAST_DISPLAY_LABEL = "브로드캐스트"

    fun formatHost(host: TargetHost): String = when (host) {
        TargetHost.Broadcast -> BROADCAST_DISPLAY_LABEL
        is TargetHost.Ipv4 -> host.address
        is TargetHost.Domain -> host.hostname
    }

    fun formatHostWithPort(host: TargetHost, port: Int): String =
        "${formatHost(host)}:$port"

    fun formatSummary(target: WolTarget): String =
        "${target.macAddress} · ${formatHostWithPort(target.host, target.port)}"

    fun formatHostInput(host: TargetHost): String = when (host) {
        TargetHost.Broadcast -> ""
        is TargetHost.Ipv4 -> host.address
        is TargetHost.Domain -> host.hostname
    }
}
