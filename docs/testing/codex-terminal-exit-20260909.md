# Codex Android Terminal execution: acceptance failure

emulator-45562,Codex CLI 0.153.4 / Codex ACP 1.10.0,App APK `6731411b77c88286ee7d45985ae8f307802d67aaac2661497bdda08e33f20daa` The session permissions workspace-write.

Perform a one-time side-effects shell command via a real app and an existing local API request: output a unique STDOUT/STDERR tag, and exit 7. The request expressly prohibits retry or sandbox rerun. runId `1788953461021`.

There is only one real tool. `agent.terminal` / `commandExecution`,status failed,success false,rawOutput.exit_code for **182**,formatted_output for the empty. It does not achieve the expected exit code 7 with the tag output, **The acceptance of the terminal tool failed, the root cause has not yet been determined**. The Landlock error of DSH cannot be inferred from this, nor can it be impersed to be repaired with higher permissions.

The 13 steps of the original journey only verify the permissions menu back, model reply, official end_turn, subsequent general conversation, and restart history; these passages are not sufficient to prove that the order is executed. The original report was reserved as `conversation-only-result.json` and was not rewritten as a tool successfully.

Now extended with `assert-agent-turn-outcome.py`: The OOB_LIVE_CODEX_EXIT tag must check exactly one commandExecution, exit code 7, two actual output tags, and a non-zero exit display failure. For the same completed task only read re-exist, indeed failed; no request was re-resented. The observer unit test covers 182, the output is missing, the false mark is successful, the normal expected non-zero result and the repeat tool, and a total of 30 are now passed.

The resurrectment entrances `codex-real-terminal-exit.en.json` and `codex-terminal-exit.json` have been persisted; the corrected entrance fails when the real execution does not match. The result is in `artifacts/codex-terminal-exit-20260909/`. Subsequently, the official Codex process should be positioned to the environmental boundary of the command execution, retaining the original ACP life cycle and permission selection.

**To be verified by the real machine; this issue has not been fixed.**

## Follow-up: Detachment from the model and direct resuming of ACP

The currently installed Codex CLI `sandbox --help` requires the naming permission configuration. The original old sandbox_mode parameter probe returned 2 (parameters are incomplete) and returned 1 (missing permissions table) using the undefined workspace-write name; neither of them executes the command and cannot be used as a recommination of the original 182.

After checking [Official permissions file](https://learn.chatgpt.com/docs/permissions), use the built-in `:workspace` without modifying the user configuration:

```sh
python3 scripts/verify-codex-sandbox.py emulator-45562 docs/testing/artifacts/codex-terminal-exit-20260909/maintained-sandbox-probe.json
```

The probe actually fails to run, exits 1, and internally clearly distinguishes between the adb state and the guest status: the regular bash comparison of App UID 10174 has two tags, exit 7; the same bash exits 182 after `codex sandbox -P :workspace`, with no command output. Without a model request, without modification of the App permissions, the normal bash is only a comparison, not a sandbox fallback.

This proves that the original problem can be repeated without the model and ACP, and the positioning direction is the official Codex sandbox and Android/PRoot execution boundary. The /sdcard and /proc/self/fd warnings of PRoot also exist in the successful comparison, and these warnings alone cannot identify the root cause. The specific failed system call is still uncertain, and cannot claim that the backend that has been repaired or has proven to be equivalent to the DSH failed.

The maintenance probe is stored in the same artifacts directory with two early direct comparison results. The probe validation starts with the command result, and even if it passes in the future, it does not represent the isolation and complete UI acceptance.

## Follow-up: The original process exit state

Check the installation package codex-package.json, the target is aarch64-unknown-linux-musl, version 0.153.4, entry bin/codex. Compared with the official `rust-v0.153.4`'s [The Linux sandbox entrance](https://github.com/openai/codex/blob/rust-v0.153.4/codex-rs/linux-sandbox/src/linux_run_main.rs) and process-hardening source code; 182 cannot be treated as a defined generic reinforcement error code.

Add the same maintenance probe `--native` Diagnosis: Directly run the native entry in the installation package, by Node spawnSync Record status/signal rather than through npm The codex packaging command. The actual operation still fails, and the native process is **status=182, signal=null, no output**; the normal bash control still outputs two tags and returns 7.

```sh
python3 scripts/verify-codex-sandbox.py emulator-45562 docs/testing/artifacts/codex-terminal-exit-20260909/maintained-native-probe.json --native
```

This excludes the npm packaging command to convert the signal to 182 at this layer; there is no proof that the internal child process does not have a signal or wait state problem. The specific internal failure point has yet to be positioned. No changes to the binary, app configuration, or kernel policies.
# Follow-up positioning: close-on-exec descriptor for PRoot

Continue to verify:`--fd-exec` The fifth step is now added. `bundledBwrapByPath` Start directly with the current Codex Bring your own bwrap and ask for read-only root mount, independent user/PID namespace,proc/dev Hang on and execute the synthetic command. This path still requires the sandbox to succeed and not to do no sandbox back. Actually in the same APK/App UID Return below **1**the stderr `bwrap: Can't read /proc/sys/kernel/overflowuid: Permission denied`.The remaining four results were repeated. The evidence is `fd-and-namespace-probe.json`.

This proves that there are also separate sandbox initialization limits after the loading problem, so the modified descriptor load itself cannot be used as an acceptance for the Codex sandbox. The current checked PRoot upstream source code is `7266fb3e8516535682f5a9c8f3a7e70f6506eddb`; the project is actually packaged to verify the fixed `proot_5.1.107.77_aarch64.deb`, which does not default to the same build, and does not replace the binary with the source code check. No product runtime or installation configuration was modified.

2026-09-09, running on the same installed APK(6731411b...), emulator-45562, App UID 10174:

```sh
python3 scripts/verify-codex-sandbox.py emulator-45562 /tmp/codex-fd-probe.json --fd-exec
```

Actual four results: ordinary bash returns 7 and the double-stream output is normal. Codex `:workspace` returns 182 and has no command output; python executes the same bash with the non-inheritable `/proc/self/fd/N` to return 182; after the probe's own descriptor setting is inheritable, return 7 and the double-stream output is normal. The overall script correctly returned a failure without changing the installation, permissions, or configuration of Codex.

Previously, the PRoot `-v 3` log showed that after the built-in bwrap was `/proc/self/fd/3` exec, the loader opened the same path again and immediately exited with 182. Desensitization excerpts and the actual four reports are in `artifacts/codex-terminal-exit-20260909/`.

Corresponding to the upstream source code: [Codex rust-v0.153.4 bundled_bwrap.rs](https://github.com/openai/codex/blob/rust-v0.153.4/codex-rs/linux-sandbox/src/bundled_bwrap.rs) using `File::open` and then pass the descriptor path exec; the load failure macro of [PRoot loader.c](https://github.com/termux/proot/blob/master/src/loader/loader.c) returns 182. Combine the minimum resumation to locate the current 182 to the descriptor execution and PRoot loader compatibility; it is not possible to determine the kernel isolation capability of bubblewrap after the layer can be determined to be available.

Status: The resurrection test has been added, and the product repair has not been completed; to repair the PRoot compatibility path and verify the actual Codex command and permission isolation again. **Authentication of the standby machine**.
