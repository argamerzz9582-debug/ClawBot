# OpenCode official Web UI access

The OpenCode Web is available via the existing `com.clawbot.agent-web` plug-in, with the "Local Web Interface" and sidebar web menus located in Agent mode. Like Kimi, users can open, view, and stop the corresponding service. The web page is displayed by the system browser.

## Official interface selection

[Official Web Documentation](https://opencode.ai/v2/docs/cli/web/) provides shared background services and foreground `serve` two ways to run. This project uses a front-office service that allows the existing ReTerminal Session to take charge of the process life cycle:

```sh
env -u OPENCODE_PASSWORD -u OPENCODE_SERVER_PASSWORD \
  opencode serve --hostname 127.0.0.1 --port 0
```

Check before starting CLI is at least V2. The process binds to the local random port without enabling the remote tunnel or changing the shared background service settings for OpenCode. The inherited server password variable is cleared only of the process, the official service generates a separate password, and the address and credentials are read from the official boot output.

`opencode pair` Connects to a shared background service. Therefore, the host uses its corresponding [Official `server.pair` API](https://opencode.ai/v2/docs/api/) to create a login link for the current foreground service:

1. The native end sends `POST /api/pair` to the verified native address, using the process's Basic credentials.
2. Use the returned `code` constructs a homologous `/auth/connect/{code}` link and hands it over to the system browser.
3. OpenCode consumes one-time code, sets browser cookies, and goes to the official web UI.

Get new code every time you open; A status query does not create code, and the process is ready and based on a registry link that may have expired. Pair requests disable proxy, redirection, and connection failure to try again, and set timeouts. The credential and login links do not enter the return value of the Flutter, MCP tool result, or plug-in operation. Pairing failure explicitly returns an error and retains the running service for the user to try again.

## Configuration and Ownership

- Continue to use `AgentWebRuntimeManager` and name Reterminal Session `clawbot-web-opencode`, and stop the operation only for this session.
- The model capabilities of Provider, default model, and cache come from existing Dispatch configurations. With the configuration adapter of `AgentConfigAdapterRegistry` multiplexing OpenCode ACP, no configuration conversion rules are added.
- The web configuration is written to `~/.config/opencode/clawbot-web.json` and specified by `OPENCODE_CONFIG`. The official global configuration and MCP/permission setting are still loaded by OpenCode; it does not cover ACP's `opencode.json`.
- The key and custom request header are referenced through the process environment, and the configuration file uses private permissions. When configuring a change in the fingerprint, follow the process substitution behavior of the existing Agent Web Manager.
- The host only handles web processes and browser logins. The existing Conversation → ACP Session → Turn → Item link is still used within the application; the native does not send a conversation via OpenCode HTTP API and does not add a web message reducer.
- The Provider support range follows the existing Agent Web entry: a shared provider that resolves the API key. This Unexpanded Web Process ChatGPT OAuth credential lifecycle.

Plug-in capabilities: `open_opencode_web`, `get_opencode_web_status`, `stop_opencode_web`. The display location, name, and status/stop operations are all declared by the plug-in metadata, and Flutter does not maintain the second service directory.

## Verification

```sh
# JDK 21
./gradlew --no-daemon :app:testDevelopStandardDebugUnitTest \
  --tests 'com.clawbot.ai.plugin.official.agentweb.*'

# The tests above generate non-sensitive fixtures from real production configuration and launch commands.
# After installing @opencode/cli in a temporary directory, run HTTP verification without opening a browser:
node scripts/verify-opencode-web.mjs \
  /absolute/opencode-cli-directory app/build/reports/agent-web
```

2026-10-21 has been verified for real OpenCode 2.0.32 and 2.1.2: front-office startup, authentication requirements, one-time code consumption and regeneration, cookie access, official HTML/JS resources, and real runtime replies through configured Chat Completions, Responses, and Anthropic Provider. Model responses are provided by a local deterministic service that does not use real-account inference.

Unit tests overwrite address validation, pairing failure, prohibited redirection, key not having a host boundary, repeated opening of the multiplexing process, configuration change to replace the process, stop, and Provider model capability mapping. Flutter The test covers the settings page and the sidebar entrance. No browser vision acceptance or Android real-world web operation acceptance was performed.
