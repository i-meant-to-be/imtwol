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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WolTargetValidatorTest {
    private val validator = WolTargetValidator()

    @Test
    fun `validate normalizes colon mac address with mixed case to uppercase`() {
        val result = validateValid(macAddress = "aA:bB:cc:dd:EE:ff")

        assertEquals("AA:BB:CC:DD:EE:FF", result.target.macAddress)
    }

    @Test
    fun `validate normalizes hyphen mac address to colon uppercase`() {
        val result = validateValid(macAddress = "aa-bb-cc-dd-ee-ff")

        assertEquals("AA:BB:CC:DD:EE:FF", result.target.macAddress)
    }

    @Test
    fun `validate normalizes whitespace mac address with extra spaces and outer padding`() {
        val result = validateValid(macAddress = "  aa   bb\tcc  dd ee  ff  ")

        assertEquals("AA:BB:CC:DD:EE:FF", result.target.macAddress)
    }

    @Test
    fun `validate normalizes delimiter-less 12-hex mac address`() {
        val result = validateValid(macAddress = "aabbccddeeff")

        assertEquals("AA:BB:CC:DD:EE:FF", result.target.macAddress)
    }

    @Test
    fun `validate returns blank mac error for empty or whitespace mac address`() {
        listOf("", "   ", "\t\n ").forEach { blankMac ->
            val errors = validateInvalid(macAddress = blankMac)

            assertEquals(MacValidationError.BLANK, errors.macError)
            assertNull(errors.hostError)
            assertNull(errors.portError)
        }
    }

    @Test
    fun `validate returns invalid format mac error for malformed mac addresses`() {
        val malformedMacs =
            listOf(
                "aabbccddeef",
                "aabbccddeeff00",
                "gg:bb:cc:dd:ee:ff",
                "aa:bb-cc:dd:ee:ff",
                "a:abb:cc:dd:ee:ff",
                "aa:bb:cc:dd:ee",
                "aa:bb:cc:dd:ee:ff:00",
            )

        malformedMacs.forEach { invalidMac ->
            val errors = validateInvalid(macAddress = invalidMac)

            assertEquals("Expected INVALID_FORMAT for $invalidMac", MacValidationError.INVALID_FORMAT, errors.macError)
            assertNull(errors.hostError)
            assertNull(errors.portError)
        }
    }

    @Test
    fun `validate maps blank or whitespace host to broadcast`() {
        listOf("", "   ", "\t ").forEach { blankHost ->
            val result = validateValid(host = blankHost)

            assertEquals(TargetHost.Broadcast, result.target.host)
        }
    }

    @Test
    fun `validate accepts valid ipv4 hosts and trims surrounding whitespace`() {
        val validIpv4s = listOf("0.0.0.0", "192.168.0.10", "255.255.255.255", "  192.168.0.10  ")

        validIpv4s.forEach { rawHost ->
            val result = validateValid(host = rawHost)

            assertEquals(TargetHost.Ipv4(rawHost.trim()), result.target.host)
        }
    }

    @Test
    fun `validate rejects invalid ipv4 hosts`() {
        val invalidIpv4s =
            listOf(
                "256.0.0.1",
                "192.168.01.1",
                "192.168.1",
                "1.2.3.4.5",
                "999.999.999.999",
            )

        invalidIpv4s.forEach { invalidHost ->
            val errors = validateInvalid(host = invalidHost)

            assertNull(errors.macError)
            assertEquals(
                "Expected INVALID_FORMAT for $invalidHost",
                HostValidationError.INVALID_FORMAT,
                errors.hostError,
            )
            assertNull(errors.portError)
        }
    }

    @Test
    fun `validate accepts valid domain and hostname and normalizes to lowercase`() {
        val cases =
            listOf(
                "MyHome.DuckDNS.ORG" to "myhome.duckdns.org",
                "nas01" to "nas01",
                "my-pc.local" to "my-pc.local",
            )

        cases.forEach { (rawHost, expectedHost) ->
            val result = validateValid(host = rawHost)

            assertEquals(TargetHost.Domain(expectedHost), result.target.host)
        }
    }

    @Test
    fun `validate accepts domain at maximum 253 length and 63-char label`() {
        val maxLabel = "a".repeat(63)
        val maxDomain = "$maxLabel.${"b".repeat(63)}.${"c".repeat(63)}.${"d".repeat(61)}"
        assertEquals(253, maxDomain.length)

        val result = validateValid(host = maxDomain)

        assertEquals(TargetHost.Domain(maxDomain), result.target.host)
    }

    @Test
    fun `validate rejects invalid domain hosts`() {
        val tooLongHost = "${"a".repeat(63)}.${"b".repeat(63)}.${"c".repeat(63)}.${"d".repeat(62)}"
        assertEquals(254, tooLongHost.length)
        val tooLongLabel = "${"a".repeat(64)}.com"

        val invalidDomains =
            listOf(
                "-bad.com",
                "bad-.com",
                "a..b.com",
                ".example.com",
                "example.com.",
                "http://example.com",
                "12345",
                "host with space",
                tooLongHost,
                tooLongLabel,
            )

        invalidDomains.forEach { invalidHost ->
            val errors = validateInvalid(host = invalidHost)

            assertNull(errors.macError)
            assertEquals(
                "Expected INVALID_FORMAT for $invalidHost",
                HostValidationError.INVALID_FORMAT,
                errors.hostError,
            )
            assertNull(errors.portError)
        }
    }

    @Test
    fun `validate uses default port 9 when port is blank or whitespace`() {
        listOf("", "   ", "\t ").forEach { blankPort ->
            val result = validateValid(port = blankPort)

            assertEquals(WolTarget.DEFAULT_PORT, result.target.port)
        }
    }

    @Test
    fun `validate accepts boundary and trimmed valid ports`() {
        val cases =
            listOf(
                "1" to 1,
                "9" to 9,
                "65535" to 65535,
                " 7 " to 7,
            )

        cases.forEach { (rawPort, expectedPort) ->
            val result = validateValid(port = rawPort)

            assertEquals(expectedPort, result.target.port)
        }
    }

    @Test
    fun `validate rejects out of range ports`() {
        val outOfRangePorts = listOf("0", "65536", "-1", "999999999999999")

        outOfRangePorts.forEach { rawPort ->
            val errors = validateInvalid(port = rawPort)

            assertNull(errors.macError)
            assertNull(errors.hostError)
            assertEquals("Expected OUT_OF_RANGE for $rawPort", PortValidationError.OUT_OF_RANGE, errors.portError)
        }
    }

    @Test
    fun `validate rejects non-numeric ports`() {
        val nonNumericPorts = listOf("abc", "9a", "9.5", "+9")

        nonNumericPorts.forEach { rawPort ->
            val errors = validateInvalid(port = rawPort)

            assertNull(errors.macError)
            assertNull(errors.hostError)
            assertEquals("Expected NOT_A_NUMBER for $rawPort", PortValidationError.NOT_A_NUMBER, errors.portError)
        }
    }

    @Test
    fun `validate trims alias whitespace and preserves empty string`() {
        val trimmed = validateValid(alias = "  My Desktop PC  ")
        val empty = validateValid(alias = "   ")

        assertEquals("My Desktop PC", trimmed.alias)
        assertEquals("", empty.alias)
        assertEquals("", validator.normalizeAlias(""))
    }

    @Test
    fun `validate collects all field errors simultaneously`() {
        val errors =
            validateInvalid(
                macAddress = "invalid-mac",
                host = "http://invalid host",
                port = "70000",
            )

        assertTrue(errors.hasError)
        assertEquals(MacValidationError.INVALID_FORMAT, errors.macError)
        assertEquals(HostValidationError.INVALID_FORMAT, errors.hostError)
        assertEquals(PortValidationError.OUT_OF_RANGE, errors.portError)
    }

    private fun validateValid(
        macAddress: String = VALID_MAC,
        host: String = "",
        port: String = "",
        alias: String = "",
    ): ValidatedWolInput {
        val result =
            validator.validate(
                WolTargetInput(
                    macAddress = macAddress,
                    host = host,
                    port = port,
                    alias = alias,
                ),
            )
        assertTrue("Expected Valid result but got $result", result is WolValidationResult.Valid)
        return (result as WolValidationResult.Valid).input
    }

    private fun validateInvalid(
        macAddress: String = VALID_MAC,
        host: String = "",
        port: String = "",
        alias: String = "",
    ): WolInputErrors {
        val result =
            validator.validate(
                WolTargetInput(
                    macAddress = macAddress,
                    host = host,
                    port = port,
                    alias = alias,
                ),
            )
        assertTrue("Expected Invalid result but got $result", result is WolValidationResult.Invalid)
        return (result as WolValidationResult.Invalid).errors
    }

    private companion object {
        const val VALID_MAC = "AA:BB:CC:DD:EE:FF"
    }
}
