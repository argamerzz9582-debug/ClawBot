# Codex command failure: Android/proot sandbox compatibility

## The current real execution.

Mobile phone b49f281b, Codex CLI 0.153.4, ACP session tail number d5a17ed9. In the user turn of 2026-09-07 09:43–09:44, the model successfully calls exec_command, but ls, pwd, and find exit immediately at 182 without stdout. The actual strategy for this turn is on-request + workspace-write, and the network is limited. Final ACP end_turn This means that the model has ended the round, and does not mean that the command is executed successfully.

## Independent recovery of the same machine

Use the application's installed Alpine/init-host boot, the same app UID, to execute fixed print commands without network and model requests in /workspace. No permissions to modify the user or the Codex configuration:

| Path | Results |
| --- | --- |
| Normal /bin/sh printing OOB_SHELL_OK | Success |
| codex sandbox -- /bin/sh -lc 'printf OOB_SANDBOX_OK' | Exit 182 without output |
| codex --enable use_legacy_landlock sandbox -- /bin/sh -lc 'printf OOB_SANDBOX_OK' | Exit 101, Sandbox (LandlockRestrict) |

Thus, the failure of this sample in the local command sandbox of Codex starts the boundary, and the previous official Provider 401 is a different failure. 182 is not a normal file permission error:PRoot The official loader source code uses it to report fatal loading failures. Has not yet been positioned as the default sandbox inside which system call triggered the failure; It cannot be claimed by the exit code alone that it has been repaired PRoot.

Previously Codex the true acceptance of the text projection overcovered text and continuous dialogue, without overwriting command execution. These successful samples must not be used to claim that the complete Android implementation has been approved. This subparagraph has not been repaired; Success after closing the sandbox cannot be equated with the compatibility of the original restricted execution strategy.

References:
- https://github.com/termux/proot/blob/master/src/loader/loader.c
- https://github.com/openai/codex/issues/30153 (related PRoot sandbox failure report, error string is different, not an alternative evidence of the root cause)

Temporary diagnosis of the machine: /tmp/oob-codex-exec-probe.py; real-time log: /tmp/oob-codex-permission-current.log. The report does not contain a certificate or the text of a private conversation.
