# Android High permission operation

## Enabled and back-end

Set → Apply Permissions Authorization → Expand Capabilities → Root Advanced Capabilities is turned off by default. When the app is closed, it does not run `su` or request root for this capability. The user actively opens or retried after the time-out UID check; only `uid=0` is considered authorized. Enabled and previously successfully authorized installation allows checksum once when the process is restored, and must be manually retred after rejection or timeout. This authorization configuration does not participate in system cloud backup or device migration.

Prior to the start of the tool, you prefer a direct root that is enabled and valid to use the authorized Shizuku. The root switch controls the direct root back end without undoing the independent authorization of Shizuku/Sui. Confirm that the request shows the execution backend, action, and parameters; after confirmation, check whether the authorization is still valid. The command does not switch backends after the command begins execution, and does not automatically replay the failed operation.

Turning off the direct root prevents new operations, invalidates unexecuted confirmations, and stops their running processes and persistent shells. The application authorization for the Root Manager is still managed by that manager.

## Tool interface

It uses `android_privileged_action` and `android_privileged_session_start/exec/read/stop`. The result `backend` continues to represent the permission level of `ROOT`, `ADB`, or `NONE`, and `provider` represents the execution source of `ROOT`, `SHIZUKU`, or `NONE`.

`android_privileged_action` uses `action` and `arguments`:

| Action | Parameters |
| --- | --- |
| `device_control.get_state` | `target` |
| `device_control.set_state` | `target`、`enabled` |
| `device_control.get_display` / `device_control.get_sound` | None |
| `device_control.set_brightness` | `percent`, 0–100, corresponding to the system normalization brightness interface |
| `device_control.set_screen_timeout` | `seconds`，15–1800 |
| `device_control.set_volume` | `stream`、`percent`，0–100 |
| `device_control.set_do_not_disturb` | `mode`：`off` / `priority` / `silent` / `alarms` |
| `settings_control.get` / `settings_control.put` | `namespace`,`key`;Write another need `value` |
| `shell.exec` | `command`;Optional `timeoutSeconds`, `workingDirectory`, `environment` |

System switch `target` Contained `wifi`,`bluetooth`,`mobile_data`,`airplane_mode`,`location`,`nfc`,`battery_saver`,`auto_rotate`,`auto_brightness`,`dark_mode`.Mobile data modification still requires the root permission level. Volume `stream` Support `media`,`alarm`,`ring`,`notification`,`voice_call`,`system`.

Keep the original Wi-Fi/mobile data action alias and app start/stop, grant/revocation, AppOps, device input, and diagnostic actions. Ordinary Android API can complete the query and volume operation in the application process; A privileged modification is required using a fixed system command in the selected backend. There is no open arbitrary Android API reflection execution entry.

The state modification, raw shell, and persistent shell commands must receive a real confirmation from the ACP client. The model provides `confirmed` without granting any permission. Enquiry and stop existing shell without reapplying for confirmation; the original high-risk shell command rejection rule continues to be valid.

## Status and Life Cycle

The results of structural system switches, displays, sounds, and settings are reported in `observation`, `before`, `after`, `expected`, `commandAccepted`, `verified`, `changed`, `userId`, and `scope`. The successful return of the system command only indicates that the request was accepted; when you return `state_change_unconfirmed` when you do not reach the goal, you should first query the status and not try directly. Asynchronous switches are only polling state within the boundary window and do not send changes repeatedly.

`system`, `secure` set the use of the application Android user; `global` Sets the reporting device level range. Hardware does not exist, commands are not supported, read permissions are insufficient, or the ROM output is not reliably identifiable when it returns a clear failure, without guessing the status of the device. Brightness requires a readable normalization system interface; it is not assumed that all ROMs use the same integer brightness range.

The system command-ability detection only reads the command declaration of `cmd <service> help`, while checking stdout and stderr. [AOSP's default help processing](https://android.googlesource.com/platform/frameworks/libs/modules-utils/+/refs/heads/main/java/com/android/modules/utils/BasicShellCommandHandler.java#304) After printing normal help, it still returns `-1`, and the process exit code is represented as `255`; this agreement is only used for read-only help detection, and actual status modification must still be successfully returned and read back for verification. authorization failure, timeout, and service error retention of original errors; the output was truncated and the target declaration was not found and the detection was incomplete and the device was not determined to be unsupported.

The persistent shell binds both Conversation and ACP Session and fixes the execution backend when created. Different conversations, different ACP sessions, or new authorizations cannot take over the old shell. Cancel executing will terminate the corresponding order; undeserforming the shell command closes the shell. The official ACP session close/delete resource cleanup path releases corresponding to the shell, and the tool progress and results are still projected by the existing ACP reducer.

The direct root child process confirms the identity by shaking hands with UID. Output limited cache during the read process and continuous emptying; the persistent session retains a tail record with a truncated mark. The root child process group is monitored by the supervised process to observe the local lease and host process survival status, and the process group is cleared when it is withdrawn, timed, or cancelled.

## Verification

Directional testing covers default zero detection, explicit activation, denial/time-out manual retry, late authorization, cancellation and output limits, back-end prioritization, Conversation/ACP Session isolation, step-by-step confirmation, and status readback.

Device acceptance requires that no root, only Shizuku, only direct root, and both coexist, and verify the system service commands of the Android version and ROM used. Automated JVM/Flutter testing is not a substitute for authentication of real root manager authorization, SELinux, and vendor system behavior.

Build `:baselib:assembleDebugAndroidTest` and run `com.clawbot.ai.baselib.privileged.AndroidShellCommandCompatibilityTest` to check for real system help on devices that support UiAutomation Rwe. The independent test package is read-only by default; after passing the instrumentation parameter `clawbot.verifyDarkModeRoundTrip=true`, the system dark mode is switched once by the production controller and the original state is restored in `finally`. The original configuration is automatic or custom mode when you skip the modification and do not override its policy.
