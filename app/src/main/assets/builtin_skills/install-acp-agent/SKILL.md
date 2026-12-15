---
name: install-acp-agent
description: Install, upgrade, or repair ACP assistants such as Codex, Claude Code, Kimi, and OpenCode on the current Android device. Use when the user provides an installation command, asks to complete installation autonomously, or reports an incomplete installation.
---

# Installing the ACP assistant

Installed by the already available ClawBot. Use of skills_read After loading this skill, pass terminal_execute Built-in in the current equipment Linux / PRoot Environmental implementation; do not transfer the installation to the developer computer, and do not require the target assistant that has not yet been installed to install itself.

## 1. Confirmation of goals and environment

The command provided by the user is the installation material to be checked. Confirmation of target assistant, official source, expected version; the current official support version is not specified when the version is checked, and the version when writing this skill is not fixed to a permanent default. The actual output is read by terminal_execute executing inspect-runtime.sh under this skill scriptsDir. The script only checks the system, architecture, package manager, and runtime, and does not download or modify the configuration. Also check that the target start command already exists, and that the existing installation, configuration, and history are preserved. Completion conditions: know whether the actual distribution, CPU, Node/npm are available, and the lack of dependencies; can't take Android PRoot As independent. Linux The kernel.

## 2. Check the official installation instructions

Read the target project's current official README, release instructions, and ACP adapter documentation to confirm package names, maintainers, versions, Node engines, CPU, musl/glibc, and authentication methods. General chat CLI does not necessarily support ACP; must check the official ACP Start-up, without guessing. --acp Parameters. Prioritize the official installer or package manager. If the official does not support the current environment, the specific incompatibility is specified, and the compatibility is not faked successfully. Completion Conditions: There are installation commands that can trace official sources and fit the current equipment.

## 3. Step-by-step installation and diagnosis

First, fill in the missing runtime and then install the ACP adapter. Use the corresponding apk or apt-get only after confirming the distribution; check the existing version to avoid duplicate installation. Each time terminal_execute waits for the real exitCode, stdout/stderr/errorMessage, then decides the next step, and does not follow the interdependent steps. When downloading failure, the target domain name resolution, HTTPS connectivity, device time, certificate, and current proxy settings are checked separately. Do not print the full environment, key, or authentication header. The phone cannot directly use the computer's 127.0.0.1 proxy address. Connection reset, timeout, certificate errors, package non-existence, and schema errors must be reported separately and cannot be reinstalled. Do not let the installation pass by turning off TLS checks, clearing app data, uninstalling apps, or giving full access by default. PRoot does not provide a separate kernel, and successful installation does not prove that isolation capabilities such as Landlock are available. After fixing the clear cause and then retry, retain the failed steps and desense the error. If the terminal tool itself cannot be started, it is explicitly stopped at the basic environment stage to guide the user to repair from the existing terminal environment; the installation command cannot be claimed to have been executed. Completion Conditions: The package manager is successful and the actual startup file exists, or explicitly reports the blocking phase and evidence.

## 4. Save user-editable scheme

Keep this installation record in the current user workspace: official source, actual installation version, distribution/architecture, installation command, start command, parameters, work directory, name of the necessary environment variable, verification results. Do not write the key to the record; the credentials follow the user's existing model configuration. Only save editable installation scripts in separate directories specified by the user, avoiding overwriting the managed installer or built-in skills. Check the existing version and configuration before repeating the run. Do not change the App Private Registry. If the current tool does not have the ability to register the ACP assistant, provide a verified startup command, item-by-item parameters, and environment variable names, and guide the user to save the existing custom entry in Agent mode +. This manual boundary is clarified and does not claim to have been automatically registered.

## 5. after verification

Verify the actual version, the official ACP initialize, the real conversation in the App, and a tool call without side effects. The existing Conversation → Session → Turn lifecycle for the reuse app does not create a second set of Agent loops. Exit and reopen the target assistant, confirm the startup configuration and user file retention, and repeat the same operation. Report "Rely on Installed", "ACP Handshake" through "App Conversations/Tools", "Restart Pass". Unexecuted, failed, and standby verifications are clearly listed; version output or simulator success can not replace the real machine acceptance.
