# ACP Installation skill verification (2026-09-10)

Requirements: The ability to read by ClawBot, the current device installs the ACP assistant, keeping the user editable command and error-free according to the real error.

Through the existing builtin_skills manifest registration install-acp-agent, used skills_list / skills_read and terminal_execute.Skills do not add an automatic registration interface; existing tools cannot be registered explicitly saved through the Custom Entry of Agent mode. The skill does not mark the network blocking as solved.

Execute `node --test scripts/acp-install-skill.test.mjs`:1 to pass. The actual operation of the diagnostic script, the verification of the missing Node/npm, the package manager exists but does not call the installation, repeat the successful execution.

debug APK was successfully built, emulator-5554 (Android 13 arm64) overwrites the installation Success, 0.6.2.3, lastUpdateTime 2026-09-10 17:10:06. Launching MainActivity successfully, the existing skill loading process automatically generates workspace/.clawbot/skills/install-acp-agent/SKILL.md and scripts.

Unexecuted: ClawBot's real-world model active selection skills, completion of ACP installation and dialogue, and restart validation of the target assistant. No physical equipment is connected and is subject to real machine verification. The skill drop is not a complete installation capacity acceptance.
