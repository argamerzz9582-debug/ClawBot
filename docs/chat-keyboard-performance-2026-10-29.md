# Home Update Portal and Chat Keyboard Performance Improvements

The Home Update button has been placed on the left side of the search entry independently. Chat pages reduce the duplication of builds caused by focus, input box expansion, and keyboard height changes, retaining existing input method configurations, editors, historical scrolling, and the ACP lifecycle.

The same PJD110 / Android 16 measured: under the current use of the phone **Flutter JIT debug mode**, the median of the keyboard's first lift decreased by about 23–28 ms, the complete expansion decreased by about 21–24 ms; the cumulative UI frame time within 800 ms of touch is reduced by approximately 21%. Profile AOT also reduces the workload of UI, but the keyboard expansion time is basically unchanged. This result cannot be interpreted as shortening the system input method animation, or that all device saton has disappeared.

## Positioning and Modification

- `ChatPage` originally subscribed to the entire `MediaQuery`, and the frame-by-frame height callback of the focus and input frame will trigger the entire page `setState`. Now use the original keyboard geometric calculator, only notify the location and blank consumers, title bar, editor, work area, message list subject retention.
- The message list is shared with the load/empty state `ChatMessageViewport`, and the keyboard only updates the padding and air alignment. Message content and Sliver delegate are not reconstructed with each keyboard height sample.
- Pure chat originally executed `where().toList()` each build, losing the Observable message source and timeline cache. Now filter the tool card when the existing structural version cache expires, retaining inference, answers, and row-level streaming updates.
- The bubble and Welcome zone is changed to the MediaQuery property required to subscribe to, avoiding unrelated keyboard changes that trigger reconstruction.
- The actual click on the regression proof input box requests the keyboard at the first frame; the expansion does not produce a new `TextInput.setClient` or `updateConfig`. No guessing changes were made to the input box configuration or system animation.

## Results of the same machine JIT

Each version, each scene is retained 10 times, and 2 preheatings are discarded first. The following table is in the ms unit of time; the delay is the median for each measurement, and the frame P95 is the median for each measurement of P95.

| Indicators | Blank New Dialogue: Before Modification → After Modification | 200 History: Before the Modification → After the Modification |
| --- | ---: | ---: |
| Received touch → Focus | 5.530 → 5.514 | 5.214 → 4.851 |
| Receive touch → Keyboard for the first time non-zero height | 127.802 → 99.511 | 112.325 → 89.582 |
| Receive touch → Reach the final height for the first time | 406.721 → 382.423 | 396.773 → 375.868 |
| UI frame P95 within 800 ms after touch | 17.451 → 11.395 | 17.793 → 12.253 |
| Cumulative UI frame time with the same window | 315.266 → 250.259 | 290.061 → 228.842 |

Then install the same old JIT APK, each scene again 5 times: UI frame P95 is 20.197 / 19.969 ms; accumulated UI The frame time is 329.091 / 302.708 ms;The first keyboard lift is 129.499 / 132.303 ms. The previous version of the retest did not re-escreve the lower workload and delay of the new version, but did not claim that all system scheduling noise had been ruled out according to these small samples.

## Same machine Profile AOT

The number of samples, data and operations are the same; the same is true for 5 cross-tests per scene.

| Indicators | Blank New Dialogue: Before Modification → After Modification | 200 History: Before the Modification → After the Modification |
| --- | ---: | ---: |
| The first non-zero height of the keyboard | 78.582 → 81.473 | 79.844 → 81.129 |
| First time at the final height. | 362.089 → 364.544 | 362.394 → 364.189 |
| UI frame P95 within 800 ms after touch | 3.657 → 2.870 | 5.136 → 3.505 |
| Cumulative UI frame time with the same window | 148.350 → 110.711 | 157.096 → 110.116 |

The cumulative UI frame time is reduced by 25.37% / 29.91% respectively. The old retest is 147.771 / 154.099 ms, which supports a reduction in application-side duplication of work. AOT The keyboard is still about 360 ms in full, and there is no evidence of obvious acceleration.

800 ms is a pre-fixed touch response observation window containing input box expansion, keyboard, welcome zone movement, and tail frame, **Not just a window that contains keyboard movement**.. The number of cheap tail frames after optimization also changes, so the P95 drop in this window cannot be equated with the peak reduction of the keyboard movement period. As a sensitivity check, take only the first non-zero inset to the final height,AOT UI The median of P95 is 3.616 → 3.784 ms,5.136 → 4.994 MS, there is no steady decline. Cumulative frame time is not CPU time, actual FPS or user waiting time; different frame stages cannot be added as wall clock time.

## Environment and Resorcing Borders

- The same device, Baidu OPPO input method, dark theme; the screen coverage resolution is 1080×2376,480 dpi, showing a report of about 120 Hz. This is not assumed to be true at 120 Hz for each frame.
- Battery temperature 30.4-30.8°C, each read Thermal Status is 0. No changes to the phone input method, system animation rate, or refresh rate settings.
- The two Flutter modes are compared separately; the native layer is debug, not R8. Profile AOT cannot be used directly as a full production release. The official installation package is confirmed by the read-only APK file name check containing `kernel_blob.bin`, so another JIT comparison is done.
- The original Android pointer timestamp is also saved, but the baseline for its clock with Dart is not cored; the above delay starts at Flutter **Received** PointerDown and does not represent the full delay of the hardware touch to the screen rendering.
- All measurements are preheated keyboards. When a new session is prepared, it is automatically focused, and then measured after the end, it cannot be called the first cold start of the input method.
- Use real `main_standard`, `ChatPage`, `ChatInputArea`, and system IME. History loads a complete 200 synthetic messages through real-life preservation and paging services that are not replaced by an approximate interface.
- The baseline is `9844da4c9fb27774911fb9b7f776895c8142b897`; after a snapshot of the source code for this workspace. The two probes were the same, and the measurement confirmed that the snapshot was the same as the Dart file hash in the working area at that time; subsequent parallel changes are shown below.
- The whole process uses the independent package `com.clawbot.ai.keyboardperf`, and the overlay installation only retains its synthetic data; no official chat database was read, no model messages were sent. The test ends by uninstalling the standalone package and deleting this VM forwarding and private connection file.

## Verification and evidence

604 related Flutter tests were passed, covering new/historical conversation clicks, keyboard-by-frame visibility, editor and combination input retention, message content/Sliver delegate stability, pure chat filtering and streaming updates, keyboard geometry, and home-page entry. No new warning/error has been added to the orientation analysis; the normal `main_standard.dart` entry of `assembleDevelopStandardDebug` was successfully constructed.

Normal APK is located in `app/build/outputs/apk/developStandard/debug/app-develop-standard-debug.apk`, and application ID is `com.clawbot.ai` without performance probe. This round does not cover the official installation of the mobile phone, and the current round of changes is not submitted or pushed.

After the normal APK is built, the workspace has parallel modifications of `account_page.dart`, `startup_account_prompt.dart`, and general `clawbot_glass.dart`. These modifications are retained in this round; the above real-time data and APK correspond to the previous frozen snapshot, and do not include untaxed subsequent modifications in the performance conclusion.

- [Reproper script and caliber](../scripts/performance/chat-keyboard/README.md)
- [100 official measurements of round-by-wheel data, statistics and APK hashes](performance/chat-keyboard-2026-10-29.json)

The complete original FrameTiming, inset time series, six sets of results, build logs, APK, and synthetic chat screenshots remain in the Git ignore directory `build/performance/chat-keyboard/run-20261029/`. The earliest AOT baseline is bound by the same directory `baseline-installed-apk.json` to install the hash; subsequent results are embedded with this identity, and the old retest uses the same APK. No VM address or access token is written to the report or data file.
