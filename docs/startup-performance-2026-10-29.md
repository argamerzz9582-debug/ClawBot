# Second round of start-up optimization and real machine comparison (2026-10-29)

This is the second round of historical records; the currently delivered version of AOT and the third round result are shown in [Start the optimization report in about one second](startup-subsecond-2026-10-29.md).

The same round as the PJD110 Android API 36) measured: Debug cold start median from **2.636 seconds to 2.495 seconds**, shortened **5.4%**;Profile from **1.363 seconds to 1.287 seconds**, shortened **5.6%**. The two construction models are compared separately, and the difference between the JIT and AOT is not included in the optimization benefit.

| Model | Median before optimization | Median after optimization | Shortened |
|---|---:|---:|---:|
| Debug（Flutter JIT） | 2.636 seconds | 2.495 seconds | 141.5 ms / **5.4%** |
| Profile（Flutter AOT） | 1.363 seconds | 1.287 seconds | 76 ms / **5.6%** |

## Measuring the boundary

- Each mode on both sides is 10 effective cold starts. The baseline is divided into two rounds of 5 times, and the final version is 10 times; the first start-up list after each installation is listed as preheating, and the original value remains. No abnormally slow samples were removed.
- Use the same signature, package name, LauncherActivity portal, theme, account, and historical data. Each force-stop, wait 1 second, am start -W; not uninstalled or emptied data. TotalTime is the first time an activity displays time, not equal to the completion time of the network, model, terminal, or all background services.
- Freeze 828 Flutter/app/baselib source files in each set of two groups, with only 12 production files in this round different. The other workspace modifications are exactly the same in both groups. The second optimization continues to use the common snapshot and checks the full baseline source source hash after the reuse baseline APK. After installation, the device base.apk SHA-256 is the same as the measurement APK.
- Debug APK contains kernel_blob.bin, Profile contains libapp.so; profile Use Debug native configuration and use Flutter AOTIt does not represent complete. Release/R8 constructed.
- The system Thermal Status is 0 during both tests. Debug Reload baselines with about 100 ms drift, so combine two rounds of full sample reports; this is a single device result, without pushing other models.

## Original Samples and Stages Time-consuming

### Debug

- Before optimization (ms): `[2551, 2553, 2572, 2611, 2560, 2665, 2793, 2661, 2665, 2698]`
- After optimization (ms): `[2499, 2554, 2430, 2494, 2571, 2507, 2490, 2495, 2476, 2477]`

| Median Phase | Before optimization | After optimization |
|---|---:|---:|
| Credentials and providers cost | 284.5 ms | 201.5 ms |
| App onCreate total cost | 340.5 ms | 262 ms |
| Bootstrap to first rasterized frame | 1039 ms | 986 ms |

- Before the first opening after installation (median non-mixing of conventional cold start): [3372, 3450] ms.
- After installation first (not mixed with the median of conventional cold start): [3299] ms.

### Profile

- Before optimization (ms): `[1384, 1347, 1368, 1334, 1367, 1358, 1406, 1337, 1403, 1330]`
- After optimization (ms): `[1250, 1279, 1301, 1294, 1271, 1256, 1306, 1247, 1308, 1296]`

| Median Phase | Before optimization | After optimization |
|---|---:|---:|
| Credentials and providers cost | 284.5 ms | 206 ms |
| App onCreate total cost | 340.5 ms | 268 ms |
| Bootstrap to first rasterized frame | 133 ms | 131 ms |

- Before the first opening after installation (not mixed with the median of conventional cold start): [1330, 1351] ms.
- After installation first (not mixed with the median of conventional cold start): [1307] ms.

The stage timing may overlap and cannot be added to TotalTime. Do not use the display shell page and then load the home page; the normal home page and history list is still on the first screen.

## Modifications

1. The application startup only registers the custom TTS credentials stored in Context, which is opened and fully verified for the first time. The account identity and provider security migration is still completed in parallel; opening failure remains unavailable within the process. The voice configuration read goes to the IO, the callback is left in the main thread, and the lock of the configuration owner is re-protected for the old curl migration.
2. Provider Skip encryption rewrite and synchronized drop-down when the original storage value of the provider is completely consistent; damage JSON, empty value residues, and real modifications still perform original cleanup, commit, and readback verification.
3. Cancel each start to preheat the terminal; existing terminal pages, commands, self-start tasks, and background session entrances are still guaranteed by the original owner. The environment must still be prepared when the terminal is needed for the first time. The HTTP client of OAuth, the account, platform model, and runtime directory is created on demand, keeping timeout, redirection, and security settings.
4. Flutter system UI set and store read parallel, both after the end of the reading of the theme and runApp; each of them has failed to handle. The theme color generates a direct incoming overlay value; glass fallback Skips the unused shader parameter, retaining capture, blur, edge, and full cache failure.

## OpenMinis Source Reference

Check the official OpenMinis main fixed revision `1a71df0f381cefde80bf912b723de6f9831bc177`. Its application registers sandbox for example without decompression rootfs; the installation function is executed separately at the IO. This division of responsibilities is used for on-demand initialization of this round of terminals and optional credentials. There is no replication of its business implementation, and no speed ranking of OpenMinis APK.

- [MinisApp.kt: Sandbox Registration and Background Model Index](https://github.com/OpenMinis/OpenMinis/blob/1a71df0f381cefde80bf912b723de6f9831bc177/src/android/app/src/main/java/com/openminis/app/MinisApp.kt#L640-L680)
- [RootfsManager.kt: independent installIfNeeded](https://github.com/OpenMinis/OpenMinis/blob/1a71df0f381cefde80bf912b723de6f9831bc177/src/android/app/src/main/java/com/openminis/app/sandbox/RootfsManager.kt#L40-L85)
- [AndroidManifest.xml:alias Directly to MainActivity](https://github.com/OpenMinis/OpenMinis/blob/1a71df0f381cefde80bf912b723de6f9831bc177/src/android/app/src/main/AndroidManifest.xml#L219-L270)

The entry point for the direct start Main was also tested: the median of the early profile probe 1.233 seconds, and the same period the Launcher baseline 1.321 seconds. However, changing the name alias to change the singleTask return stack behavior of the old component PendingIntent before the upgrade, so it is not used; the original entrance is compatible. The probe does not count towards the final optimization data.

## Verification and reproduction

- Flutter Focus test 23 items through: theme full color equivalence, 11 types of glass drawing input changes and caches, start preparation concomputation/complete order/failure processing. The relevant documents are analyzed.
- Native to heavy 85 items through: account /API, Provider, OAuth Encrypted write disks, lazy initialization and issuance/failure, voice configuration and terminal. The terminal environment has a requirement for Java 21; the class-version error in JDK 17 recemends on the baseline and passes after switching to native JDK 21.
- Debug and Profile APK are both successfully built. The real machine repeatedly starts the no process exit, and the screenshot checks the normal home page. This verification does not represent end-to-end acceptance of remote models, real voice, or all terminal commands.
- [Retestable scripts and commands](../scripts/performance/startup/README.md)
- [All trials, stage timing, temperature, APK and source code hash](performance/startup-2026-10-29.json)

The final device retains the optimized round of the measured Debug APK. No commits or push codes.
