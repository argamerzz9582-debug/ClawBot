# Chat, long text and subagent performance fixes: 2026-11-17

Fixes focused on existing ACP event projections, immutable messages, and text display owner: reduce the frequency of cumulative text display updates; reuse of frozen message nodes; avoid duplication of JSON encoding and full page reconstruction; repair the square complexity of bold scan; let the large backlog of text catch up and stop the ticker, fix the ticker to restart the clock.

## Same-size-off results and boundaries

The device is RMX5200 / Android 17 / ARM64. The application package is 0.7.0.5 and the baseline code is `91742663b`; development branch `codex/investigate-subagent-performance`. The formal test uses the independent package `com.clawbot.ai.runtimeperf`, Flutter 3.47.2 Profile AOT, native debug, and the system thermal status is recorded as 0 during the measurement. The refresh rate changes with the system policy, and the original data is retained for each round of display refreshRate; the table does not infer FPS.

| Measurements (median in each round) | Before the amendment | After the final modification | Change |
|---|---:|---:|---:|
| Cumulative 1000 tool progress: reducer synchronization | 1265.22 ms | 311.37 ms | -75.4% |
| 1000 tool progress: projection synchronization work | 4073.44 ms | 1409.89 ms | -65.4% |
| 1000 tool progress: Life cycle/end of save | 10.40 s | 7.89 s | -24.2% |
| 1000 tool progress: UI build P95 | 3.44 ms | 2.39 ms | -30.5% |
| 51400 Character Streaming Reply: Projection Synchronization | 45.73 ms | 56.28 ms | +23.1% |
| 51400 Character Streaming Reply: Life Cycle/End of Save | 26.50 s | 13.70 s | -48.3% |
| 51400 Character Stream reply: UI build P95 | 321.31 ms | 158.76 ms | -50.6% |

The tool is entered in 1000 progress, 4 children, 256 characters each time, and 5ms in interval. End of retention of 1008 tool events. The text input is 200 times, each 256 characters plus line break, and the interval is 10ms, for a total of 51400 UTF-16 characters. 3 rounds per set of real pages, this probe session is cleaned between wheels; isolated reducer is 1 preheating and 5 samples per scene. CPU profiler/timeline is only used for individual diagnosis and is not mixed into the formal table.

`Simultaneous work` is the chronograph interval wall clock and not equal to the sampling CPU time. Lifecycle time spans include producer intervals, official PromptResponse, and persistence, and are not the same as the completion time of all text animations. FrameTiming is the working time of Flutter build/raster, not the final render of FPS or click delay. The final long text still has the entire paragraph layout overframe budget, and it cannot be claimed that all long messages reach 60/120 FPS.

Each round checks the current ChatPage, Conversation, runtime, list data using the same owner, the first item must actually appear in the visible list; `handled:true` Not as evidence of success. The front and rear text SHA is consistent (`24cae999d1020365fd41ac8e233e90dbe01a4c8fff27b3e7923569c58924bc5f`) and the tool SHA/1008 is also consistent. The complete distribution, P99, maximum values, and rotational raw data are rigorously verified and retained by `scripts/performance/chat-runtime/summarize.py`.

A/B Two APK use the same native source code (including this round of snapshot merge), so the table only quantifies the Flutter change; the percentage in the table cannot be used to represent the gain of native merge or the entire release APK. The impact of devices, caches, thermal states, and test order is still there, with smaller differences not making speed-up conclusions.

## Positioning evidence

- [SQL] Official package true four worker tasks: early 20.02s trace main thread Running 11.468s, about 2–12 seconds 309–327 agentsRuntimeEvents; late 19.975s trace Main thread Running 14.843s. Excludes the 75 platform scheduling intervals for repeating begin to 2.361–15.099s, with an average of 6.122s. These asynchronous waiting intervals are not CPU time and cannot be added directly.
- [Dart CPU] Cumulative tool event isolated Message freezing chain in 6,388 samples in the diagnostic 45.44 % i nclusive; nested shares such as merge, JSON, etc. cannot be added. The final model only trusts the immutable set it has, and the external unmodifiable shell is still fully copied.
- [Dart CPU] Long text field 5s, 4471 samples in `_streamingBoldRanges` inclusive 4064 (90.9%). Every time the old code finds a marker, it rescans the remaining suffix of another marker that does not exist. Now keep the next index and depletion of each marker, closing, escape, and Unicode semantics are consistent.
- [Dart CPU] In the middle packet after the scan, the paragraph layout becomes the remaining hot spot; the layout leaf for the valid window 11179 sample is 58.81%. It explains why you can't use the thousand-fold micro-reference of a pure scanning function as an app's thousand-fold speed.
- [GAP] Insufficient coverage of Perfetto's Flutter SurfaceView FrameTimelineperf samples were initially not available with callstack, and were subsequently supplemented by the independent Profile's Dart CPU samples. There is no card death according to the low frame of the still page, and no leakage or OOM according to the high allocation.

Android Flutter's UI/platform thread merges so that the Dart calculation may also appear on the main thread with the same name of the package, and cannot be attributed to Kotlin by thread name alone. [Flutter Structure Description](https://docs.flutter.dev/resources/architectural-overview)

## Change and Life Cycle

- `AgentLlmClient` Consolidate accumulated snapshots within an existing request by 50ms, and preserve the first snapshot and the reasoning/tool boundary; normal end/failure retention is ultimately received. Undo propagate to the existing emission worker, discard the pending, and test to ensure that the content is not sent late after the request is over. The total tool/reasoning queue is still not strictly bound, and it is not claimed that all queues have eliminated the backlog.
- `SubagentDispatcher` Reverse the last non-empty thinking line, cache the original blank regular.
- `ChatMessageModel` uses private immutable Map/List node sharing; reducer reads existing typed nodes and removes duplicate structures that are discarded. The routing classification no longer repeatedly generates the details JSON, and finally upsert still filters the replay and saves it completely.
- The tool progress level notifier; the pending input, end-state, session/turn control is still refreshed by the existing owner. Asynchronous input reply is written back to the original runtime, and the draft after the session is logged is retained.
- Ordinary short replies retain the original typing rhythm; the large backlog uses the existing ticker to catch up, and the full text is stopped after the full text is displayed; restart the ticker reset the clock and keep the small piece of credit. No Agent status, second reducer, protocol, retry, or terminal events have been added.

The final attempt at the large text visual cache/80ms merge did not yield a steady real machine gain, was withdrawn, and did not mix the experiment into the final code or table. The text is revealed to maintain a complete continuous prefix; the virtual clock test covers 50,000 words, emoji, substitutions, reboots, and 100,000 bold content.

## Long history, verification and device status

The independent synthetic library generates 1000/10000 history, and the real page first screen only loads 50; the page callback has been extended to 100/150/200. The three callbacks of the middle Profile package contain the next frame 30.85/28.33/58.91ms, and the read/page code is consistent with the final version, without speeding up. Automatic touch injection does not achieve reliable scrolling displacement, so no touch scrolling is reported FPS Or take the zero sample frame as if it were passed. Related Flutter True Page/History tests continue to cover paging, retention status, and navigation.

- Flutter Total: 2290 items passed (finally retained production code); the last 2299 items of the cache experiment do not act as an increment of the final function.
- app JVM/Robolectric Total: 1649 items, failure 0, error 0, skip 0.
- New growth text/clock focused Test and message/history/input request regression; python Aggregates Validation 8 items passed.
- ARM64 standard Debug APK is built through; static analysis has no error, and the repository still has warning/info. `git diff --check` by passing.

The official package signature is different from the native debug signature, the official package is not overwritten or uninstalled, and no official database or copy provider credentials are exported. The two synthetic mission records in the formal package are reserved for review; the rest of the data, fixeds, is located in the independent test package. The standalone package and the current round of VM forwarding have been cleaned and returned to the official app. Fixes are delivered in the development branch, and the round is not pushed to the remote.

## Replication and product

See also [Resurrection statement](../scripts/performance/chat-runtime/README.md). The final use of the freeze input and the original result ignore the directory `build/performance/chat-runtime/run-20261117-final-verified/` on the machine; baseline/probe/shared-native is consistent with the production source code SHA check. baseline APK is reviewed by the same source code/probe/native hash, and the metadata is saved. Exexploratory rounds that have not previously been verified by visibility/turn admission and subsequent unreserved experimental packages are not included in the final table.

The original official package trace, CPU samples, micro-base and rerunable SQL in `build/performance/2026-11-17-agent-jank/`, the main files are `early-native-analysis.md`, `late-and-dart-analysis.md`, `release-subagent-early.perfetto-trace`, `release-subagent-long-late.perfetto-trace`, `live-long-text-cpu.json`.

```sql
-- Run against the release-package trace loaded in trace_processor.
SELECT t.name, t.is_main_thread, SUM(s.dur) / 1e6 AS cpu_ms
FROM sched_slice AS s
JOIN thread AS t USING (utid)
JOIN process AS p USING (upid)
WHERE p.name = 'com.clawbot.ai' AND s.dur > 0
GROUP BY t.utid
ORDER BY cpu_ms DESC;
```

This query gets early/late main thread running time; the full filter SQL and sample window calculations that the queue waits for are found in the two analysis files above.
