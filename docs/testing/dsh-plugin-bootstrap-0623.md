# DSH first found plug-in

> Historical Archives: This article records the validation results of the old version of DeepSeek Harness. Since 2026-10-29, the built-in support and dedicated validation script for Harness has been removed, and the following installation and testing steps no longer apply to the current version.

User feedback: The new startup DSH does not know its plugin mechanism, and the DSH plug-in is interpreted as the ClawBotFlow function. The installation package version 0.1.2-rc.1 comes with dsh-tool-cordis and dsh-cordis-host-runner, but the official ACP/base profile does not mount both components. The official toolkit README specifies that the set of tools is not mounted by the shipped bundle, and the dynamic definition is a temporary object within the process that is not retained after restart.

This change: The installation generated version matching reference skills from the actual installation package of README.md and dsh-tool-cordis/README.md, and the starter accessed the existing skill-filesystem through the official DSH_BUNDLED_SKILL_DIR. Use a dedicated hosting directory without changing the user Cordis patch/skills. The ready version is upgraded to v4, so that the stock installation is re-prepared. No Agent loop, plug-in runtime, WebView, or permissions have been added.

Verification:
- node --test scripts/deepseek-shell-install.test.mjs:5 Passes (newly generated, repeatedly generated, upstream document deletions failed, user profile retention).
- node --test scripts/deepseek-browser-navigation.test.mjs:2 Passes.
- python3 scripts/verify-dsh-plugin-reference.py emulator-5554 OUTPUT: Real Simulator App UID / Alpine / Official FileSystemSkillProvider; temporary empty DSH_HOME, generated and then found and read dsh-plugins, re-structuring the provider to pass again; the model was not invoked, and user permissions were not changed. The product is artifacts/dsh-plugin-reference-0623/result.json.

Not completed: the entire distribution is installed from an empty disk, the actual selection skill of the model, the official dynamic plug-in define/run/stop and the persistent plug-in installation/stop process, and the real machine acceptance. The reference discovery cannot be accepted by writing the full plug-in capability. The current Android core sandbox detection failed, Alpine/Ubuntu PRoot does not provide a separate kernel; this is the status of authority at the time; subsequent users have expressly consented to full access to the device DSH, and the other Agent permissions have not been changed.

APK build successfully (1m57s), emulator-5554 Overwrite the installation of Success and open; the first in-app trigger run-up, model reading skills are still pending acceptance.


## 2026-09-10 Release dependency upgrade

Fix the official `@deepseek-ai/dsh@0.1.5-rc.1`, synchronize the installer, registry, and preparationRevision. Do not add four preset private switching interfaces: the official ACP version still does not expose these options. The release of the existing JDK 21 fix using the main line (source 5ef08dc11) was not included in the mainline's new return animation.

Emulator emulator-5554, Android 13 / arm64 / Alpine, App 0.6.2.3 / 15:
- Run the actual installation script upgrade successfully, retain the existing profile; npm Install the update 498 package.
- Download and use the temporary local official npm forwarding (host HTTPS, npm integrity check), not lasting the address; the device fails directly and cannot use this result as proof of success in all sub-network installations.
- Official ACP initialize Successful, protocolVersion=1; independent empty DSH_HOME With duplicate official skill discovery passed, upstream version confirmed 0.1.5-rc.1.
- Focus Node installation/login testing 7 passes; environmentSetupLogicTest, ManagedApAdapterPreparationTest, and debug APK built through. The new version covers the installation of Success.
- The Landlock package referenced by the old sandbox probe is renamed in the new version, and the official node-addon-system/landlock-run has been supported, and is compatible with the old package; the actual Android kernel still does not provide workspace-write/read-only isolation, and this issue is not claimed to be fixed.

Implementation of the entrance:
```sh
node --test scripts/deepseek-shell-install.test.mjs scripts/deepseek-browser-navigation.test.mjs
node scripts/verify-deepseek-acp-initialize.mjs emulator-5554 --alpine --managed-patch --disable-link2symlink --filesystem-compat
python3 scripts/verify-dsh-plugin-reference.py emulator-5554 OUTPUT.json
python3 scripts/verify-dsh-sandbox.py emulator-5554 OUTPUT.json
```
The last item in this equipment is expected to be not available in this device report and exits 1, which does not belong to the passed quarantine acceptance. The evidence is available in artifacts/dsh-015-0623. Only the emulator connection, **Authentication of the standby machine**.

The new version of the app has been tried in the real model round, the official ACP back to `Internal error: turn failed: Connection error.`; no acceptance of the tool was performed for the current round. Therefore, the acceptance of the new version of the complete model/toolchain has not been passed and cannot be successfully replaced by initialize.

## 2026-09-10 Save configuration startup regression

Confirmation of independent defects: start to prepare the read user saved harness JSON, but not incoming Provider mapping; DSH fallback to the default permissions and thinking intensity when generating a startup environment. Now the existing AgentRuntimeManager passes the saved content to DeepSeekHarnessConfigAdapter and synchronizes the current provider. No changes to the ACP life cycle or default permissions. This defect does not explain the entire reason for the failure of the previous model connection.

Executable regression: AgentConfigAdaptersTest.deepSeekLaunchRereadsSavedPermissionsAndReasoningWithProviderPatch, covers three kinds of saving permissions, high thinking intensity, the current Provider replaces old credentials and models, and the generated start-up patch. Run `JAVA_HOME='/Applications/Android Studio.app/Contents/jbr/Contents/Home' ./gradlew --no-daemon --no-parallel :app:testDevelopStandardDebugUnitTest --tests '*AgentConfigAdaptersTest' :app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart`:55 through, the build is successful. The two Node test entries above pass a total of 7 entries. The test coverage configuration rereads the boundary and does not represent the re-acceptance of the real process.

The emulator emulator-5554 / Android 13 arm64, overlaying the installation 0.6.2.3 / code 15 to return Success. The device base.apk and the build product SHA-256 are both `f6d4f629b5ff5a68c838e583d67b5b35f2ea461de88c4ef93f804eba4efbfb63` and the data is not uninstalled or cleared.

The current environment is still blocked: Alpine foundation package is not completed; the host accesses the official APKINDEX via the native agent to return HTTP 200, but the temporary proxy probe fails under App UID and the apk update is not completed within 45 seconds. Temporary adb reverse has been removed, there is no persistence proxy or TLS checks are turned off. Unconfirmed image switching changes were not included in the release fix.

Failed: The configuration is modified in the app and the actual DSH process is verified, model tool calls, persistent plug-in installation and execution, and App/Agent is repeated after restart. Only the emulator connection, **Authentication of the standby machine**. The entire DSH repair has not yet been accepted.
