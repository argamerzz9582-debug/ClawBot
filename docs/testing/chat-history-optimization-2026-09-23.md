# Long chat performance optimization and real machine retesting: 2026-09-23

This fix is the first round of two bottlenecks: a full historical readback when there is no WebChat subscriber, and Flutter rearranged the entire page when inserted in front of history. Maintain the existing message component, style, and ACP lifecycle.

The same PJD110 real machine, the same Profile configuration and synthetic message generation rules, 10,000 historical single changes save the median time from **22, 787.08 ms reduced to 77.22 ms**; add 50 history to the update screen Raster completed, from **311.49 ms reduced to 46.70 ms**. When a real fast swipe triggers a paging, the slowest UI frame is from **282.84 ms reduced to 15.16 ms**.

The baseline is `afcdc1962`, and the detailed method is [Optimizing the pre-real machine report](chat-history-device-performance-2026-09-23.md). The optimized version is for the submission of this round of workspace changes, not submitted. The two rounds are measured in order of precedence, not randomized, and generally improved without applying small differences.

## Achieved

### Kotlin: Avoids constructing unreceived historical snapshots

`ConversationDomainService.publishMessagesReplaced` to use `RealtimeHub.publishSnapshot`. When there is no WebChat Flow subscriber, the expensive `listConversationMessages` is not executed; the native session change notification for Flutter is still issued normally. The new WebChat client continues to obtain the initial state through the existing query API, and the event stream does not originally have replay.

When there are subscribers, they still use the original snapshot content and release path, and keep `messages_replaced` Agreement and order, no second set ACP reducer, event protocol, or retry mechanism. Add-in tests to verify that no subscribers don't read history, have subscribers receive snapshots in order and subsequent events, and stop constructing snapshots after disconnection.

**Limitations: When connecting WebChat, complete history is still constructed, and the shelf-up delay of that scene has not yet been resolved.** This round of savings is only applicable to the non-see. WebChat Subscriber's mobile phone use case.

### Flutter: History extends before the stable origin

The message list uses `CustomScrollView.center` and two inert `SliverList` before and after. Retain the first loading of the earliest row as the stable origin, and the newly loaded old record extends before the origin; the visible original line no longer changes the child node index as a whole because of the 50 prefixes. Remove `jumpTo` compensation based on the total height difference of the estimate.

Bubbles, Markdown, row spacing, left-right margins, bottom occlusion compensation, automatic follow-up and existing rolling physics continue to be reused. The local key of the line and GlobalKey for message navigation retain their respective responsibilities. No new business status or message conversion logic.

This layout is the official pre-historic plug-in bonding method provided by Flutter. [Example of CustomScrollView.center](https://api.flutter.dev/flutter/widgets/CustomScrollView-class.html)

## Measurement results

In addition to the frame maximum and P95, the following table is the median. Units of time ms.

| Project | Before the optimization of 1,000 | After 1,000 optimizations | 10,000 before optimization | After 10,000 optimizations |
| --- | ---: | ---: | ---: | ---: |
| Single-modify save interface back | 933.60 | **19.38** | 22,787.08 | **77.22** |
| 50 additional history: data completion | 48.63 | 39.25 | 42.93 | 32.77 |
| Add a history of 50: Raster completed | 313.64 | **55.67** | 311.49 | **46.70** |
| The Latest 50 Reads and Model Decoding | 58.56 | 54.04 | 51.76 | 48.49 |
| The last 50 reads P95 | 69.54 | 67.40 | 63.09 | 60.09 |
| The deepest page read. | 58.42 | 56.84 | 82.96 | 73.13 |
| Re-read the first screen to Raster in the process | 69.92 | 70.03 | 62.31 | 69.09 |
| Activity TotalTime | 1,484 | 1,453 | 1,427 | 1,495 |
| 3-second process PSS / MiB after cold start | 356.8 | 313.9 | 338.0 | 316.7 |

There is no identifiable improvement in the first screen and cold start. After optimization, the thousand sets still have an outlier high value of a first screen re-read 331.05 ms, which is not eliminated; the results of this round cannot be interpreted as smooth for all operations.

Save 5 times, fix 50 display objects, replace only one object each time, and include MethodChannel, native persistence, and post-write notifications. Both sets of tests were in front of 10,000 sessions, which were consistent with the original test. The original samples after 10,000 sets of optimizations are 84.856, 79.701, 64.061, 77.223, 67.795 ms. This indicator is not pure SQL transaction time.

Paging reads each group after 3 preheating measurements 25 times; 5 controlled additions per group; open each group 5 times; cold start 3 times per group. All cold starts are restored to the correct session and only 50 are loaded. After optimization, a full scan of 20/200 pages, get exactly 1,000 / 10,000 unique messages ID, no duplication, total 1.11 / 13.34 seconds.

Ordinary drag still uses 8 alternating directions, each time 1.8 seconds, and intercepts 200 ms before and after each gesture window. The last thousand / ten thousand valid frames are 1,456 / 1,465, UI P95 is 0.815 / 0.801 ms, and the Raster P95 is 6.375 / 6.425 ms. Here only Flutter working time is recorded, and SurfaceFlinger is not impersonated and finally FPS is presented.

True fast swipe of 10,000 sessions to reuse 24 times ADB gesture: 100 ms swipe, interval 600 ms; the 20th check confirmed that the load was increased from 50 to 100.

| Quickly slide indicators | Before optimization | After optimization |
| --- | ---: | ---: |
| Number of valid frames in the collection window | 2,445 | 2,421 |
| UI P95 | 1.105 ms | 1.392 ms |
| UI Maximum value | **282.842 ms** | **15.155 ms** |
| Raster's maximum | 7.433 ms | 7.479 ms |
| Single frame total time-consuming maximum | 287.090 ms | 20.819 ms |

Reinstall the old Profile package on the same new synthetic data and then install the optimization package, each retesting the same 24 real gestures: the slowest UI frame for the old version is 165.384 ms, and the optimized version is 16.209 ms; it is loaded into 100 pieces. The cross-reexamination also reproduces the differences, with the original results saved in `fling-baseline-repeat.json` and `fling-optimized-repeat.json`.

Another controlled append to 3 pages, and the slowest UI frame dropped from 261.28 ms to 15.44 ms. Page-up peaks have dropped significantly, but 15 ms still exceeds the approximately 8.33 ms frame budget of 120 Hz, and cannot be claimed to have no timeout frame at all.

Retest using the same device, resolution, density, 120 Hz,Flutter 3.47.2 Profile ARM64 AOT;Native dependencies are still debug variants, not complete releases. Optimize the continuous USB charging of the wheel, the battery temperature is about 36.1→36.0°C, and the thermal status is started at 1. The front wheel is about 33.4→36.8°C, so small changes may be affected by the environment and heat state.

## UI and regression verification

- Flutter A full set of 1,247 items passed; 3 items of native `RealtimeHubTest` passed; change the relevant static analysis without problems.
- Add two new reading positions for the front-in-line test: After inserting 50 history, the vertical position error of the same visible text does not exceed 0.5 pixels, and the number of row reconstructions is less than 15. When the original implementation is changed, these two regression tests fail.
- Renewed and passed the navigation check: jump from the back of the origin to the new history, and then return to the latest news, across two negative, positive offset can be Sliver positioned.
- The real machine is installed in the same synthetic session and in the same reading location before and after the Profile package screenshot. In the 1080×2376 screenshot, the top navigation area `(0,130)-(1080,320)` is the same as the main text area `(0,320)-(1080,1900)` pixel by pixel. The animation area such as the status bar time and the input box does not make an equal commitment pixel-by-pixel; the manual check style is consistent with the layout.

## Product

Local `build/performance/2026-09-23-optimized/` Retains measurement scripts and synthetic sample diagnostics and is not included in version control:

- `comparison.json`, `profile-measurements.json`: read, write, paging, scrolling and before and after comparison.
- `fling-measurements.json`, `pagination-confirm.json`, `pagination-timeline.json`: Quickly swipe and pagination frames.
- `cold-measurements.json`: 6 cold starts and memory sampling.
- `before-ui.png`, `after-ui.png`, `ui-comparison.json`: interface comparison.
- `profile_main.dart`, `profile.init.gradle`, `measure.dart`, etc.: temporary profile entry and drive. The operation binds this round of test sessions ID 4, 5, which cannot be applied directly to other databases.

The construction and test entry are consistent with the baseline, and only the temporary entry path is replaced with the above directory; no formal build configuration, signature, database schema, or publishing entry has been changed.

## Recovery

- The original session has been cut back and the test session has been cleaned through the native persistent deletion interface 4, 5, and the synthetic session and its records are both 0.
- The original Debug APK has been restored, and the device installation package SHA-256 is the same as the original package before testing and local: `acf720dbb8ade4acf6b444e8835f5ba82172b3dc316ec22c2851d321bc6cfe5d`.
- After recovery SQLite integrity check is `ok`; it is still 1 original session and 3 original agent records. The entire fields of the session row and the message row are the same as the item-by-item before this round of testing.
- `restore-verification.json` Retain the verification result. A temporary copy of the database and VM connection credentials containing real data has been deleted and this round of ADB forwarding has been removed; no resolution, refresh rate or model settings were adjusted.
- The optimization code is left in the work area, the mobile phone restores the original package according to the test agreement, and the optimized version has not been retained as a daily installation package.
