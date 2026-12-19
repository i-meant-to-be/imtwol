package com.imeanttobe.wol.domain.usecase

import com.imeanttobe.wol.domain.model.Favorite
import com.imeanttobe.wol.domain.model.StorageMode
import com.imeanttobe.wol.domain.model.StorageWriteError
import com.imeanttobe.wol.domain.model.StorageWriteResult
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolSendFailureReason
import com.imeanttobe.wol.domain.model.WolSendResult
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import com.imeanttobe.wol.domain.repository.WolPacketRepository
import com.imeanttobe.wol.domain.repository.WolStorageRepository
import com.imeanttobe.wol.domain.validator.WolTargetValidator
import java.util.UUID
import javax.inject.Inject

sealed interface SendWakeOnLanResult {
    data class ValidationFailed(
        val errors: WolInputErrors,
    ) : SendWakeOnLanResult

    data class SendFailed(
        val reason: WolSendFailureReason,
    ) : SendWakeOnLanResult

    data class Sent(
        val target: WolTarget,
        val savedFavorite: Favorite? = null,
        val favoriteSaveError: StorageWriteError? = null,
        val historySaveError: StorageWriteError? = null,
        val skippedPersistenceInTemporaryMode: Boolean = false,
    ) : SendWakeOnLanResult
}

class SendWakeOnLanUseCase internal constructor(
    private val packetRepository: WolPacketRepository,
    private val storageRepository: WolStorageRepository,
    private val validator: WolTargetValidator,
    private val nowEpochMillis: () -> Long,
    private val generateId: () -> String,
) {
    @Inject
    constructor(
        packetRepository: WolPacketRepository,
        storageRepository: WolStorageRepository,
        validator: WolTargetValidator,
    ) : this(
        packetRepository = packetRepository,
        storageRepository = storageRepository,
        validator = validator,
        nowEpochMillis = System::currentTimeMillis,
        generateId = { UUID.randomUUID().toString() },
    )

    suspend operator fun invoke(
        input: WolTargetInput,
        saveToFavorite: Boolean = false,
    ): SendWakeOnLanResult =
        when (val validation = validator.validate(input)) {
            is WolValidationResult.Invalid -> {
                SendWakeOnLanResult.ValidationFailed(validation.errors)
            }

            is WolValidationResult.Valid -> {
                sendAndRecord(
                    target = validation.input.target,
                    alias = validation.input.alias,
                    saveToFavorite = saveToFavorite,
                )
            }
        }

    suspend operator fun invoke(
        target: WolTarget,
        alias: String = "",
    ): SendWakeOnLanResult =
        sendAndRecord(
            target = target,
            alias = validator.normalizeAlias(alias),
            saveToFavorite = false,
        )

    private suspend fun sendAndRecord(
        target: WolTarget,
        alias: String,
        saveToFavorite: Boolean,
    ): SendWakeOnLanResult {
        when (val sendResult = packetRepository.sendMagicPacket(target)) {
            is WolSendResult.Failure -> return SendWakeOnLanResult.SendFailed(sendResult.reason)
            WolSendResult.Success -> Unit
        }

        if (storageRepository.storageMode.value == StorageMode.TEMPORARY) {
            return SendWakeOnLanResult.Sent(
                target = target,
                skippedPersistenceInTemporaryMode = true,
            )
        }

        val writeResult =
            storageRepository.updateSnapshot { current ->
                AppSnapshotMutations.recordSendSuccess(
                    current = current,
                    target = target,
                    alias = alias,
                    saveToFavorite = saveToFavorite,
                    context =
                        SnapshotMutationContext(
                            nowEpochMillis = nowEpochMillis(),
                            generateId = generateId,
                        ),
                )
            }

        return when (writeResult) {
            is StorageWriteResult.Success -> {
                SendWakeOnLanResult.Sent(
                    target = target,
                    savedFavorite = writeResult.value.savedFavorite,
                    favoriteSaveError = writeResult.value.favoriteSaveError,
                )
            }

            is StorageWriteResult.Failure -> {
                if (writeResult.error == StorageWriteError.BlockedInTemporaryMode) {
                    SendWakeOnLanResult.Sent(
                        target = target,
                        skippedPersistenceInTemporaryMode = true,
                    )
                } else {
                    SendWakeOnLanResult.Sent(
                        target = target,
                        historySaveError = writeResult.error,
                    )
                }
            }
        }
    }
}
