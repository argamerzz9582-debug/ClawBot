# Contributing to ClawBot

Thanks for helping improve ClawBot. This document covers the practical
workflow: environment, branches, tests, and what CI expects before a pull
request can merge.

## Development environment

| Tool | Version |
| --- | --- |
| JDK | 21 |
| Flutter | 3.50.1 |
| Node.js | 22.x (repo tooling, workers, webchat) |
| pnpm | see `PNPM_VERSION` in `.github/workflows/ci.yml` |

Android flavor/build-type combinations use `developStandard` for local
development and `productionStandard` for release artifacts. Task names like
`assembleDevelopDebug` do not exist — always qualify with the flavor, e.g.
`./gradlew assembleDevelopStandardDebug` or
`./gradlew assembleProductionStandardRelease`.

## Making changes

1. Fork and branch from `main`.
2. Keep the `com.clawbot.ai` package namespace and English-first UI strings.
   Do not reintroduce legacy package names or raw Chinese UI strings; paired
   CJK strings that already exist (for example `完成`, `[附件]`, WeChat labels)
   must stay intact.
3. Every security guard needs a unit test (TDD): atomic moves, credential
   storage, authentication/rate limits, integrity checks, and upstream
   ports all ship with tests.
4. Run the relevant local suites before opening a PR:

```bash
node --test scripts/*.test.mjs          # repo contract tests
node --test tools/codex-bridge/server.test.mjs
node --test workers/app-update-worker/worker.test.mjs
cd ui && flutter analyze && flutter test
./gradlew testDevelopStandardDebugUnitTest   # app + module unit tests
```

Java/Gradle and Flutter builds run in CI; if you cannot run them locally,
cite the CI run in your pull request.

## Continuous integration

`.github/workflows/ci.yml` runs on every pull request, including forks:

- gitleaks secret scan (all PRs, fork PRs included)
- `scripts/*.test.mjs`, webchat, pi-acp, and codex-bridge auth suites
- Android unit tests for `app`, `baselib`, `assists`, `androidgui`,
  `uikit`, and `clawbot-flow-android` (plus ReTerminal's fdroid flavor)
- Flutter tests, analyze, and a debug APK build

Release builds (`.github/workflows/release.yml` and
`scripts/build-local-release.sh`) additionally gate on
`:app:testProductionStandardReleaseUnitTest`, a BuildConfig secret check
(`check*BuildConfigSecrets`), and lint with `abortOnError = true`.

## Pull requests

- One logical change per PR; security fixes should reference the audit item
  they close.
- Do not weaken existing tests to make a change pass.
- Never commit credentials. Keys are provided through Gradle properties,
  CI secrets, or runtime configuration — never compiled into release
  artifacts.
- Maintainer approval labels are required before any workflow may act on
  untrusted issue/PR text (see `.github/workflows/codex-bot.yml`).

## Reporting security issues

Please read [SECURITY.md](SECURITY.md) and report vulnerabilities privately
through GitHub Security Advisories rather than public issues.
