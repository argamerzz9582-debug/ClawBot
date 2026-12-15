# Environmental detection link repair (2026-09-06)

## Borders and behavior

Modifications along with the existing "EnvironmentSetupLogic → EmbeddedTerminalSetupManager → SpecialPermission → TermuxSettingPage" do not involve the ACP life cycle, configuration cache, or additional retry.

- `ready=true`: Detection confirmation is available; `false`: The detection confirmation is not ready; `null`: Failure to detect or failure to return results. Keep this distinction across native/Flutter boundaries and do not turn the unknown into missing.
- A single component is detected in a separate shell subprocess. The version command first checks the exit status and then intercepts the first line; failure returns ERROR and other components continue. The basic cdD detection failure still terminates the entire request.
- Parsing the reserved empty version field, and also accepting the last empty version of the upstream overall trim; unknown state does not imperse missing.
- When the overall detection fails, the page shows a detection error, does not show the misleading 0/14, and does not select the installation; the individual unknown is not selected. The confirmed missing items are still optional, and only the selected components are required to be valid before installation, so as to avoid unrelated exceptions to block the installation.
- Each refresh re-read does not last the cache detection result. The page request number and distribution identity collectively reject the old result; the distribution read also has a failure boundary, and no drop-down refresh is initiated during the switchover.

## Back to Coverage

Native `EnvironmentSetupLogicTest.inventory*`: Empty version and state resolution, failure exit code and subsequent component continuation, Bad substitution, empty output success, basic cwd failure to maintain failure.

Flutter Page/Service test: the overall detection failure is not complete, only the missing optional, the old distribution success and exception are discarded, the same release repeated refresh, the failure refresh recovery, the switch cancellation / failure rollback, the unknown field does not force false.

This round does not have APK installed or the real machine acceptance; automated testing does not represent installation acceptance on real distributions.

## Results of implementation

- Gradle native orientation test: 4 passes, including true `/bin/sh` execution; Android The main code and test code are compiled.
- Flutter Page and service testing: 11 passes.
- The change involves Dart file analysis without problem, `git diff --check` passed.
- Native first-round use cases are intercepted by a basic check because macOS does not have `/root`; the fixture only simulates the directory inspection after re-running, while the individual test basic inspection failure will still be terminated, and the production inspection will not be weakened.
