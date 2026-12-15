# Current installation version: Run environment and command capability

Equipment: emulator-45562, Android 13 ARM64; app UID 10174.APK v0.6.2.2 develop debug,SHA-256 `8a3e5e93fe4501245b676a13b728542080f5901a4a9e5cb0bb473181c84bca3b`.

## DSH backend ready: failure

```sh
python3 scripts/verify-dsh-sandbox.py emulator-45562 docs/testing/artifacts/dsh-sandbox-20260909-current/probe.json
python3 scripts/verify-terminal-stdio.py emulator-45562 docs/testing/artifacts/dsh-sandbox-20260909-current/terminal-stdio.json
```

Both probes run as App UID, do not change permissions or use full access to fallback. DSH 0.1.2-rc.1 official read-only and workspace-write both return `SANDBOX_UNAVAILABLE`, so the first script return 1 is the actual acceptance failure, can not be changed to success:

- Bash started successfully.
- bubblewrap 0.12.0 is installed, but the official boot parameter is Permission denied when reading `/proc/sys/kernel/overflowuid`.
- The Landlock launcher returns 125 inside and outside PRoot, reporting that kernel ABI is not supported or enabled. The current kernel is `5.15.119-android13-8-00034-gd34029c8258b-ab10871489`.
- The second probe passes: the installed terminal runtime retains the standard input and the non-zero exit code 7. This is not the same as the DSH sandbox available.

The operating environment of the official isolated backend needs to be supported to continue the isolation acceptance of the restricted command. The ordinary shell within the application permissions must not be successfully isolated as a workspace; this time, the DSH model task is not performed, and it is not confirmed that its UI error display is displayed.

## ClawBot capability boundary

The current `clawbotAgentCapabilities` declares the ability of ACP session/resume, close, delete, etc. session/resume Restores the persistence context without representing the recovery of the execution stack after pause. The execution of pause/resume cannot be derived from the ACP Session recovery capability.

The existing regression entry `clawbot-unsupported-lifecycle.en.json` check menu contains init/compact and does not contain plan/review/pause/resume; manually enter /pause and /resume to verify that no user message is submitted and no start-up task; repeat after restart. This test does not issue a model request and cannot replace the true API of init/compact to perform acceptance.

The current installation version is fully executed with the above **23/23 Step by step and pass**; the result is archived with the execution use case to `artifacts/dsh-sandbox-20260909-current/`. Before and after restart, each input once /pause, /resume, four times did not generate user messages into the library or running tasks. The menu check only proves that the capability display is consistent with the existing declaration and does not indicate that a plan has been added or a pause function has been performed.

**Authentication of the standby machine**.The environmental probe only validates its clear scope and does not mean that the five categories of overall objectives have been completed.
