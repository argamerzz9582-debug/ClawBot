package com.ai.assistance.operit.terminal.setup

import com.rk.terminal.ui.screens.settings.WorkingMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Regression tests for the interrupted-dpkg install failure: a setup run that
 * was killed mid-install used to leave dpkg "interrupted", after which every
 * later apt command failed with exit code 100 before installing anything.
 */
class EnvironmentSetupRecoveryTest {
    private fun execute(script: String): Pair<Int, String> {
        val shell = if (File("/bin/dash").canExecute()) "/bin/dash" else "/bin/sh"
        val process = ProcessBuilder(shell, "-c", script).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().use { it.readText() }
        return process.waitFor() to output
    }

    @Test
    fun ubuntuInstallCommandsRecoverInterruptedDpkgBeforeAnyAptCommand() {
        val commands = EnvironmentSetupLogic.buildInstallCommands(
            selectedPackageIds = listOf("git"),
            repositorySetupCommand = "apt-get update",
            workingMode = WorkingMode.UBUNTU,
        )
        assertEquals(EnvironmentSetupLogic.UBUNTU_DPKG_RECOVERY_COMMAND, commands.first())
        assertTrue(commands[1].contains("apt-get update"))

        val withoutRepo = EnvironmentSetupLogic.buildInstallCommands(
            selectedPackageIds = listOf("git"),
            repositorySetupCommand = "",
            workingMode = WorkingMode.UBUNTU,
        )
        assertEquals(EnvironmentSetupLogic.UBUNTU_DPKG_RECOVERY_COMMAND, withoutRepo.first())
    }

    @Test
    fun alpineInstallCommandsNeverRunDpkgRecovery() {
        val commands = EnvironmentSetupLogic.buildInstallCommands(
            selectedPackageIds = listOf("git"),
            repositorySetupCommand = "apk update",
            workingMode = WorkingMode.ALPINE,
        )
        assertFalse(commands.any { it.contains("dpkg --configure") })
    }

    @Test
    fun recoveryCommandIsBestEffortAndAlwaysSucceeds() {
        // On hosts without dpkg (or without root) every step must degrade to
        // a no-op instead of blocking the real setup commands behind it.
        val (status, output) = execute(EnvironmentSetupLogic.UBUNTU_DPKG_RECOVERY_COMMAND)
        assertEquals(output, 0, status)
    }

    @Test
    fun annotatedExecutionKeepsExportsAndPrintsStepBanners() {
        val command = EnvironmentSetupLogic.buildAnnotatedInstallExecutionCommand(
            listOf(
                "export ANNOTATED_TEST_VALUE=\"space ' quote\"",
                "printf '%s' \"\$ANNOTATED_TEST_VALUE\"",
            ),
        )
        val (status, output) = execute(command)
        assertEquals(output, 0, status)
        assertTrue(output, output.contains("Step 1/2"))
        assertTrue(output, output.contains("Step 2/2"))
        assertTrue(output, output.contains("space ' quote"))
    }

    @Test
    fun annotatedExecutionStillAbortsAtTheFirstFailure() {
        val command = EnvironmentSetupLogic.buildAnnotatedInstallExecutionCommand(
            listOf("false", "printf 'BAD_ANNOTATED_SIDE_EFFECT'"),
        )
        val (status, output) = execute(command)
        assertEquals(output, 1, status)
        assertFalse(output, output.contains("BAD_ANNOTATED_SIDE_EFFECT"))
    }

    @Test
    fun ubuntuSetupScriptExplainsExit100AndVerifiesAptAndDns() {
        val script = EnvironmentSetupLogic.buildSetupScript(
            commands = listOf("true"),
            selectedPackageIds = listOf("git"),
            workingMode = WorkingMode.UBUNTU,
        )
        assertTrue(script, script.contains("interrupted package state"))
        assertTrue(script, script.contains("Checking APT package manager"))
        assertTrue(script, script.contains("Checking DNS resolver config"))
        // Step banners live in the annotated execution used by the repair
        // flow; the script path keeps the original single-shell contract.
        val annotated = EnvironmentSetupLogic.buildAnnotatedInstallExecutionCommand(listOf("true"))
        assertTrue(annotated, annotated.contains("Step %d/%d"))
    }

    @Test
    fun alpineSetupScriptSkipsUbuntuSpecificChecksAndHints() {
        val script = EnvironmentSetupLogic.buildSetupScript(
            commands = listOf("true"),
            selectedPackageIds = listOf("git"),
            workingMode = WorkingMode.ALPINE,
        )
        assertFalse(script, script.contains("Checking APT package manager"))
        assertFalse(script, script.contains("interrupted package state"))
    }
}
