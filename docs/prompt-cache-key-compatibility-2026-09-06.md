# Chat Completions Optional Cache Field Compatibility Repair

User screenshot: `chat completion stream request failed(400): Unknown request field: prompt_cache_key`.

Reason: Ordinary Chat Completions export transmission optional OpenAI field, only DeepSeek dedicated export filter, unknown compatibility service may strictly reject the field.

Fix Existing Request Exports with ProviderRequestCapabilities and HttpController: Added default false supportsChatPromptCacheKey;Only the field is reserved for the official OpenAI HTTPS root/v1 address. Other Chat Completions connections remove the top layer prompt_cache_key before sending. Retain the local identity in the original request for dosage attribution, do not modify messages, tool parameters, keys, or ACP lifetimes, and do not add failed retry. This round does not change the existing behavior of the Responses, does not increase the configuration page.

Validation: HttpControllerResponsesTest 24 items, HttpController DeepSeekTest 7 items, HttpAgentLlmClientTest 30 items, a total of 61 items passed. The new test covers streaming/non-streaming, third-party/local/missing addresses, camouflage OpenAI domain names, nested tool parameter names where the field is not deleted, and official OpenAI reserved fields. Compilation cache post-conflict compiler fallback completion, Gradle finally BUILD SUCCESSFUL.

This repair package has not been installed or retested on the screenshot corresponding service provider. The mobile phone has active tasks and does not interrupt the installation; the test pass is not equal to the acceptance of the original session real machine.
