# Alpine New installation DSH acceptance (2026-09-07)

> Historical Archives: This article records the validation results of the old version of DeepSeek Harness. Since 2026-10-29, the built-in support and dedicated validation script for Harness has been removed, and the following installation and testing steps no longer apply to the current version.

## Environment and Borders

- The Android emulator acceptance of the Agent operation is not manual user feedback.
- New Blank AVD `OobCleanInstall20260907` / `emulator-5560`, Android 13 / ARM64, 2 GB RAM; the original mobile phone or Ubuntu environment is not re-used.
- The first installation of APK is developStandardDebug 0.6.1, based on the working tree HEAD `64ad2b15c` plus then has not been submitted changes.
- Initial APK SHA-256:`9a6ec999724668c59f8733389b9957d05889907984805b708f39258216ce52df`.
- From the first boot selection Alpine, the default chat development tool, the completion of the basic environment installation, to the settings → Agent Mode → DeepSeek Harness → Install. There is no manual ADB to supplement Linux dependencies.
- Alpine `3.21.0`;Apply Debug Configure with GLM-5.1 Provider. This time, the mobile phone credentials, history or terminal directory are not copied.

## Actual results before repair

1. Alpine Boot to 100%/development setup ready.
2. DSH npm installation exits normally, version `@deepseek-ai/dsh@0.1.2-rc.1`.
3. The official ACP profile is automatically generated, and bundles are `@deepseek-ai/dsh-base` and `@deepseek-ai/dsh-acp-app`; the original native node-pty check passed.
4. Install the health check to complete ACP initialize, the application display `Assistant installed`. This initialization is 35,022 ms.
5. Create a new DSH session `82609c2b-8e72-404f-96a4-1a71568f7e7e`, send `Reply ALPINE_DSH_FRESH_OK`, the interface receives the same reply, ACP `stopReason=end_turn`. The session process is cold initialized at 65,382 ms; session/new 1,723 ms;prompt to send 48 ms; the first text is about 20,981 ms.
6. The same session sends `Run bash command uname -s and report its actual output then reply ALPINE_DSH_SHELL_OK`. Reuse the same process, session, prompt to send 11 ms, without initialize again. The tool fails, and the model reports failure truthfully.

Two independent errors are confirmed by the tool details:

- The default is `workspace-write`:`no sandbox backend is usable on this host`.
- Follow-up command attempt: `Error: spawn bash ENOENT`.

The file system confirms that `local/alpine/bin/bash` does not exist, only BusyBox `/bin/sh`. Therefore, "npm installation +ACP initialization is successful" is not sufficient to prove that the DSH shell is available. Cold initialization slow and lack of bash is a different problem, the above simulator number can not be used as a real mobile phone performance conclusion.

## This amendment

- The original DSH installation script is filled with bash before npm/profile check, and is installed by Alpine apk or Ubuntu apt; the package manager is not accessed when bash is already available.
- The installation phase and the original health command actually start `bash --noprofile --norc -c ':'`, and is no longer judged to be healthy when the package manager fails or is not enforceable.
- Update the original preparation revision to re-go of the old successful installation record.
- No permission defaults have been changed, sandboxes have been closed, ACP session lifecycle has been modified, or user messages have been replayed.

## Method of Return

```sh
node --test scripts/deepseek-shell-install.test.mjs scripts/deepseek-browser-navigation.test.mjs
./gradlew --no-daemon --no-parallel :app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart
```

6 local tests passed, covering Alpine/Ubuntu missing bash, repeated preparation without reinstallation, package manager failure, still missing/unenexitable after installation, health check rejection bad environment, and original browser login patch regression.

## Re-testing of repaired equipment

- APK successful build (1m36s), overlayed installation success; SHA-256:`10769a529b0e9b86df4be0f8c3fa364cbc4b0cffe70a495e90416d30e664a37d`.
- After the application reopens, the official `session/load` restores the same session `568f7e7e`, and the original success/failure messages are retained.
- In Agent Mode, click Reinstall on DSH, install `/bin/bash` (866,000 bytes) yourself, and display `Assistant installed` again. Not the bash was installed directly with ADB.
- The same session sends the same `uname -s` command and changes the mark to `ALPINE_DSH_BASH_FIXED`. The prompt sends 43 ms without reconstructing the current ACP process/session.
- The default `workspace-write` still returns `SANDBOX_UNAVAILABLE`. The DSH then requests the order through its own formal authority request. `danger-full-access` Recorded as `approval/decided: allowed-once` The bash tool actually returns. `Linux\n` / `isError=false`.This time, the overall permission setting is not changed.
- The interface shows the actual output `Linux`, the tag `ALPINE_DSH_BASH_FIXED`, 10:43:11 ACP returns `stopReason=end_turn`. This is evidence of the failure of bash to repair, not the evidence that the default sandbox is already available.
- After the force-stop is completed and the test application is restarted, `/bin/bash` still exists, and the failed record of the original session and the repaired `Linux` reply are fully preserved.

Upstream dependencies are based on the actual installation of the official `@deepseek-ai/dsh-tool-bash/lib/index.js`, whose tool description clearly executes `bash -c`. Repair only to make up for the operation of the dependency; Android/proot Sandbox back-end compatibility problems still exist, not included in the scope of this fix.

Screenshots: [Alpine Completed](artifacts/alpine-dsh-2026-09-07/oob-clean-alpine-ready.png), [DSH installation completed](artifacts/alpine-dsh-2026-09-07/oob-clean-dsh-installed.png), [The real shell after repair](artifacts/alpine-dsh-2026-09-07/oob-clean-dsh-bash-fixed.png).

The test auxiliary script `verify-reply-timing.mjs` still limits the old Android `ImageView` semantic node, and the current reply node is `View`, and the script assertion is not passed; the above reply/time validation comes from the actual UI hierarchy, screenshots, DSH tool results and the official ACP end log, and the old auxiliary script is not approved.

## Further positioning of the default sandbox backend

When subsequent requests to repair the default sandbox, restart the AVD of the above retained data, directly call the installed official `@deepseek-ai/node-addon-landlock-run`'s `launcherPath()` / `probe()`, and retain the original error with `spawnSync(launcher, ['--probe'])`:

```text
verdict: unusable
status: 125
stderr: landlock-run: landlock is not enforced by this kernel (ABI unsupported or disabled)
bwrap: ENOENT
```

Bypass proot and execute the same official static program directly with `adb shell run-as com.clawbot.ai <absolute-path>/landlock-run --probe`, and still return the same error. This excludes proot as the necessary cause of this Landlock detection failure.

Read-only check `/proc/config.gz`, the emulator and the real phone `b49f281b` all return:

```text
# CONFIG_USER_NS is not set
# CONFIG_SECURITY_LANDLOCK is not set
```

The emulator kernel is `5.15.119-android13-8` and the real phone is `5.15.180-android13-8-o`. The phone does not have software installed, does not change permissions, or terminal configuration.

Official `@deepseek-ai/dsh-sandbox-local`'s Linux The back-end order is bubblewrap → Landlock;bubblewrap requires the available namespace to create permissions, and Landlock requires the kernel to enable the LSM. The current non-privileged Android application does not have both backends available. Only the installation of bubblewrap or modification of the ACP lifetime does not complement the kernel capacity, so these invalid changes are not added.

The application of the existing DSH configuration has been provided with `danger-full-access`, which is given to the official implementation by `DSH_PERMISSION_MODE`. This mode allows the shell to work within the existing permissions of the application, but cancels the workspace-level file writing limit; it is permission-selected, not sandbox repair. Continue to maintain the original permissions, do not automatically switch to the mode, and do not fake sandbox probe success. If the user explicitly chooses full access, it can follow the existing configuration entry implementation and verification; if you must keep the work area sandbox, you need to have the corresponding kernel capacity of the operating environment.
