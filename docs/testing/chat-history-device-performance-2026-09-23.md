# Long Chat Real Machine Performance Test: 2026-09-22 to 23 days

> This article retains the pre-optimized baseline. The subsequent repair and retest results of the same machine are found in [Long chat performance optimization and real machine retesting](chat-history-optimization-2026-09-23.md).

**Conclusion: The first screen paging and ordinary scrolling performance are still good, but the long chat performance problem has not yet been solved. The actual quick swipe to trigger the page when it appears 282.8 the MS Flutter UI The frame; only one change message has been saved in 10,000 history, and it takes 22.79 to save the interface to return to the median.**

This round of measurements is currently implemented, without modifying the business code, nor doing the same condition A/B test before and after the migration. Therefore, the following results cannot be explained as a relative increase in the previous version.

## Environment and data

- The code is `afcdc1962`; apply `com.clawbot.ai`, 0.6.3 / versionCode 16.
- Real machine: PJD110, SM8650, Android 16; the system display mode is 120 Hz.
- Actual rendering resolution 1080 × 2376, 480 dpi; physical panel 1440 × 3168. Retain the user's existing resolution and refresh rate settings.
- Flutter 3.47.2, Profile / ARM64 AOT, APK contains `libapp.so`, without `kernel_blob.bin`. Native dependencies follow the debug variant and are confused without opening the release; it is not a complete release package.
- The user explicitly allows temporary overwriting of the Profile package and the end of the recovery of the original Debug package. The initial package is exactly the same as the SHA-256 of the local Debug APK and confirms that the class and database schema 19 that contain the migration.
- Initially there is only one real session and three stored records. Two separate synthetic sessions were built, each with 1,000/10,000 messages. Half for questions, half for Markdown answers with headings, 16 body, bold, inline code, and list; write with the existing Flutter service with the native persistence interface without sending a model prompt.
- Tested during USB charging, the battery temperature rises from about 33.4°C to the end of 36.8°C; the system thermal status changes from 0 to the end of 1. The sample order is not randomized, and it is faster to judge the scale with small numerical differences.

The Profile entry only registers the VM Service diagnostic extension locally `build/performance/2026-09-22-device/profile_main.dart` and then launches the original application; pages, layouts, themes, and message components all follow the production code. Extensions are used to invoke existing data services, record FrameTiming, and operate this round of compositing sessions in a limited manner.

Flutter The official recommendation is to measure performance in real machine Profile mode, and Debug data cannot replace publishing performance. The main values for this report are from the Profile package. [Flutter Performance analysis instructions](https://docs.flutter.dev/perf/ui-performance)

## Measurement results

The following table is median, in addition to special instructions.

| Project | 1,000 years of history | 10,000 years of history |
| --- | ---: | ---: |
| Read the latest 50: service calls to display model decoding completed | 58.56 ms | 51.76 ms |
| Read the latest 50: P95 | 69.54 ms | 63.09 ms |
| The deepest page is 50: offset 950 / 9,950 | 58.42 ms | 82.96 ms |
| Re-read the first screen in the process to the first update after Raster | 69.92 ms | 62.31 ms |
| Add history 50: Data reading completed | 48.63 ms | 42.93 ms |
| Add history 50: by updating Raster | 313.64 ms | 311.49 ms |
| Single change message save interface back | **933.60 ms** | **22,787.08 ms** |
| Process cold start: Android activity TotalTime | 1,484 ms | 1,427 ms |
| 3 seconds of sampling after cold start: Process PSS | 356.8 MiB | 338.0 MiB |
| Number of messages actually loaded after cold start recovery | 50 | 50 |

Methods and boundaries:

- The paging reads 3 times after 3 preheatings per set and samples, including platform channels, Kotlin/Room, message conversion, and Dart display model decoding, **Not pure SQL query time**.. P95 Takes a sample of `floor((n - 1) × 0.95)` after sorting.
- The first screen re-reads each group 5 times, calls the existing `loadConversation(preferInMemory: false)`, and uses the existing process and the hot data cache; there is no drawer to choose animation. The 1,000-set group had an abnormally high value of 326.10 ms and was not deleted.
- Add history 5 times per group and call the existing `loadMoreMessages()`; with a timestamp of FrameTiming, the wait time for the return batch is not counted into the Raster time.
- Save each set of 5 times; hold a fixed 50 display objects, replace one of them each time, and the rest of the objects remain unchanged. Complete an untimed commit first, and the subsequent increment goes to the existing `saveConversationMessages`. When **Timing contains work such as synchronous broadcast after native writing, which is not equal to Room The matter is time-consuming.** is tested, the foreground is 10,000 sessions, and the foreground matching conditions of the two write groups are different, and the algorithm complexity cannot be quantified by two groups of ratios alone.
- Cold start each group 3 times, save the target, then force-stop and start MainActivity. No data is cleared. `am start -W` is the activity startup indicator, not the same as the user click to chat all readable. Check the current session and 50 first-screen data after each startup.
- PSS is a fixed-time point sampling, not a memory spike, not a long-term leak test. The memory after scanning all of the history cannot be mixed with the cold start sample.
- The full scan reads 20/200 pages each, and gets exactly 1,000 / 10,000 unique messages ID without duplication; total time-consuming 1.15 / 13.42 Seconds.

## Scrolling and turning pages to get to Cutton

Ordinary drag each group 8 times, each time 1.8 seconds, alternating direction; take the middle part of each command window and exclude 200 ms before and after. Flutter FrameTiming is collected, and the same group is enabled with the Dart/Embedder/GC time line.

| Project | 1,000 years of history | 10,000 years of history |
| --- | ---: | ---: |
| Number of validly sampled frames | 1,454 | 1,455 |
| Flutter out of the frame rhythm | Approximately 120 Hz | Approximately 120 Hz |
| UI working P95 / Max. | 0.84 / 2.29 ms | 0.82 / 1.64 ms |
| Raster Work P95 / Max. | 6.79 / 8.67 ms | 6.82 / 8.44 ms |

This set of normal drags does not touch the paging boundary, indicating that the regular scrolling overhead of loaded content is small. The frame rhythm is calculated by the buildStart timestamp of Flutter, **Not the SurfaceFlinger finally renders FPS**. The native Perfetto probe did not obtain a sample of the application FrameTimeline for Flutter SurfaceView, so no gfxinfo of the host View was treated as a Flutter frame drop rate. [SurfaceView Restrictions for Perfetto FrameTimeline](https://perfetto.dev/docs/data-sources/frametimeline)

This followed 24 real ADB times in 10,000 sessions, each with a 100 ms, interval of 600 ms. At the 20th inspection, the loaded message increased from 50 to 100, confirming that the historical page of the interface really triggered:

- Collected 2,445 frames; UI works P95 1.11 ms, but **Maximum value 282.84 ms**.
- The corresponding slowest frame total time 287.09 ms; the maximum value of Raster is only 7.43 ms.
- Another controlled page-turn retest occurred with a UI frame of about 240–261 ms; in the timeline `LAYOUT (root)` da 243.74 ms, `FINALIZE TREE` up to 39.76 ms. A previous diagnosis also recorded a layout of about 295 ms.

Therefore, the ordinary rolling low P95 will mask the visible pause of the paging boundary. It has been located in the Flutter layout/tree update phase, and has not yet been sampled or fixed by specific widget CPUs to prove which control is caused by A/B. The CPU sampling interface is closed in the package, based on the FrameTiming and Dart/Embedder timelines, rather than the function sampling results.

## Confirmed write path issues

`ConversationHistoryService` does only pass the change message to the native, but there is the following synchronized waiting chain before the native save return:

```text
AssistsCoreManager.replaceConversationMessages
  -> ConversationDomainService.replaceConversationMessages
  -> historyRepository.replaceThreadMessagesFromUiSnapshot
  -> publishMessagesReplaced
  -> listConversationMessages (read the full history)
  -> RealtimeHub.publish("messages_replaced", full message list)
  -> FlutterChatSyncBridge notification
  -> MethodChannel return
```

`ConversationDomainService.kt:623` reads full messages without conditional judgment. `AgentConversationHistoryRepository.kt:518` starts to get the entire session in 16 loops per page. Even if you only update one this time, you will go through that path. This round does not connect to the WebChat client.

The 5 times of 10,000 pieces are saved for 21.36, 23.88, 21.70, 22.85, 22.79 seconds; 1,000 are 0.93, 0.91, 0.94, 0.92, 0.95 seconds. The above code path and measured together illustrate: reducing Dart serialization does not eliminate the full end-to-end historical work. Each native step has not been split separately, so it is not claimed that all 22.79 seconds are consumed by a single SQL.

Subsequent optimizations should prioritize eliminating full historical readback in the saved ACK path, retaining the existing ACP life cycle and WebChat synchronization semantics; then repair the layout recalculation before the history insertion, and retest with the same fast sliding scene.

## Recovery and product

- Recovered original Debug APK, SHA-256:`acf720dbb8ade4acf6b444e8835f5ba82172b3dc316ec22c2851d321bc6cfe5d` is the same as before testing.
- Synthetic sessions first delete logical archive/hide through UI, and then completely clean up through the existing native persistent deletion interface; the corresponding test hidden references have also been removed.
- Database review: Restores 1 original session, 3 original records, and synthetic records 0. The original message has been unmodified or lost; the application history returns to normal to supplement the Agent logo and the historical card display metadata, so it is not claimed that the entire database is the same by byte.
- No changes to user resolution, density, refresh rate, model settings, or real message text. Return to the original conversation.

Local sampling, temporary entry and drive are all in `build/performance/2026-09-22-device/` and are not included in version control:

- `profile-measurements.json`: paging, opening, ordinary drag FrameTiming, incremental preservation.
- `cold-measurements.json`: 6 cold starts and PSS.
- `pagination-confirm.json`, `pagination-timeline.json`: Controlled page frame and timeline.
- `fling-measurements.json`: True fast swipe and number of loads.
- `restore-verification.json`: Restores package check and data integrity review.
- `profile_main.dart`, `profile.init.gradle`, `measure.dart`, `pagination.dart`, `fling.dart`, `cold.py`: this round measurement code; the session ID and the cleaning range bind the current round of synthetic data and cannot be used directly in other databases.

Temporary copies of the database, initial screenshots, and VM connection credentials with real chat content are deleted after review; the report only preserves the diagnostic products of aggregated data and synthetic samples.
