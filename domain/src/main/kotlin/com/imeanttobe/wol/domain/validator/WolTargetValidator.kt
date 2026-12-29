package com.imeanttobe.wol.domain.validator

import com.imeanttobe.wol.domain.model.HostValidationError
import com.imeanttobe.wol.domain.model.MacValidationError
import com.imeanttobe.wol.domain.model.PortValidationError
import com.imeanttobe.wol.domain.model.TargetHost
import com.imeanttobe.wol.domain.model.ValidatedWolInput
import com.imeanttobe.wol.domain.model.WolInputErrors
import com.imeanttobe.wol.domain.model.WolTarget
import com.imeanttobe.wol.domain.model.WolTargetInput
import com.imeanttobe.wol.domain.model.WolValidationResult
import java.util.Locale
import javax.inject.Inject

class WolTargetValidator
    @Inject
    constructor() {
        fun validate(input: WolTargetInput): WolValidationResult {
            val macResult = validateMac(input.macAddress)
            val hostResult = validateHost(input.host)
            val portResult = validatePort(input.port)

            val macError = (macResult as? MacResult.Invalid)?.error
            val hostError = (hostResult as? HostResult.Invalid)?.error
            val portError = (portResult as? PortResult.Invalid)?.error

            if (macError != null || hostError != null || portError != null) {
                return WolValidationResult.Invalid(
                    WolInputErrors(
                        macError = macError,
                        hostError = hostError,
                        portError = portError,
                    ),
                )
            }

            val target =
                WolTarget(
                    macAddress = (macResult as MacResult.Valid).value,
                    host = (hostResult as HostResult.Valid).value,
                    port = (portResult as PortResult.Valid).value,
                )

            return WolValidationResult.Valid(
                ValidatedWolInput(
                    target = target,
                    alias = normalizeAlias(input.alias),
                ),
            )
        }

        fun normalizeAlias(raw: String): String = raw.trim()

        fun normalizeImportedAlias(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.codePointCount(0, trimmed.length) <= WolTarget.MAX_ALIAS_LENGTH) {
                return trimmed
            }
            val endIndex = trimmed.offsetByCodePoints(0, WolTarget.MAX_ALIAS_LENGTH)
            return trimmed.substring(0, endIndex).trimEnd()
        }

        private fun validateMac(raw: String): MacResult {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return MacResult.Invalid(MacValidationError.BLANK)
            }

            val normalized =
                when {
                    MAC_COMPACT_REGEX.matches(trimmed) -> {
                        trimmed.uppercase(Locale.ROOT).chunked(2).joinToString(":")
                    }

                    MAC_COLON_REGEX.matches(trimmed) -> {
                        trimmed.uppercase(Locale.ROOT)
                    }

                    MAC_HYPHEN_REGEX.matches(trimmed) -> {
                        trimmed.replace('-', ':').uppercase(Locale.ROOT)
                    }

                    MAC_WHITESPACE_REGEX.matches(trimmed) -> {
                        trimmed.split(WHITESPACE_REGEX).joinToString(":") { it.uppercase(Locale.ROOT) }
                    }

                    else -> {
                        return MacResult.Invalid(MacValidationError.INVALID_FORMAT)
                    }
                }

            return MacResult.Valid(normalized)
        }

        private fun validateHost(raw: String): HostResult {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return HostResult.Valid(TargetHost.Broadcast)
            }

            if (trimmed.length > MAX_HOST_LENGTH || trimmed.any { !isAllowedHostChar(it) }) {
                return HostResult.Invalid(HostValidationError.INVALID_FORMAT)
            }

            val labels = trimmed.split('.')

            if (isNumericIpv4Candidate(labels)) {
                return if (isValidIpv4Labels(labels)) {
                    HostResult.Valid(TargetHost.Ipv4(trimmed))
                } else {
                    HostResult.Invalid(HostValidationError.INVALID_FORMAT)
                }
            }

            return if (isValidDomainLabels(labels)) {
                HostResult.Valid(TargetHost.Domain(trimmed.lowercase(Locale.ROOT)))
            } else {
                HostResult.Invalid(HostValidationError.INVALID_FORMAT)
            }
        }

        private fun isNumericIpv4Candidate(labels: List<String>): Boolean =
            labels.size == IPV4_OCTET_COUNT && labels.all { it.isNotEmpty() && it.all(::isAsciiDigit) }

        private fun isValidIpv4Labels(labels: List<String>): Boolean =
            labels.all { label ->
                val value = label.toIntOrNull()
                label.length in 1..MAX_IPV4_LABEL_LENGTH &&
                    (label.length == 1 || !label.startsWith('0')) &&
                    value != null &&
                    value in 0..MAX_IPV4_OCTET_VALUE
            }

        private fun isValidDomainLabels(labels: List<String>): Boolean =
            labels.all { label ->
                label.length in 1..MAX_LABEL_LENGTH &&
                    isAsciiAlphanumeric(label.first()) &&
                    isAsciiAlphanumeric(label.last())
            } && !labels.last().all(::isAsciiDigit)

        private fun validatePort(raw: String): PortResult {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) {
                return PortResult.Valid(WolTarget.DEFAULT_PORT)
            }

            if (!PORT_INTEGER_REGEX.matches(trimmed)) {
                return PortResult.Invalid(PortValidationError.NOT_A_NUMBER)
            }

            val port = trimmed.toIntOrNull()
            if (port == null || port !in WolTarget.MIN_PORT..WolTarget.MAX_PORT) {
                return PortResult.Invalid(PortValidationError.OUT_OF_RANGE)
            }

            return PortResult.Valid(port)
        }

        private fun isAllowedHostChar(ch: Char): Boolean = isAsciiAlphanumeric(ch) || ch == '-' || ch == '.'

        private fun isAsciiAlphanumeric(ch: Char): Boolean = isAsciiLetter(ch) || isAsciiDigit(ch)

        private fun isAsciiLetter(ch: Char): Boolean = ch in 'a'..'z' || ch in 'A'..'Z'

        private fun isAsciiDigit(ch: Char): Boolean = ch in '0'..'9'

        private sealed interface MacResult {
            data class Valid(
                val value: String,
            ) : MacResult

            data class Invalid(
                val error: MacValidationError,
            ) : MacResult
        }

        private sealed interface HostResult {
            data class Valid(
                val value: TargetHost,
            ) : HostResult

            data class Invalid(
                val error: HostValidationError,
            ) : HostResult
        }

        private sealed interface PortResult {
            data class Valid(
                val value: Int,
            ) : PortResult

            data class Invalid(
                val error: PortValidationError,
            ) : PortResult
        }

        private companion object {
            const val MAX_HOST_LENGTH = 253
            const val MAX_LABEL_LENGTH = 63
            const val IPV4_OCTET_COUNT = 4
            const val MAX_IPV4_LABEL_LENGTH = 3
            const val MAX_IPV4_OCTET_VALUE = 255

            val MAC_COMPACT_REGEX = Regex("^[0-9a-fA-F]{12}$")
            val MAC_COLON_REGEX =
                Regex(
                    "^([0-9a-fA-F]{2}):([0-9a-fA-F]{2}):([0-9a-fA-F]{2}):([0-9a-fA-F]{2}):([0-9a-fA-F]{2}):([0-9a-fA-F]{2})$",
                )
            val MAC_HYPHEN_REGEX =
                Regex(
                    "^([0-9a-fA-F]{2})-([0-9a-fA-F]{2})-([0-9a-fA-F]{2})-([0-9a-fA-F]{2})-([0-9a-fA-F]{2})-([0-9a-fA-F]{2})$",
                )
            val MAC_WHITESPACE_REGEX =
                Regex("^([0-9a-fA-F]{2})(?:\\s+([0-9a-fA-F]{2})){5}$")
            val WHITESPACE_REGEX = Regex("\\s+")
            val PORT_INTEGER_REGEX = Regex("^-?\\d+$")
        }
    }
