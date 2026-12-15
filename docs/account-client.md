# ClawBot Account client

This layer is responsible for connecting ClawBot and `clawbot-account`, which is currently located in `baselib/account`.

## Current process

```text
"My → Account & AI service" screen
          │
          ▼
AccountRepository
  ├─ Register, sign in/out, reset/change password, delete account
  ├─ View/revoke signed-in devices and view platform usage
  ├─ Automatically refresh expired access tokens
  ├─ Read or change platform / BYOK mode
  └─ Fetch platform-available text models with the user JWT
          │
          ├─ AccountApiClient ──HTTPS──> clawbot-account
          └─ PlatformModelApiClient ──HTTPS──> Branded model gateway /v1/models

Account access/refresh tokens ──> Encrypted Android Keystore storage
User's model API keys        ──> Existing on-device model configuration
```

The account server only receives the option of `platform` or `byok`, and does not receive the user's own model API Key.

## Service address

`develop` The version and `production` The official version uses the account brand domain name by default:

```properties
CLAWBOT_BASE_URL=https://account.omnimind.com.cn
```

This default value can still be overwritten with the same name build property when packaged to switch the deployment environment. The reverse proxy is responsible for forwarding `/v1/auth/*` and `/v1/me/*` to the internal account service. Do not configure the real internal address of New API on the client.

## Na Cloud Space

Hosted Na's mobile phone local history is also isolated by account and Cloud portal. Lists, paging, full-text reads, and exports check the account prefixes of the existing Conversation/ACP session, exit or change the corresponding display cache after exiting or changing the number, and do not delete the history. Re-login to the original account can be restored; verified that userId is encrypted with the login certificate, so that logged in can view your cache offline after the process restarts. Ordinary local and BYOK conversations maintain the original behavior. Na records that cannot be proven to be attribution before the upgrade remain on the local machine, but are not automatically assigned to the next logged-in user.

`CLAWBOT_CLOUD_URL` specifies the HTTPS entry of the Cloud, with the default value `https://na.omnimind.com.cn`. `cloud.omnimind.com.cn` is still used for the existing New API/image service, do not replace it with the address. The official mode uses the current account login credentials, and users do not need to fill in the container address or access token. The first use is checked by `GET /v1/cloud/workspace` to check the space, and if necessary, call `POST /v1/cloud/workspace/claim` with an empty request body; authorization, quota, and execution readiness are all determined by the server, and only `executionAvailable=true` accesses `/v1/cloud/na/api/*`.

Na reuses the encryption Token storage and refreshes the lock with `AccountRepository`. Refresh close to expiration, read back to 401 Refresh retry at most once, send tasks and file write without automatic replay. Connect to context Fixed account and login sub-, after exiting or changing the account to reject the old request result; session bindings distinguish both service portals and accounts to prevent old sessions from being sent to new accounts. This round of isolation is in the history of the Na session; the regular local Agent, BYOK configuration, and other device data still use the original device-level behavior.

The debug package can explicitly switch independent test services; the instance token for this mode is only saved within the process, and the formal package does not display the entry. The official service for debugging and build is only allowed to do so. `127.0.0.1` or `::1`'s HTTP Back to the address. The public domain name, certificate, forwarding and service side execution switch still need to be deployed separately, and the client access does not automatically open the production account, and the disk or memory quota will not be converted into the model quota.

## Interfaces that have been connected

- `POST /v1/auth/email-codes`
- `POST /v1/auth/register`
- `POST /v1/auth/login`
- `POST /v1/auth/refresh`
- `POST /v1/auth/logout`
- `POST /v1/auth/password-reset`
- `GET /v1/me`
- `DELETE /v1/me`
- `PUT /v1/me/password`
- `GET /v1/me/sessions`
- `DELETE /v1/me/sessions/{session_id}`
- `DELETE /v1/me/sessions`
- `GET /v1/me/platform-usage?limit=1..100`
- `GET /v1/me/ai-settings`
- `PUT /v1/me/ai-settings`

Retrieve the password using `reset_password` dedicated verification code use, can not reuse the registration code. All account interfaces that need to be logged in are refreshed and retryed only once when Access Token returns 401; the new Token still returns to 401 and clears the invalid local session, avoiding repeated renewals. A single account response reads up to 1 MiB, which terminates with a protocol error when exceeded.

Deleted accounts clear local Token and AI modes only after the server has explicitly returned success; password errors, network errors, or other failures will retain the current login for user-corrected retry. The local model binding cleanup after the successful deletion of the server is a closing action, and even the closing exception will not falsely report the completed deletion into a failure.

After logging in, the official channel will access the `GET /v1/models` of the brand model gateway. The request is to reuse the account Access JWT; if you return 401, you will refresh the login session and try again only once. The client only reads the model ID, the type of interface that belongs to the party and supports, and does not receive or save the New API intranet address, gateway Token, and refining Key.

Flutter The account center supports:

- Request a registration code, register and log in automatically
- Request a password code and reset your password
- Email Password Login and Exit Current Device
- View login mailbox and platform balance
- View the platform usage details
- Change passwords, view and revoke other login devices
- Delete the account after two confirmations
- Switch platform quota / User-owned API Key
- BYOK mode jump to the original model provider configuration page
- Automatically append the read-only "ClawBot official AI" channel after logging in; the model provider setup page still only manages the local BYOK Provider
- Automatically synchronize the official text model and set the `Qwen3.5-Plus` validated to the primary text model for the first time

Master chat text, image generation, and voice playback are routed by the selected Provider or scene binding: the ability to take an account access token when selecting an official channel access to the brand gateway and use only the gateway model directory declaration; when selecting BYOK, continue to use the model provider, image generation, and voice configuration on your device. Login and official directory synchronization do not override the local BYOK Provider, Key, or scene selection. If the BYOK image provider does not have a Key, and `CLAWBOT_IMAGE_API_KEY` is configured at the time of build, the image tool will continue to use the ClawBot built-in image service as a fallback.
