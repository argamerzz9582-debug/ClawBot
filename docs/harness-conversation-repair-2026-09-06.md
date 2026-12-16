# Harness Dialogue Repair and Acceptance (in progress)

## Confirmed Failures and Modifications

- CC's local protocol label checks the multi-protocol gateway by mistake. This judgment has been removed; use the original configuration adapter, do not search for addresses, do not switch providers, do not disguise the OpenAI interface as Anthropic.
- When changing the model with Provider, Flutter disconnects the process, and the native save scene binding fails again at runtime. The collaborative task has been changed to an existing session/config interface, and the same provider only changes the model without failure; the explicit provider switch is still going to the original failure boundary.
- The official option values for OpenCode and DSH are different from the original model ID. The existing Harness adapter increases the option to match, OpenCode only matches the tube clawbot prefix, and the DSH only accepts the unique matching binary combination value; retain the model's own namespace. Apply to session initial configuration and explicit model selection without adding a new life cycle.
- The model list 401 is shown as 0/no model. Shared error handling increases the authentication failure category, and the page retains errors without displaying an empty list at the same time.
- Preset service providers only have default addresses, and no credentials will be automatically detected. At the user request, only presets that hide unequipped credentials in the selection list and do not remove configuration or add keys; existing credentials, custom anonymous connections are not affected by this rule.

## Real cell phone diagnosis

The device b49f281b/PJE110. Read-only debug query Shows the current binding debug-llmthu-glm / GLM-5.1 with a stored key; preset DeepSeek, Mimo, Kimi, MiniMax, and no key. No export or replacement credentials.

debug-only `verify_bound_provider` Use existing bindings within the phone process and check via existing HttpController:

| Request for agreement | Results |
| --- | --- |
| Chat Completions | HTTP 200 / OK |
| Responses | HTTP 200 / OK |
| Anthropic | Software caused connection abort, no HTTP status |

This is a real service provider request, not a complete Harness acceptance. Previously, the upstream authentication error of Codex GLM-4.5-Air could not infer that the current GLM-5.1 key failed.

## Automated verification

- Error handling 14 items, configuration adapter 52 passes, including cross-Harness model option testing.
- Flutter service/selector/run-time 65 items passed; subsequently hide the preset version of the selector 8 through; A combination of 26 items containing the chat architecture passed.
- Real local official CLI complete initialize, session/new, configuration, prompt, official end response to 12 combinations of existing configuration fixtures; use local deterministic responses, non-real account inference, and non-Android tools to execute.
- CLI List of evidence:`/var/folders/c_/3hg5mxq55td06p3tvmnrb5l00000gn/T/oob-acp-matrix-KEFnfy`.

## Not completed yet

The latest Debug APK has been built and installed with `install -r` to b49f281b, retaining user data. SHA256:`659a15766c0884a260364331c71168a7d7074d52960da68c212cdd56c460f2a7`.The mobile phone UI has handed over the acceptance of the collaborative task to avoid concurrent operation.

The same package has been installed to emulator-5556. With the real UI opening Model & settings → Model, the list hides five unconfigured pre-consured providers, and still shows two already configured providers. Read-only configuration queries confirm that five preset configurations are still there and no deletions. The current Provider actually pulls back 95 models (this proves that the directory is loaded, and does not mean that each model can reason). After the load is complete, the current card is expanded and the second Provider is moved to the bottom of the screen. After closing the current card, confirm that the second item is still displayed.

The final package is changed by the Harness real machine model, continuous dialogue, terminal long task and restart acceptance; CC's actual Anthropic request outage still requires true Harness evidence. The above-mentioned partial passages shall not be completed in full.
