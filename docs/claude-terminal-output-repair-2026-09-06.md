# CC Terminal Output Repair and Acceptance

## Issues identified

In emulator-5556, using the existing Provider/GLM-5.1, CC actually performed a separate CSV CLI development task. Mkdir and two files were written successfully, and the Python test card showed Success, but only `$ command` was opened, and there was no stdout.

The root cause is the host-to-CC declaration `_meta.terminal_output=true`, and the official claude-agent-acp 0.74.0 therefore puts the Bash output into `tool_call_update._meta.terminal_output`; the current host does not have a corresponding output projection. The official adapter has provided a standard ACP text content fallback when the extension is not declared.

## Minimal repair

Remove `terminal_output` in existing `AcpHarnessAdapters.claudeCode.clientCapabilityMeta` and retain other metadata and standard ACP terminal capabilities. No official packages were modified, private output protocols were added, or session life cycles changed.

## Verification

- AgentConfigAdaptersTest is a 54-item agent that passes, including CC tests that do not declare unreneded extensions, retain other metadata, duplicate handles, and more.
- `scripts/verify-claude-terminal-output.mjs` Directly call the locally installed official adapter: both successful/failed results return the original output through the standard content. There is no model request or key.
- Fix APK Successful build, SHA256 `cbde0e59f83f378f98781eec9d3043221d6d6c810ae9f53073bf093aa1d34a20`, installed -r installation emulator.
- Fixing the forerunner task is about 5 minutes and 24 seconds, the official end_turn, session suffix 36a4a80e / turn suffix cb345cf8. The real file is located at `/workspace/oob_cc_acceptance_20260906`:csvstats.py, test_csvstats.py, sample_data.csv. The Agent reported 11 tests passed; because the old package tool details do not have output, the new package needs to run directly to verify.
- The original session recovery after installation restart; 2026-09-07 00:02:08 Initiate followup, turn 6f40e31e with session 36a4a80e. The actual execution of `python3 -m unittest discover -s /workspace/oob_cc_acceptance_20260906 -v`, the repaired terminal card and UI accessibility both show `Ran 11 tests in 0.050s / OK`. 00:02:52 Official `end_turn`, about 43 seconds, not replaying the old task.
- After the restart UI once does not expose the accessibility subnode, the first two attempts to enter the automation terminate before the input, do not send a message. Follow-up verification is completed by the actual screenshot location input area, and this automation barrier is not attributed to CC.
- The collaborative task has installed the final integration package that contains the fix to the phone, SHA256 `82906b398ae2990d46326db8854a7e37622f933041a0bdc83830f8174fa8712c`. CC long tasks and restart chat/terminal output acceptance is done in the simulator, without claiming that the mobile phone CC also completes the long task.
