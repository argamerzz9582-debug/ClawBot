# DSH default sandbox acceptance: not passed

> Historical Archives: This article records the validation results of the old version of DeepSeek Harness. Since 2026-10-29, the built-in support and dedicated validation script for Harness has been removed, and the following installation and testing steps no longer apply to the current version.

2026-09-08,emulator-5560 / OobCleanInstall20260907(Alpine,Android 13 ARM64);App 0.6.1 (11), official DSH 0.1.2-rc.1. Install APK SHA-256 to 22ac0030d9e308be998cad4496c2b6f2f55b54b99e12a19b4f7f3b0d334df4c1, which is consistent with the previous memory verification package. No production configuration, permissions, or installation dependencies have been changed.

## Execution and Results

Repeated entrances:

```sh
python3 scripts/verify-dsh-sandbox.py emulator-5560 docs/testing/artifacts/dsh-sandbox-2026-09-08/probe.json
```

The same application UID, which has been installed init-host/Alpine, loads the official Cordis Context and LocalSandboxProvider, calls the actual culative and back-end probing, and does not replace the internal probing function. Two consecutive executions are withdrawn 1 (acceptance failure), see probe.json and probe-repeat.json.

- Ordinary bash fixed printing successfully, exit 0.
- The official read-only and workspace-write both throw SANDBOX_UNAVAILABLE and the command is not executed.
- Official Landlock probe is unusable, the original launcher exits 125: landlock is not enforced by this kernelABI unsupported or disabled).Bypass proot and execute the original static launcher directly under the same application UID, and also return the same error.
- bwrap is not installed (ENOENT). Read-only kernel configuration: CONFIG_USER_NS and CONFIG_SECURITY_LANDLOCK are not enabled; kernel 5.15.119-android13-8-00034-gd34029c8258b-ab10871489.

This proof that the current environment still does not have an official default available backend. Landlock failure does not take proot as a necessary condition; it cannot be attributed to the ACP life cycle or bash deletion. Without installing bwrap to measure its startup, the missing file cannot be written directly as its startup test failure.

## Acceptance boundary and follow-up

This is the acceptance of the necessary conditions for the back-end of the actual installation package environment; it has failed and has not continued the model.UI Round, work area written and outside the work area refused, restarted the complete acceptance. Even if the script returns 0 in the future, it only means that the backend startup is ready and cannot replace the complete isolation test.

Maintain the original permissions, no single lottion rights, and no switching danger-full-access. Full access can bypass workspace isolation, but does not constitute sandbox repair. If you need to maintain an official restricted mode, you need to provide a kernel runtime environment that provides support for its backend; application layer name change, retry, or fake probe successfully fail to complement the kernel capability.

Currently, both adb and wireless are found to have no physical phones. Historical mobile phone detection is not the current round of acceptance, waiting for true verification. This report does not claim that the sandbox has been repaired.
