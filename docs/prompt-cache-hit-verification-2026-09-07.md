# Cache hit survey records (retracted trials)

> Current status: The following is a historical test record, which does not mean final implementation. Subsequent keyless requests also hit the cache, about 99% hit and the shutdown inference still appeared about 16 seconds of waiting, can not be determined that the lack of cache key is the root cause of the overall delay. The new VerifiedPromptCacheSupport registry, configuration invalid hook, and DebugProviderLatencyProbe have been removed to preserve the original request compatibility filter. The debugging operations and capacity storage tests described below are not in the final normal build. The final repair scope and delay evidence are shown in [Launch of a delayed investigation](chat-start-latency-2026-09-07.md).

## Tested evidence

Mobile phone b49f281b The currently configured OpenAI compatible Provider (GLM-)5.1The last two real requests were approximately 35 seconds apart, and the system message and tool definitions were aligned with the existing message prefix, but the sender did not `prompt_cache_key` Return of the service. `cached_tokens=0`.An earlier request hit 8192 and these three requests spanning 44 minutes could not be used as continuous caching experiments.

The same phone, the same interface, the same model and the fixed privacy of about 13k token prefix, sequential execution without key, key, no key, key; two times with a key, the same randomized experimental key is used. Four times are HTTP 200:

|Request|Send to complete ms|Response head ms|prompt tokens|cached tokens|
|---|---:|---:|---:|---:|
|No key 1|201|8419|12959|0|
|Key 1|51|1864|12959|12928|
|No key 2|49|3357|12952|0|
|Key 2|50|10943|12959|12928|

There are two keys that hit about 99.8%, and no keys are hit twice. The current interface accepts and effectively uses the field. There is still a 10.9 second wait in the high hit, indicating that repairing cache regression cannot eliminate all upstream first packet delays.

The final installation package was successful four times: no key 0/12952 (11.37 seconds), key 12928/12959 (3.31 seconds), no key 12928/12959 (6.14 seconds), there is a key 12928/12952 (4.99 seconds). The server has an automatic cache that cannot attribute all unscrupled or start-up delays to the lack of cache keys. The round returns `cacheKeySupportVerified=true`, which currently holds a record of the ability of the phone.

## Scope of Defects and Repairs

On September 6, to resolve HTTP400 for another interface rejecting unknown fields, the compatibility policy removed the top layer `prompt_cache_key` of all third-party Chat Completions. This default protection is necessary, but the lack of capability coverage of the verified support interface accidentally hurts the current service provider.

Follow `ProviderRequestCapabilities` and the original request construction portal: the official OpenAI to maintain support; third parties only keep the field only for the explicit successful verification record of the endpoint + model. The unverified interface still filters the field and does not increase the retransmission after the request fails. Verify metadata persistence and do not detect the network before each sending; clean up the endpoint's old verification record when you modify the route, protocol, authentication, or remove configuration.

The explicit `cache_compare` of `DebugProviderLatencyProbe` is verified using the synthetic prefix. Only two key requests are successful and return the actual hit, during which the Provider configuration has not changed, the ability to record. The ordinary request follows the installation range of `PromptCacheKeyStore` + conversationId stable key, does not use the experimental random key, does not change the life cycle and history of ACP session/turn/item.

## Verification

New capacity storage tests override default rejection, persistent re-reading, model and endpoint isolation, configuration failure; request constructs and ACP/SSE lifecycle regression tests and debug APK build results are also found in this validation log.

`/tmp/oob-cache-fix-validation.log`: 137 tests passed, the build was successful. After completing the import/replacement failure, `/tmp/oob-cache-fix-final.log`: Capability Storage 3, cache key 2, Provider configuration 10 items passed, and finally APK was successfully built and installed to b49f281b. Then the user reports that each message is still slow, and the life cycle investigation continues; cache fixation is not evidence that the overall delay problem has been resolved.

References: [ACP prompt turn](https://agentclientprotocol.com/protocol/v1/prompt-turn), [GLM context caching](https://docs.z.ai/guides/capabilities/cache). The above table is a measurement of the actual configuration gateway, and the original GLM cache cannot be described as an alternative to the gateway capability measurement.
