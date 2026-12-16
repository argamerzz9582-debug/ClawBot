# Life cycle modification Flutter / WebChat regression

2026-09-09, the execution entrance in the integration tree reuse maintenance:

```sh
FLUTTER_BIN=/tmp/oob-flutter-3.47.2/bin/flutter bash scripts/test-agent-runtime.sh --skip-gradle --offline
```

The entire script exit code 0:

- Flutter:**720 to pass**.Covers Agent reducer, session coordination and switching, cancellation/off, configuration, bullet return, history display, tool cards, and more.
- WebChat:**12 to pass**.Then typecheck and production build.
- The entry is repeated with Node 88 and Python 53, all of which pass. These are the last round of reruns for existing use cases and should not add to the claim that different tests are added.

This round does not execute Gradle, Real Provider, or other Harness CLI; no browser acceptance was used. Native 708 items and the real GLM-5.1 result belongs to [Previous round of independent implementation](integrated-native-current-20260909.md) and cannot be spliced into a full-time operation.

Evidence `artifacts/integrated-ui-current-20260909/` Retains summary logs, commands, original log hashes, and range descriptions. The exact execution list is maintained by `scripts/test-agent-runtime.sh`. No new frameworks or product modifications have been added.

Automation UI test and WebChat construction does not represent the acceptance of true machine operation; other Harness cell phone operations, DSH isolation, and precise concomittance timing remain unfinished. **To be verified by the real machine, the overall goal is not completed.**
