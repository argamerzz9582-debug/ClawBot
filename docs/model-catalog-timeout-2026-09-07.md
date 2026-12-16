# Mobile phone model directory time-out repair

## Evidence

Users reported that refreshing the remote model list on the phone's model Provider page failed. Logs at 09:09:01 and 09:09:14 on 2026-09-07 both show SocketTimeoutException in Http2Stream.takeHeaders / HttpController.fetchProviderModels. The Provider being edited was an existing credentialed LLMTHU profile with baseUrl https://llmapi.paratera.com; no keys or bindings were changed.

The code creates OkHttpClient for each directory request, and the read timeout is implicitly 10 seconds. Computer without authentication and endpoint diagnosis received about 0.56 seconds and 10.44 seconds received 401; this only means that the response wait may be more than 10 seconds, and it does not prove that the phone is wrong, nor is it sufficient to assert that HTTP/2 is necessarily incompatible.

## Modifications

- The directory requests to reuse the existing Provider connection pool and use 60 seconds to read and wait for a limited amount of time; do not add model data caches, auto-retry, or auto-change addresses.
- Use the use to close.
- The SocketTimeoutException is mapped to provider_request_timeout, and the page shows waiting for timeout instead of a general configuration failure.
- Slow directory response regression increased from 5 to 12 seconds, covering the old implicit read timeout.

## Verification

- HttpControllerCustomHeadersTest 3, AgentRuntimeErrorSupportTest 15 items passed, slow response test actually waited 12 seconds to succeed.
- Flutter agent_runtime_service_test 58 is approved.
- APK was successfully built, SHA256 fae862cafa621e83c0236dec316b07253bb07b1f9150d4f2ca46335c5f0f3d98, 09:15:47 install -r installed to b49f281b, retain the data.
- After the phone opens the model to select the trigger pull, 09:17:14 is interrupted by another round of PACKAGE UPDATED installation (system exit-info confirmation), not a proven application crash; equipment is being coordinated. The update did not have acceptance conclusions.

### The final verification of the real machine

- After coordinating other tasks to stop the real machine operation, enter the LLMTHU model provider page at around 09:24, and the remote loading shows "95 models in total".
- Then click the remote pull button on the page, and the list displays "95 models in total" again after the loading process, without showing a failure to refresh. Complete the first entry and manual repeat pull of two actual network acceptance; there is no modification of the key, address, or chat model binding, and no chat message is sent.
- Final acceptance uses 09:17 another task built from a shared work tree and covers the installed package; the task confirms that this directory is retained for timeout changes. It is not the same hash of 09:15 APK above, and cannot be mixed with the same build evidence.
- The CC 403 "The current login certificate cannot access the model interface" appears on the phone at the same time, and the task responsible for the problem has been synchronized, and the model directory request is timed out of time; the success of the directory pull does not mean that the CC official Provider permissions issue has been fixed.
