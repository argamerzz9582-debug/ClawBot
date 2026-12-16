# Codex Android Installation and real dialogue

The device emulator-45562 / Android 13 ARM64, App v0.6.2.2 develop debug, APK `8a3e5e93fe4501245b676a13b728542080f5901a4a9e5cb0bb473181c84bca3b`.

2026-09-09 Enters Agent mode from the app setting, and Codex is initially Unchecked. Use the existing `start-harness-device-install.mjs` to click on the line Install and only send it once. Observe Installing in background, followed by Assistant installed prompts and Available status. Read the installed package.json, version Codex CLI 0.153.4, Codex ACP 1.10.0. Not by hand. CLI Install an alternative app process without clearing data or changing permissions.

Return to the chat mode menu to select Codex, native selected_profile_id is codex-acp, the welcome page shows Codex. The management page uses existing LLMTHU GLM-5.1 (Debug) / GLM-5.1 binding. Run the new real API dialog use case (reuse scenario that does not call the tool):

```sh
node scripts/verify-agent-user-journey.mjs emulator-45562 scripts/fixtures/agent-user-journeys/codex-real-api-basic.en.json /tmp/oob-codex-real-unique
```

The entry requirement is initially blank Codex Welcome page. runId `1788952661556`,**11/11 Step by step**: Two unique mark request, corresponding reply and formal end_turn Restart, two rounds of formal finalism and second-round response were checked again. No re-instated.

Another read-only synthetic message query confirms that both rounds are Conversation 7, Session `01a085e4-0292-7c10-8c6e-8516c0fa4a94`, and turnId are different. This cross-wheeled identity check is a supplemental probe that has not yet been included in the single action of the journey, and cannot be said to be asserted by the 11 steps itself.

The result, execution use case, identity, and version record are located at `artifacts/codex-android-real-20260909/`. The current app retains the Codex session with the existing ClawBot data. There are no product code changes in this round.

This is the installation/two-wheel dialogue/reboot acceptance on the emulator and does not contain tools, permissions, Plans, or physical devices. These Android operations cannot be counted with Mac CLI test. **To be verified by the real machine, the overall goal is still not completed.**
