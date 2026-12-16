# Agent Version Detection and OpenCode V2

The Agent mode page provides "Check for Updates", a single "Upgrade", and "All Upgrades."Current version from selected terminal environment CLI's `--version` The latest version comes from npm The light weight. `dist-tags` The interface. The inspection results, the check time and the reason for the failure are cached according to Ubuntu / Alpine respectively; open the page read-only cache and do not automatically download or install. When the terminal is not ready, it does not install rootfs for version detection.

## Owner of Version and Installation

- `acp/agents.json` Continue to declare the installation package, fixed version, ready to revise and install the script.
- `ManagedAgentUpdates` is only responsible for package version comparison and query; `AcpAgentProfileStore` Saves the version information, and the ACP health update does not overwrite it.
- `AgentRuntimeManager` Host Management Interface `agent/checkUpdates` Return to Belt `packageVersion` The existing catalogue. This method is not sent to the ACP agent.
- Single and batch upgrades are multiplefused `agent/prepare(force=true)`. Flutter Service serial queues, which continue after leaving the set page, one failure will not prevent other queuing items.
- Install the terminal environment when the binding initiates the operation; after switching the environment during the queue, the old queue is not installed in the new environment.
- After completing the installation, re-run the CLI version detection, and do not treat the latest version of the query directly as the installed version. The started ACP process continues to use the original session, and the new program takes effect on the next start.

These are package management and do not add ACP sessions, Turn, end-state events, or retry paths. Conversation → ACP Session → Turn → The owner of the item remains unchanged.

`@latest` CLI query release channel; the existing fixed version of the ACP adapter continues to be fixed. The fixed version project shows "versions are managed by apps" and upstream versions, without bypassing the directory declaration to upgrade to the unadembled version. No downgrade than the target updated local version, no installation items are not included in the "all upgrades".

## OpenCode V2 migration

The installation package is changed to `@opencode/cli@latest`, and the start command is still the official `opencode acp`.

The shared installation script prepares V2 in temporary npm prefix, and rootfs is selected `@opencode/cli-linux-arm64` or `@opencode/cli-linux-arm64-musl`. Verify the actual binary version before removing the old `opencode-ai` and releasing a new installation, avoiding sharing the `opencode` command leading to npm `EEXIST`. Download, loader, or version check without replacing the old command when it fails.

First installed in `~/.config/opencode/` to retain `opencode.json.pre-v2.bak`, `opencode.jsonc.pre-v2.bak`; subsequent upgrades do not cover existing backups.

The configuration adapter only migrates the tube `clawbot` Provider:

- Use the V2 `providers`, `package`, `settings`, `headers`, `body`, `capabilities`, and variants arrays.
- Chat Completions, Responses, and Anthropic OpenCode Native compatible provider.
- Retain the user's other Provider, MCP, permissions, policies, and Agent configurations, and read the portion of the V1 format by the OpenCode official compatibility layer.
- Existing V2 providers take precedence over old configurations of the same name; transfer of the percecipts, etc. The configuration that cannot be parsed will report an error and will not be covered as an empty configuration.
- The check runtime was indeed migrated before writing to the V2 configuration, avoiding the old V1 executable read V2 configuration.

The official V1 plug-in implementation needs to be adapted separately according to the OpenCode plug-in migration guide; the package installer does not rewrite the user plug-in source code.

## Verification

```sh
# Kotlin / catalog / configuration tests: use JDK 21 because ReTerminal targets Java 21.
./gradlew --no-daemon :app:testDevelopStandardDebugUnitTest

cd ui
flutter test test/services/agent_runtime_service_test.dart \
  test/features/home/pages/agent/agent_mode_setting_page_test.dart \
  test/features/home/pages/agent/agent_updates_test.dart
cd ..
node --test scripts/opencode-install-shell.test.mjs

# Install @opencode/cli into a disposable directory. Generate production
# config fixtures with AgentAdapterCatalogTest before running the real CLI.
node scripts/verify-installed-harness-adapters.mjs \
  /absolute/disposable-cli-directory app/build/reports/harness-adapters open-code
```

2026-10-20 Verified the three Provider protocols with the true OpenCode 2.0.32 validation of the three Provider protocols ACP initialize, session/new, configuration options, session/prompt, text updates, and official PromptResponse; the configuration is generated through the official V2 JSON Schema. Also replace the platform package name with macOS native package, run the full npm V1 1.18.29 → V2 2.0.32 migration and V2 reinstallation, confirm the npm directory registration and original configuration backup. Ubuntu / Alpine ARM64 The platform selection and failure retention is overwritten by the shell regression; this is not equivalent to Android real machine installation acceptance.

References: [CC Switch](https://github.com/farion1231/cc-switch), [OpenCode V2 installation](https://opencode.ai/v2/docs/), [V1 Migration](https://opencode.ai/v2/docs/migrate-v1/), [V2 Provider](https://opencode.ai/v2/docs/providers/), [V2 ACP](https://opencode.ai/v2/docs/cli/acp/).
