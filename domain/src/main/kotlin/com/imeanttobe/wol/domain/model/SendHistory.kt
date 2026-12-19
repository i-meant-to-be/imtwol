package com.imeanttobe.wol.domain.model

data class SendHistory(
    val id: String,
    val target: WolTarget,
    val alias: String = "",
    val sentAtEpochMillis: Long,
) {
    val displayName: String
        get() = alias.ifBlank { target.macAddress }
}

data class DeletedHistory(
    val history: SendHistory,
)
