# Security policy

## Reporting a vulnerability

Report security issues privately through **GitHub → Security →
Advisories → Report a vulnerability** in this repository (or open a
private security advisory). Do not file public issues for vulnerabilities.

Please include:

- the affected component (app, worker, workflow, bridge, webchat, …)
- reproduction steps or a proof of concept
- impact assessment (what an attacker gains)

You should receive an acknowledgement within a few business days. Confirmed
issues are fixed before the next release and credited in the advisory unless
you prefer to remain anonymous.

## Supported versions

Security fixes land on `main` and are shipped in the latest published
release. Older APK releases are not patched; update through the in-app
update flow or the latest GitHub release.

## Built-in controls

The repository carries these security controls (audit items in parentheses):

- **CI supply chain** — workflows pin every GitHub Action to a full commit
  SHA, gitleaks scans every pull request including forks, and the codex bot
  workflow requires an explicit maintainer-approval label plus a read-only
  sandbox before touching untrusted issue/PR text (P0-1, P2-15).
- **Credentials at rest** — tokens (MCP admin, Codex bridge, Remote MCP
  bearer/auth headers) are stored fail-closed in the Android Keystore via
  `com.clawbot.ai.baselib.util.AppSecretStore`; credential preference files
  are excluded from Android auto-backup and device-transfer rules (P1-7).
- **Debug surface** — all seven exported debug receivers require a
  per-install secret readable only through `adb run-as com.clawbot.ai`
  (P1-6).
- **File operations** — workspace moves reject identical/overlapping paths
  and use atomic moves with verified fallback (P1-4); MCP inbox writes are
  size-capped, indexed, and reconciled on startup (P2-11).
- **Web surface** — userscript storage is bound to per-injection session
  tokens validated natively (P1-3); data-URL downloads require a fresh user
  gesture, size caps, and quota enforcement (P2-10); LAN decisions use the
  socket peer address, never forwarded headers (P2-13).
- **Worker VLM proxy** — caller token required before the server key is
  attached, per-caller rate/quota limits, and a CORS origin allowlist with
  no wildcard (P1-5).
- **Update integrity** — release APKs verify SHA-256, size, package name,
  and versionCode before cache reuse or install, and purge corrupt files
  (P2-12).
- **Release gates** — lint runs with `abortOnError = true`, release
  assembly fails if secret-like values appear in generated BuildConfig, and
  unit tests gate release artifacts in CI and the local release script
  (P2-14).

## Secret handling rules for contributors

- Never commit API keys, tokens, or passwords. Pre-commit, gitleaks, and
  CI scanning will reject them.
- Production secrets come from CI secrets, `~/.gradle/gradle.properties`,
  or runtime configuration — not from this repository.
- Release APKs must not compile API keys into `BuildConfig`; the
  `check*BuildConfigSecrets` task enforces this on every release variant.
