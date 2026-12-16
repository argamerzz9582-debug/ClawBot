# Chat with ACP reducer Real machine performance reproduction

Fixed independent package `com.clawbot.ai.runtimeperf`, does not cover the official package, does not read the official database, does not send model requests. Profile is Flutter ARM64 AOT + native debug, and the value cannot be used as a complete release package performance. All controls are extended through opt-in VM Service, and the entry does not register for the official application.

`prepare.py` Exports baseline `ui/lib` from the specified Git commit to copy after from the current workspace, adding exactly the same probe. Export only the Flutter source code; native, dependent, and assets share the current checkout and cannot be used to compare native changes. manifest Save each lib file and probe SHA-256. The result of APK/ is generated without overwriting and the new output directory needs to be refrozen.

```sh
BENCH=scripts/performance/chat-runtime
OUT=build/performance/chat-runtime/run-20261117
export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
DART="$(dirname "$(command -v flutter)")/cache/dart-sdk/bin/dart"
python3 "$BENCH/prepare.py" --output "$OUT" --baseline HEAD
python3 "$BENCH/build.py" --output "$OUT" --variant baseline
python3 "$BENCH/build.py" --output "$OUT" --variant after
```

Build non-access equipment; the following actions are performed only on authorized devices. The installer checks APK application ID, native debuggable, AOT `libapp.so` and rejects JIT `kernel_blob.bin`. It can be explicitly built/installed with `--mode debug`, which must be reported separately.

```sh
python3 "$BENCH/install.py" --device "$DEVICE" --output "$OUT" \
  --apk "$OUT/baseline/runtimeperf.apk" --apkanalyzer "$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/apkanalyzer"
adb -s "$DEVICE" shell am force-stop com.clawbot.ai.runtimeperf
adb -s "$DEVICE" shell am start -W -n com.clawbot.ai.runtimeperf/com.clawbot.ai.activity.MainActivity --ez enable-dart-profiling true
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT"
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --device "$DEVICE" --output "$OUT" --label baseline --samples 5 --warmups 1
```

Replace after APK to restart the separate package, reconnect, and then use `--label after` to measure. It is recommended to finally reinstall the baseline with `--label baseline_repeat` cross-reexamination. Record the temperature/thermal status/refresh rate, maintain the same equipment conditions, and do not operate the phone at the same time when measuring.

The default suite performs 1000 synthetic `session/update`, four children, and one parent tool for production `AgentEventReducer` and production `ChatConversationRuntimeState`. The final tool completed and the official PromptResponse were projected into the same reducer. There is no private agent protocol or second reducer. Each batch of timing includes only synchronized reducer calls; event-loop yield between batches and clamps is counted in wall time. Does not include event generation, platform channels, persistence, real page layout, or network, so isolated reducer speed cannot be called the overall app speed.

- `short`: A cumulative snapshot of short content; `long`: The growing cumulative text of each child; `tools`: The progress of the tool that needs to be retained continues to grow.
- `--events`(1..10000), `--batch`(1.1000), `--workers` (1..8), `--history-rows` (0.10000) can control the load.
- Each batch of `workUs` / `reductionWorkUs` is a clock time-consuming, **Not sampling CPU time**. for simultaneous calls.
- `semanticSha256` Compare the final status/tool identity/subagentEvents, excluding non-determined information such as running timestamps; it must be consistent before and after.
- `timerGapsUs` is the actual interval between the main isolate 10ms Timer, **Not frame time or input delay**.
- `FrameTiming` is Flutter build/raster/total span, not SurfaceFlinger renders FPS. Do not judge Caton based on the number of frames on the still page.

Long conversations use production ConversationService/HistoryService to generate fixed 1000/10000 synthetic messages. The created ID is recorded only in this separate package, with the `runtime_perf_history_v1_` key; the seed is written to be re-recoverable without changing the real data. Open Go to real GoRouter/ChatPage, by default only load the first screen, `loadMore` calls the paging callback of the current real list. Do not measure 10,000 storage history, mistakenly think of all 10,000 pre-loaded as ordinary open scenes.

```sh
# Every --params value is a string; --variant must match the installed APK.
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --device "$DEVICE" --output "$OUT" --variant baseline --params '{"op":"seed","count":"10000"}'
# Replace params in sequence with:
# {"op":"open","count":"10000"}
# {"op":"startCapture"}
# Perform a real ADB swipe over the observed list area, or invoke {"op":"loadMore"} separately
# {"op":"result"}   (--label scroll_baseline --save true retains the JSON)
# {"op":"state"}
# {"op":"home"}
# {"op":"cleanup"}  (deletes only the two synthetic conversations recorded by this probe)
```

result waits for 1100ms to receive Profile batch FrameTiming, so it contains a tail still window, and the original timestamp is reserved for cropping according to the actual operating window. The long-diable loading results can be interpreted in conjunction with Perfetto's scheduling/frame timeline and Dart CPU samples; P95 cannot cover the maximum frame of the page. VM tokens are only saved in `vm-connection-private.json` of mode 0600 and should not be submitted or displayed. Upon completion:

```sh
python3 "$BENCH/connect.py" --device "$DEVICE" --output "$OUT" --disconnect
```

The created separate package can be uninstalled to clean up the synthetic data; do not unload the official package.

## Real ChatPage Stream Load

`streamStart` in an independent package. `text` / `tools` Create and remember dedicated synthetic agent sessions separately, without reusing or rewriting the long historical seeds above. Reserve the identity via `beginAcpTurn`/`bindAcpSession` of the existing coordinator, and then enter the official `session/update`. Text scene transmission increment `agent_message_chunk`; the tool scene transmits a parent tool, four child started/progress/completed events. Each round uses the new session/turn/item ID to avoid recovery of the process or toggle APK after the collision is historic. The end uniform call `applyAcpPromptResponse(end_turn)`, which waits for the commit by saving the owner via the existing. Ultimately SHA contains only defined text/card semantics. This path includes production coordinator, persistence, real ChatPage, and layout drawing; does not include native EventChannel, real agent processes, and networks.

The local fixture does not have a turn admission for the provider, and the host update must use the same turn identity reserved for `beginAcpTurn`; The other provider turn that is not accepted by the formal admission is properly isolated by the reducer, and `handled=true` does not prove that a message projection has occurred. The probe checks conversation/mode/agent from the production Agent catalog to the built-in assistant, and the ConversationManager getters and visible ChatMessageList that are exposed through ChatPage before opening/starting, and whether they reference the same runtime.messages. The first updated real frame must find the corresponding text or toolCallId in the visible list, otherwise it is wrong to throw it; in the end, you need to find the result message and pass the PromptResponse. `streamStatus.visibleProjectionVerified` is true before it is suitable for cutting back to the home test background. The result `valid` must be true, driving the rejection of invalid stream results. `state.visibleOwner` only outputs the route path, identity, quantity, and source object matching flag, and does not output the message text.

```sh
"$DART" --packages=ui/.dart_tool/package_config.json "$BENCH/driver.dart" \
  --device "$DEVICE" --output "$OUT" --variant baseline --label baseline_stream_text \
  --params '{"op":"streamStart","kind":"text","events":"500","intervalMs":"20","payloadChars":"128"}' \
  --wait-stream true --save true
```

Instead of `kind=tools` to measure the progress of the tool; supports `workers=1..8`, the default 500 events for two scenarios, the 20ms interval, and the 128-character payload. The interval waits from the completion of a projection, so this is the actual event rhythm affected by the main isolate processing power, and cannot be claimed by the fixed frequency of the background producer. The result is reserved for each start time and synchronized apply call time-consuming; `emittedEvents` Only the number of text/degressions requested, the tool life cycle event is counted separately. The parameter limit is events 10000, payloadChars 32768, and events ×payloadChars do not exceed 8Mi characters, avoiding unbounded fixture allocation. `--wait-stream true` will wait for the generation to complete, and then get FrameTiming/Timer capture; in the result, `startUs..projectionEndUs` defines the flow window, and `throughPersistenceUs` also includes official completion and historical preservation, which should not be mixed with pure rendering time.

When `--wait-stream` is not taken, start returns immediately. After that, you can call:

- `{"op":"streamStatus"}`: Read the number of fixtures sent and the responding state of the owning runtime.
- `{"op":"home"}`: Leave the chat page; the fixture continues to enter, verify background projection and persistence.
- `{"op":"streamOpen"}`: Reopen the current fixture session; it can be specified kind.
- `{"op":"streamStop"}`: Interrupts the fixture Wait, stops the synthetic input, and ends with the official projection of `PromptResponse(cancelled)`.
- `{"op":"result"}`: Waits for FrameTiming to be delivered in batch and return the current capture.

This is a factorless agent process, and VM stop is verified by unresulting projection; true UI Stop → native `session/cancel` should still be verified in the official Agent scenario, and cannot be claimed to have the native untransmission. Cleanup will first stop the dedicated session of the fixture and then delete the probe record.

## CPU stack and VM timeline

Driven support `--cpu-profile true` / `--timeline true` with above. `--wait-stream` The regular reducer suite or `--observe-ms 20000` The combination. observe records 20 seconds FrameTiming/Timer, while allowing another terminal to perform the real ADB operation of the observed coordinates. The timer window uses the clock of `getVMTimelineMicros`; it is necessary to export a known history window to transmit `--time-origin-us` and `--time-extent-us`. Each label file is written only once:

- `LABEL-cpu-samples.json`: The full VM `getCpuSamples` returns, including the function table and the original sampling stack.
- `LABEL-cpuprofile.json`: The same batch of samples converted to the Chrome CPU profile (the stack direction has been converted to root→leaf, the rank is -1 when the line is unknown).
- `LABEL-timeline.json`: VM timeline for selected window.
- `LABEL-diagnostics.json`: sample state, number of samples, period and window; without evidence.

The timeline only opens Dart/Embedder/GC by default, can be specified with `--timeline-streams Dart,Embedder,GC`, and restore the previous stream setting after the end. Do not mix the enabled timeline with data that does not have a timeline of the same A/B condition. CPU profiler If disabled/unavailable only records the diagnostic status, does not automatically change VM flags, does not write fake CPU stacks, or claims that the sampling is successful. `getFlagList` only saves two items, profiler/profile_period. If you need to restart the standalone package to enable sampling, you can start the parameter using the current Flutter Android (end the old independent process first):

```sh
adb -s "$DEVICE" shell am force-stop com.clawbot.ai.runtimeperf
adb -s "$DEVICE" shell am start -W \
  -n com.clawbot.ai.runtimeperf/com.clawbot.ai.activity.MainActivity \
  --ez enable-dart-profiling true
```

Then reconnect; in the end, the availability is still judged by whether the RPC actually returns the sample. This parameter is from the present. Flutter SDK's Android The startup implementation does not replace the Debug measurement with a profile, nor does it modify the official package. The sample contains the main isolate; the native/kernel CPU still needs independent evidence from Perfetto.

If the application pre-built FlutterEngine ignores the activity profiling extras, it can be explicitly transmitted to `--cpu-profile true --enable-profiler true`. The driver first reads and retains the original `profiler` value, and only calls the official `vm.setFlag('profiler', 'true')` when it can be reliably read; restore the original value in final. The RPC results that are turned on and restored are saved to diagnostics. Never change the profiler flag without this explicit option; it does not change `profile_period`. This option modifies only the VM settings during the current measurement period of the independent process, without rebuilding APK. If the service refuses to open, it still only reports unavailable/disabled and does not claim to have obtained the CPU stack.

## Aggregate effective A/B measurement

```sh
python3 "$BENCH/summarize.py" --output "$OUT"
# Summarize only a fully captured baseline; no after file is required:
python3 "$BENCH/summarize.py" --output "$OUT" --before-only --summary-file baseline-only-summary.json
python3 -m unittest discover -s scripts/performance/chat-runtime -p 'test_summarize.py' -v
```

By default, read `baseline_clean-results.json` / `after_clean-results.json`, require complete=true of isolated suite, discard warmup, and then group by short/long/tools. The number of set parameters, final semantic SHA, and reserved events must be consistent. `--before-label` / `--after-label` can specify other labels. UI Default read `baseline_stream_{tools,text}_{1,2,3}-results.json` with the corresponding after file; available `--before-stream-prefix` / `--after-stream-prefix` and `--stream-samples` Adjust the prefix and number of wheels. All required inputs must be complete and valid, exit when missing/invalid, and no partial A/B numbers will be released.

UI must pass visibleProjectionVerified, valid, final message, official PromptResponse, page/runtime/list cohabitation and completion of the status check; The number of events that the tool retains must be equal to the number of progress events + two life-cycle events per worker. updateWorkUs and updateTimesUs must be covered for each isile event. Press `[stream.startUs, stream.projectionEndUs)` to filter buildStart for FrameTiming, excluding the standing frame before and after the inflow. Calculate the total work, wall, frame P95/P99/max, and then the median of each round; JSON also retains the distribution by frame and the indicator by frame, and the two statistical weights are different. The percentage uses sorted `floor((n-1)*p)` without interpolation. The Timer interval can only be aggregated by full capture (including the tail), not input delay or frame time. summary JSON By default, new `summary.json` is created, and the existing file is not overwritten; stdout outputs a short Markdown table. The aggregator reads only the specified results and workspace manifests, does not read the VM private connection file, and does not modify the original result.

## Fixed A/B input

The official control of 2026-11-17 closes the CPU profiler/timeline, and each isolated scene is preheated + 5 samples; the real page is set 3 times, and the round calls first the synthetic session of `cleanup` to clean up the probe.

- tools: `streamStart kind=tools events=1000 intervalMs=5 payloadChars=256 workers=4`, which must eventually retain 1008 events.
- text:`streamStart kind=text events=200 intervalMs=10 payloadChars=256 workers=4`, a total of 51,400 UTF-16 characters (including newline).
- Each round of `--wait-stream true --save true` must use the same probe and fixture parameters before and after, and then verify the complete data and visible owner by `summarize.py`.
- `wallUs` to the official PromptResponse and the end of this round of persistence, including producer intervals; it is not the same as the end of the text animation. Text out integrity and stop ticker is verified by independent widget regression and real machine tail check.
- CPU samples/timeline Another open diagnostic wheel, do not mix the above no profiler time-consuming table. A new round of changes must be refrozen after; when retaining baseline APK, you should check the SHA of baseline/probe/shared-native, and cannot override the old result as posing as the same version.
