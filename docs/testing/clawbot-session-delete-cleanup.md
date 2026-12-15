# ClawBot ACP Remove and clean up ownership

## Problems and repairs

`ClawBotAgentSupport.deleteSession` originally removed the session from `activeSessions` and then called its `close`. MCP When the shutdown fails, the original Session has lost its registration, and the next explicit deletion can not find it, and continue to unlast the binding after skipping the resource cleanup.

Now query the original session and call its existing `close`. Registration is removed only after the cleanup has been successful, and the original Session's `onClosed` is removed. The original binding is then executed to unreturn the callback. A cleanup failure returns the original error and preserves the cleanup object, and the next explicit deletion can continue to clean up. When the binding is unbundled, the released resource does not reopen.

This is a fix to the original ACP Session ownership order without adding an auto-retry, second life cycle, or historical deletion path. `deleteSessionCallback` Unplugs the profile/thread binding, which is not equal to deleting the user history of Conversation.

## Executable return

`ClawBotSessionDeleteCleanupTest` Call the actual AgentSupport deletion method to isolate Session resource dependencies:

- The same session remains after the shutdown failed, and the binding is not undone. The next time explicitly deletes again calls the cleanup and successfully unbundes the binding.
- After the clean-up is successful, the binding is removed, only the retry is removed again, and the released resources are not opened or closed repeatedly.

Old implementation runs 2 items, the first true failure, the second passes; after repair related deletion, closure and set access test total **13 to pass**.. Red-green XML is saved in `artifacts/session-delete-cleanup-20260909/`. The test has been added to `scripts/test-agent-runtime.sh`.

```sh
./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest --tests '*ClawBotSessionDeleteCleanupTest' --tests '*ClawBotSessionCloseCleanupTest' --tests '*LocalAcpSessionDeleteTest' --tests '*LocalAcpSessionCloseTest' --tests '*ClawBotSessionAdmissionTest' -Ptarget=lib/main_standard.dart
```

## Acceptance boundary

APK successful build and retain data installed to Android 13 ARM64 emulator emulator-45562; v0.6.2.2 develop debug,SHA-256 `6bf2ee96974596b68922f4b144aada216674467eb9676c87b0f52a2ffc5142d3`.

Precise deletion failure injection is currently JVM evidence. The UI dialog deletes the archive in Agent mode and cannot be accepted as ACP `session/delete`. Ordinary settings, Stop, and reboot regression are also no substitute for the acceptance of this failed branch. **To be verified by equipment failure injection and real machine.**

The new package uses the configuration of the real GLM-5.1 API to run `clawbot-session-config-cancel.en.json`, run `1788950333752` **27/27 Step by step**: set Off, return the reserved dialogue, the real terminal subprocess start and stop, officially cancel, restore the default setting, the next terminal command is completed normally, after restart configuration and cancellation/complete history retention. The default settings have been restored and the bullet layer has been turned off without clearing the app data. Evidence is stored in the same artifacts directory as the execution use case.
