# Open the dialog list drop frame: build repair on demand

User feedback: Open the conversation list and drop the frame. This round is positioned on the first page drawer list, not extending the conclusion to all pages or all drop frame sources.

Residency: The existing `HomeDrawer` widget test injects 300 synthetic sessions on the same day. The first screen before the repair actually mounted 300 `ConversationSlidable`, `lessThan(30)` assertion failed. The sub-item of the outer ListView is the entire set of columns, and the inner screen is all built and laid out; the folding height animation also retains the entire subtree.

Fixes the existing HomeDrawer grouping and navigation owner: Unified CustomScrollView, grouping uses SliverMainAxisGroup, and regular, top-down, timing subsessions are built by SliverList.builder in the visible range; search using the same builder. When folding, the text of the group is removed from the sliver, and the title, count, indentation, and expansion state are retained for persistence. The original whole body height/transparency animation was removed to avoid the entire history of the folding animation layout. The session line adds threadKey to the widget key. No query protocol, Agent life cycle, or added cache.

## Executable return

```sh
cd ui
flutter test --no-pub test/features/home/widgets/home_drawer_test.dart test/features/home/widgets/home_drawer_plugin_market_test.dart
flutter test --no-pub
```

Add `large conversation list builds only viewport rows`: 300 first screen mounted less than 30 lines, the last line is not mounted in advance; scroll to Section 300 and visible and still mount less than 30 lines. The scheduled grouping test is changed to operate CustomScrollView, keeping the last line up to the assertion. 20 targeted tests passed, and a total of 1,187 items passed. Static analysis without errors, retention of pre-fixed `_conversationRelativeTimeLabel` did not use the warning.

## Equipment Evidence and Borders

0.6.2.2(14) debug APK built, `adb install -r` passed, uncleared data. The emulator emulator-45562: Open the drawer, turn off the reopening, force-stop/after restart, and confirm the presence of the Archive/New conversation portal via UIAutomator. The device contains only a small number of history and does not measure large historical frame time; the debug package function check cannot be used as evidence of improved frame rate. Structured results and APK hash See [verification.json](artifacts/drawer-lazy-20260908/verification.json).

**Authentication of the standby machine**: The frame time of profile/release repeatedly opened, swiped, folded, and restarted under the same historical amount of the user device has not yet been measured. Image preloading, runtime notification, and database list loading may be other performance sources, which are not identified as the root cause and are not blindly modified together.
