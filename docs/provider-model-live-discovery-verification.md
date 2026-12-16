# Provider Model Selection: Real-time Query Verification

## User behavior

- The regular chat and Agent input bars provide a separate service provider/model entry, and the ACP session parameters still use the original entry.
- The selector is displayed immediately; after reading the configured Provider, each requests the model directory in parallel. Failure can be retryed separately.
- Release search results after the destruction of the bomb layer; re-open the request. The requested late result does not update the bullet layer that has been closed.
- Flutter No longer persists in the remote model directory, nor does it fall back on the old directory as a failure.
- The service provider configuration, manual model and user selection bindings are still persistent. The missing model in the directory no longer clears the session overwriting configuration.
- Agent configures the page to use the same real-time selector. The Provider settings page displays the configuration and pulls the directory, and retains the original refresh button.

## Verification (2026-09-06)

- 116 related Flutter tests passed, covering model services, real-time selectors, Provider/Scenario/Agent settings, ACP parameters, and input bar.
- New regression coverage: does not persist in the remote directory, the old directory will not be resurrected, hand-filled configuration reserved; one can still choose another when the request is pending; retry alone; reopening the re-request; late after closing in response.
- `:app:assembleDevelopStandardDebug -Ptarget=lib/main_standard.dart` was successfully constructed.
- APK was installed to `emulator-5556` successfully. The Agent input bar can open a list of multiple providers directly. When the device directory request fails, the provider-by-price is displayed, and the original model GLM-5.1 is maintained.
- This record does not claim to have verified authentication and actual model responses from all service providers on the verified device; the network success path is tested and validated by components with an independent response.

The old cache test of the remote directory is replaced with a contract change; applicable tests such as user configuration, model metadata, editing save, request version binding, etc., continue to be retained or updated as real-time requests.
