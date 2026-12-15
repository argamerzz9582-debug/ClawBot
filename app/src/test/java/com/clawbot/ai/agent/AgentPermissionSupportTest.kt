package com.clawbot.ai.agent

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class AgentPermissionSupportTest {
    @Test
    fun `maps accessibility aliases to the stable authorization id`() {
        assertEquals(
            listOf("accessibility"),
            resolveAgentPermissionIds(
                listOf("\u65e0\u969c\u788d\u6743\u9650", "Android GUI \u65e0\u969c\u788d\u6743\u9650", "Accessibility")
            )
        )
    }

    @Test
    fun `maps the other shared permission aliases`() {
        assertEquals(
            listOf("overlay", "installed_apps", "shizuku", "public_storage"),
            resolveAgentPermissionIds(
                listOf(
                    "Overlay",
                    "Installed Apps Access",
                    "Shizuku Permission",
                    "Public Storage Access",
                )
            )
        )
    }

    @Test
    fun `localized automation permission labels preserve the missing permission scope`() {
        for (resourceDirectory in listOf("values", "values-en")) {
            val strings = DocumentBuilderFactory.newInstance()
                .newDocumentBuilder()
                .parse(File("src/main/res/$resourceDirectory/strings.xml"))
                .getElementsByTagName("string")
            val labels = (0 until strings.length).associate { index ->
                val element = strings.item(index)
                element.attributes.getNamedItem("name").nodeValue to element.textContent
            }
            val accessibility = labels.getValue("permission_accessibility")
            val overlay = labels.getValue("permission_overlay")

            assertEquals(
                "$resourceDirectory accessibility only",
                listOf("accessibility"),
                resolveAgentPermissionIds(listOf(accessibility)),
            )
            assertEquals(
                "$resourceDirectory overlay only",
                listOf("overlay"),
                resolveAgentPermissionIds(listOf(overlay)),
            )
            assertEquals(
                "$resourceDirectory both permissions",
                listOf("accessibility", "overlay"),
                resolveAgentPermissionIds(listOf(accessibility, overlay)),
            )
        }
    }
}
