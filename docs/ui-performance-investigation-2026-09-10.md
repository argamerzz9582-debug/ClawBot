# Main interface drawer and settings return to drop frame check

> History: This article describes the implementation and measurement of 2026-09-10. As of 2026-10-30, the custom predictive return implementation has been removed; the current page transition and maintenance constraints are shown in the Navigation and Page Motion of `AGENTS.md`. The conclusion of the input box redrawing isolation still applies.

## Environment and scope

- Starting point: local `main`, `9cf2e0bea`; working branch `codex/ui-performance-investigation`.
- Pixel 10 Pro ARM64 The simulator,Android 37.1,1280 × 2856,480 dpi.
- Flutter 3.47.2, actual Android host application, Flutter Profile/AOT, Impeller OpenGLES.
- The emulator was originally rendered using SwiftShader software, with Raster single frames of up to 100–300 ms. This set of data is not used to evaluate application performance. Start later with `-gpu host -no-snapshot-load -no-snapshot-save` and log to confirm that you are using Apple M5.
- Actions include menu/content side slip open drawer, key return, sliding back from the left edge, and model provider, scenario model, appearance return settings, settings return chat.
- The simulator has no actual conversation history; A large number of sessions use another 300 synthetic data for widget diagnosis, not written to the user database.

## Confirmed and repaired: Input box border animation expands the repainting range

`chat_input_area.dart`'s `_composerFlowController` Continuous cycle; `_ComposerFlowBorderPainter` drawn with `repaint` per frame request. The original border does not have its own `RepaintBoundary`, so it will propagate the failure of the drawing to the ancestral boundary of the chat page. The boundary where the input box content already exists only wraps the input content and cannot isolate the border next to it.

This will increase the mapping of the chat main interface, the drawer coverage period, and the chat page when participating in the transition.

This change:

1. Add the independent `RepaintBoundary` outside the border `CustomPaint` to maintain the border animation and appearance.
2. The non-hair glass mode is set to `BackdropFilter.enabled = false` to avoid retaining the background filter layer without blurring effect. The hair glass mode continues to use the original filter.

Regression tests place the actual drawing counter outside the input box, and propel 10 animated frames after the initial layout is stabilized:

| Achieved | Number of cumulative drawings of the stable outer layer | After 10 frames. | New external repainting |
| --- | ---: | ---: | ---: |
| Original `main` | 3 | 13 | 10 |
| This amendment | Base value after stabilization | Same as the base value. | 0 |

The same test failed on the original code and passed after the modification. This proves that the outer repainting caused by the border animation has been eliminated; this does not mean that the problem of all frame drops in the drawer or setting a secondary page has been solved.

## Confirmed, not modified: Session list not virtualized one by one

`HomeDrawer` uses `ListView` to carry a few packets, while each grouping date and session entry is still generated in nested `Column`. The grouped unfolded/folded `Align(heightFactor)` and `Opacity` also retain the subtree.

Loading 300 sessions on the same day in a 360 × 720 container, **300 session titles Widget**, including off-screen entries, was actually mounted. Diagnostic scripts and outputs are saved in the local product directory below.

In addition, Flutter's `DrawerController` removes the drawer tree after complete shutdown, and re-opening triggers the data loading of `HomeDrawer.initState()`; `onDrawerChanged(true)` also requests refresh. Existing memory snapshots can avoid blank loading, but not remounting entire set entries. Multi-session scenarios should prioritize the group expansion state projection into flat parallels, build visible entries with the same inert sliver/list, and merge duplicate load requests.

The change involves the top, timing task parent grouping, folding animation, search, renaming focus and sliding operations, and was not rewritten in this initial investigation.

## Set up the second-level page back: first round 60 Hz simulator check

Settings, model providers, scenario models, appearance, etc. pages end up with `PredictiveBackPage`/`_PredictivePageRoute`, sharing `PredictiveBackRouteMotion` and `PredictiveBackPageTransition`. The settings return chat also use the same routing controller and transition. The current code does not return a different animation time for these two categories.

Shared transitions include full-screen panning, a quarter-width parallax on the underlying page, overall transparency at the bottom, black masks, and squircle cropping of motion pages. Content complexity and synthesis paths are the next focus, but the existence of these components alone cannot identify the root cause.

The key return in the profile sample is usually very light; the gesture returns with the Raster spike. The model provider of the original code returns the sample, UI peak 1.36 ms, Raster peak 53.73 ms; the corresponding `SurfaceFrame::Submit` is 53.53 ms, indicating that the frame is most of the time in the render commit stage and cannot be attributed to the Dart page reconstruction.

The same left-edge gesture sample after repairing the border is as follows. Each window starts at 850 ms for issuing adb operations, including gesture initiation, drag, hand leasing, and possible still frames; these values are not the FPS baseline for pure transition frames.

| Return to path | UI Peak (MS) | Raster Peak (MS) |
| --- | ---: | ---: |
| Scene Model → Setting | 1.01 | 27.75 |
| Model Provider → Settings | 1.34 | 28.65 |
| Appearance → Setup | 1.42 | 33.00 |
| Set Up → Chat | 1.51 | 32.56 |

There is no stable reproduction on this simulator of the difference that "most secondary pages return significantly more cards, and the settings return to chat is always smooth". The OpenGLES commit/emulator shows that the tempo fluctuations will also enter the Raster time, so it is not claimed by two rounds of peak changes how much FPS this change has increased.

The first round of 60 Hz environment does not verify the difference in 60/120 frames on the user device. Subsequent real machine recording and 120 Hz comparison found the following frame scheduling problems.

## Resurced and repaired: Back gesture frame drawing of still page

Provided by the user[Performance report](https://omarea.com/pvp.html#/fps?id=1789050972641930)Recording equipment RMX5200,Android 16 the application. 0.6.2.1Overall average 75.7 FPSMaximum of 120. FPS.Repeated drag/unscrew the first half of the recording screen, "Agent Mode → Setup", floating window about 60 FPS; the second half drags "Settings → Chat" and the floating window reaches 120 FPS.

The recording decoding gets 1,203 frames. At the top of the page, in the lateral strip of the escap-rate window, the first 0–4.2 second has the same 259/505 frame as the previous frame, and only 12/480 frames in 5–9 seconds are approximately the same (the average absolute difference in grayscale < 0.5/255). This rough check includes pauses and gestures, but there are differences in the rhythm of the actual picture movement; the video nominal `r_frame_rate=240` cannot be used as an application of the actual frame rate.

After changing the `hw.lcd.vsync` and runtime refresh rate of the same simulator to 120 Hz, temporarily record the time the system returns to Dart in the Profile/AOT package, and control the "date the next frame in advance during drag" by switching only for local diagnosis. The same package, the same page, the same 2.5 seconds to drag the right edge, take the adb command to start after the fixed window of 0.3-2.2 seconds:

| Path / Laboratory | Frequency of progress callback | Flutter Frame frequency | Median frame spacing | UI median working |
| --- | ---: | ---: | ---: | ---: |
| Agent Mode → Settings, Original Scheduling | 113.7 Hz | 57.4 FPS | 16.72 ms | 0.22 ms |
| Agent Mode → Setup, make an appointment in advance | 117.4 Hz | 103.2 FPS | 8.36 ms | 0.31 ms |
| Setup → Chat, Original Scheduler | 112.6 Hz | 92.6 FPS | 8.86 ms | 0.66 ms |
| Set up → Chat, make an appointment in advance | 116.8 Hz | 93.7 FPS | 8.53 ms | 0.43 ms |

Under the original schedule, the secondary page has received a progress of nearly 120 Hz, and the work of UI is also much lower than 8.33 ms, but only once every two vsync draws one frame. Gestures to update the routing controller through the platform channel; when the finger drags, the controller does not run the animation itself, and the static settings page relies on receiving the progress before requesting drawing, and there is a frame-scheduling. The continuous border animation of the chat page has been in continuous booking frames, so there are no identical 60 FPS steps. This step is eliminated by booking the next frame in advance, and support scheduling is the reason for this difference.

The official implementation is located at `PredictiveBackRouteMotion`: using `SchedulerBinding.scheduleFrameCallback` to continuously book the next frame when starting to drag; gestures are submitted, cancelled, and the reservation is cancelled when the route is destroyed, and the renewal is stopped when the route loses its current page identity. The original routing controller continues to occupy the exclusive page position, and the animation after the hand is loose is taken over by the original controller. Temporary sampling points and diagnostic switches have been removed.

The new test validates that the still page is still booking frames between two progress messages, and the page position does not change on its own; there was no backback of frames after cancellation, submission and destruction. The test failed on the original implementation and passed after repair. With a total of 26 tests for existing rechap gestures, continuous return, interception return, and drawer interaction, the modified file static analysis passed, and the formal repair of the Profile APK was successfully built.

After removing the diagnostic code, the official Profile package has been installed back to the emulator. Under the same window Agent mode, the model provider returns respectively 80.0 / 87.4 FPSMedian frame spacing 9.02 / 8.55 ms, there are still simulator rendering fluctuations, but no longer fixed frame-in-frame. The 1-second still setting window after the last return is completed is recorded to 0 frames, confirming that there is no continuous idling. Simulator resolution, saved AVD configuration, and refresh rate preferences are all restored after diagnosis.

Limitations: This is Flutter out of the frame count, can not be directly equivalent to the SurfaceFlinger final number of frames. The 1280 × 2856 simulator still has a median overhead of about 9–10 ms under a high brush, and has not yet stabilized to 120 FPS; additional samples that reduce runtime resolution overlap with the build and are not used for conclusions. After repair, it is still necessary to retest with the same gestures and tools on the user's RMX5200, and it cannot be claimed that the real machine has been restored to 120 frames.

This round of video strip analysis, original timeline, temporary diagnostic source code, and regression failure record are located at `build/performance/2026-09-10-device/` and are not included in version control.

## Verification and reproduction

- The original Debug Android APK was built.
- Original and modified Profile Android APK built by; the modified Profile package is installed in the emulator.
- Enter the box, chat side slip drawer, and 51 tests that predictably return.
- The modification involves the passage of the Dart file and the test static analysis.
- `git diff --check` by passing.

The local original timeline, VM Service acquisition script, drawing count test output, 300 session diagnostic scripts, and the temporary Gradle Profile configuration are located at `build/performance/2026-09-10/` (not included in version control).

Profile build using temporary init script, multiplexing debug signature, and native debug dependencies; Flutter uses AOT/Profile according to the build type named `profile`. No need to change the release signature configuration:

```sh
./gradlew -I build/performance/2026-09-10/clawbot-profile.init.gradle \
  :app:assembleDevelopStandardProfile \
  -Ptarget=lib/main_standard.dart -Ptarget-platform=android-arm64

cd ui
flutter test --no-pub \
  test/features/home/pages/command_overlay/widgets/chat_input_area_test.dart \
  test/features/home/pages/chat/chat_content_swipe_drawer_test.dart \
  test/widgets/predictive_back_gesture_wrapper_test.dart
```

`clawbot-vm.dart` collects `Flutter.Frame` and Dart/Embedder time lines through the VM service. The VM service address changes every time it starts, and should be read from the emulator `flutter` log and set up adb forward. The gesture coordinates in the parameters must also be confirmed by layout or screenshot. `detail` turns on additional Widget/RenderObject tracking, which cannot be compared directly to the performance percentage of a run that does not turn on the detailed track. The VM timeline is a ring buffer, and a longer detailed sampling may only retain the end event; the frame event is collected separately.
