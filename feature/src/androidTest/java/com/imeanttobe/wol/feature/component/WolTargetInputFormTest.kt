package com.imeanttobe.wol.feature.component

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.imeanttobe.wol.feature.theme.ImtwolTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WolTargetInputFormTest {
    @get:Rule
    val compose = createComposeRule()

    private val mac = mutableStateOf("")
    private val host = mutableStateOf("")
    private val port = mutableStateOf("")
    private val alias = mutableStateOf("")

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun formatsMacTypingBackspaceAndPastedText() {
        showForm()
        val field = compose.onAllNodes(hasSetTextAction())[0]
        field.performClick().performTextInput("E")
        field.performTextInput("8")
        compose.runOnIdle { assertEquals("E8-", mac.value) }
        field.performTextInput("3")
        field.performKeyInput { pressKey(Key.Backspace) }
        compose.runOnIdle { assertEquals("E8", mac.value) }

        field.performTextReplacement("E8:3A:BC:12:34:56")
        compose.runOnIdle { assertEquals("E8-3A-BC-12-34-56", mac.value) }
        field.performTextInput("7")
        compose.runOnIdle { assertEquals("E8-3A-BC-12-34-56", mac.value) }
    }

    @Test
    fun appliesPortAndAliasLimitsAndAcceptsLongDomain() {
        showForm()
        val fields = compose.onAllNodes(hasSetTextAction())
        val domain = "my-desktop.example.com"
        val aliasAtLimit = "A가😀".repeat(10)
        fields[1].performTextInput(domain)
        fields[2].performTextInput("65535")
        fields[2].performTextInput("9")
        fields[3].performTextInput(aliasAtLimit)
        fields[3].performTextInput("a")
        compose.runOnIdle {
            assertEquals(domain, host.value)
            assertEquals("65535", port.value)
            assertEquals(aliasAtLimit, alias.value)
        }
    }

    @Test
    fun displaysSavedMacWithDashesAndPreservesExistingLongAlias() {
        mac.value = "E8:3A:BC:12:34:56"
        alias.value = "가".repeat(32)
        showForm()

        val fields = compose.onAllNodes(hasSetTextAction())
        fields[0].assertTextContains("E8-3A-BC-12-34-56")
        fields[3].assertTextContains("가".repeat(32))
        fields[3].performTextReplacement("가".repeat(31))
        compose.runOnIdle {
            assertEquals("E8:3A:BC:12:34:56", mac.value)
            assertEquals("가".repeat(31), alias.value)
        }
    }

    private fun showForm() {
        compose.setContent {
            ImtwolTheme {
                WolTargetInputForm(
                    macInput = mac.value,
                    onMacChange = { mac.value = it },
                    hostInput = host.value,
                    onHostChange = { host.value = it },
                    portInput = port.value,
                    onPortChange = { port.value = it },
                    aliasInput = alias.value,
                    onAliasChange = { alias.value = it },
                )
            }
        }
    }
}
