
Feed the version, follow me, if the phone model is the same 99.999...% success, because 🕳️ I have stepped on the rot. This article is based on the **Termux + proot-distro (Ubuntu)** scheme and does not require root. I use pixel6 (8g+128g). ---

## I. Preparations

### 1.1 Core components at a glance

| Component | Role | Whether it must |

|---|---|---|

| **Termux** | Android terminal emulator, "foundation" of all programs | must |

| **Termux:API** | Let OpenClaw call the phone camera, microphone and other hardware bridge | Optional (no hardware call required to skip) |

| **Ubuntu (proot-distro)** | Run the full Ubuntu system in Termux to solve the compatibility problem | must |

**Why not use it directly? Termux Native environment run OpenClaw?**

Native Termux is an Android environment (Bionic Libc), and many AI-dependent libraries (such as PyTorch, Numpy, bun) cannot be installed or reported directly. Running OpenClaw compatibility in the Ubuntu container is the best.

### 1.2 Mobile phone requirements

- Android 11 and above

- All phones that can run Android.

- Termux The power consumption is not large, the basic ranking is low

---

## Second, the installation of Termux

### 2.1 Download and install

GitHub official download address: https://github.com/termux/termux-app/releases/tag/v0.118.3

**Version selection**: Select the corresponding APK according to the CPU architecture of the phone. Ask AI if you're not sure, and tell it about your phone model. For example, the Redmi Turbo 5 Max selects `termux-app_v0.118.3+github-debug_arm64-v8a.apk`.

> **Attention**: Don't download it from Google Play, the channel has already stopped. The subsequent installation of Termux:Boot, Termux:API and other plug-ins must also be downloaded from the same channel, otherwise it will not work due to inconsistent signature.

### 2.2 Configuration permissions after installation

After the installation is complete, enter the mobile phone **Setup** → **Application management** → **Termux** and open the following permissions:

- Backstage pop-up interface

- Self-start

- Battery strategy is set to "unlimited"

### 2.3 Installation Termux:API (optional)

> If you do not need OpenClaw to call the camera, microphone and other phone hardware, you can skip this section.

Download address: https://github.com/termux/termux-api/releases/tag/v0.53.0

After downloading the installation `termux-api-app_v0.53.0+github.debug.apk`, grant permissions manually:

**Setup** → **Application settings** → **Application management** → Search **Termux:API** → **Authority management** → Change all the permissions for the camera, microphone, location information, storage, etc. to "Always Allow" or "Only in Use".

Call the link: `OpenClaw (code)` → `Termux Terminal command` → `Termux:API (App)` → ` Android ` → ` hardware `

### 2.4Uptop the system and install the core components

Open Termux and execute:

```bash

pkg update -y && pkg upgrade -y

# Install the Ubuntu manager (required) and API bridge tools (optional)

pkg install proot-distro -y

# If the Termux:API app is installed, also install its command-line interface

pkg install termux-api -y

```

---

## Third, install and enter Ubuntu

### 3.1 One-click installation Ubuntu

```bash

proot-distro install ubuntu

```

The system automatically downloads the Ubuntu file system (Rootfs) and unzips the configuration, usually for 1-3 minutes.

### 3.2 login Ubuntu

```bash

proot-distro login ubuntu

```

Observe the prompt changes:

- Before Logging in (Termux): `~ $`

- After logging in (Ubuntu): `root@localhost:~#`

Seeing `root@localhost` indicates that it has entered the Ubuntu system.

### 3.3 Set the shortcut instruction (optional)

Each time you enter `proot-distro login ubuntu` is too long, you can set an alias:

```bash

# Return to Termux first (enter exit)

exit

# Add an alias to the Termux shell configuration

echo "alias u='proot-distro login ubuntu'" >> ~/.bashrc

source ~/.bashrc

```

Later, `u` can be entered in Termux to go directly to Ubuntu.

---

## IV. Ubuntu Internal environment configuration

After entering Ubuntu, you need to install Node.js and the compilation tool (OpenClaw based on Node.js development).

### 4.1Update software source

```bash

apt update && apt upgrade -y

```

### 4.2 Installation of basic tools

```bash

apt install curl git build-essential python3 -y

```

### 4.3 Installation Node.js

Ubuntu In the default repository Node.js The version is older and requires the official source:

```bash

# Add the official Node.js 24.x repository

curl -fsSL https://deb.nodesource.com/setup_24.x | bash -

# Install Node.js

apt install nodejs -y

```

### 4.4 Verify installation

```bash

node -v

npm -v

```

The output version number (such as v24.x.x) is a success.

---

## Install OpenClaw and resolve compatibility issues

### 5.1 Installation OpenClaw

```bash

npm install -g openclaw

```

> **Do not run directly `openclaw onboard`!** triggers SystemError 13 to cause a crash. It needs to be patched first.

### 5.2 Understanding SystemError 13

The privacy protection mechanism of **Roots**:Android 10+ blocks the permissions of ordinary applications to read `/proc/net/`. Node.js Called at startup. `uv_interface_addresses` The function tries to read the network interface information (IP, MAC address, etc.), is intercepted by the Android kernel and throws SystemError 13 and crashes.

**Solving ideas**: Creates a JS patch, intercepts `os.networkInterfaces()` calls, and returns a fake local loop address when reading failure, thus bypassing system restrictions.

### 5.3 to create a patch file

```bash

mkdir -p /root/.openclaw

nano /root/.openclaw/bionic-bypass.js

```

Paste the following code in the editor:

```javascript

const os = require('os');

const originalNetworkInterfaces = os.networkInterfaces;

os.networkInterfaces = function() {

try {

const interfaces = originalNetworkInterfaces.call(os);

if (interfaces && Object.keys(interfaces).length > 0) {

return interfaces;

}

} catch (e) {}

return {

lo: [{

address: '127.0.0.1',

netmask: '255.0.0.0',

family: 'IPv4',

mac: '00:00:00:00:00:00',

internal: true,

cidr: '127.0.0.1/8'

}]

};

};

```

Save exit: `Ctrl+X`→ y → Return 

### 5.4 Configure environment variables (let the patch take effect permanently)

Tell Node.js to load the patch before each boot:

```bash

echo 'export NODE_OPTIONS="--require /root/.openclaw/bionic-bypass.js"' >> ~/.bashrc

source ~/.bashrc

```

### 5.5 Start OpenClaw

```bash

# Initialize the configuration

openclaw onboard

```

After the configuration is complete, the interface will be stuck in `completed`, press `Ctrl+C` to exit, and then start the gateway service:

```bash

openclaw gateway --verbose

```

---

## 6, boot self-configuration

Since there is no `systemd` in proot-distro, Termux, Ubuntu, and OpenClaw will not run automatically after the phone restarts. Fully automatic start-up is possible with the Termux:Boot plug-in.

### 6.1 Installation Termux:Boot

1. From Download Termux's **The same channel**.Download the installation **Termux:Boot**
> Since my Termux is officially downloaded from GIthub, then Termux:boot
Also downloaded from GitHub, here: https://github.com/termux/termux-boot/releases/tag/v0.8.1

2. After installation on the mobile desktop **Click to open once**. (register the boot self-opening permission)

3. In the phone **Setup** → **Application management**, set the battery policies of Termux and Termux:Boot to "unlimited"

### 6.2 Create a boot start script

In **The outer layer Termux** (do not enter Ubuntu) execution:

```bash

mkdir -p ~/.termux/boot

nano ~/.termux/boot/start-openclaw.sh

```

Paste the following script:

```bash

#!/data/data/com.termux/files/usr/bin/sh

# Force-load the Termux global environment variables

source /data/data/com.termux/files/usr/etc/profile

# Acquire a wake lock so sleep does not kill the process

termux-wake-lock

# Start outer Termux SSH (optional, for remote management from a computer)

sshd

# Wait 5 seconds for the network and filesystem to become ready

sleep 5

# Start inner Ubuntu SSH (port 2222)
# Use -D to keep sshd in the Ubuntu foreground so proot does not exit when it has "no foreground process"
# Use nohup + & in Termux to keep the entire proot process in the background
nohup proot-distro login ubuntu -- /usr/sbin/sshd -D > /data/data/com.termux/files/home/ubuntu-sshd.log 2>&1 &

# To start another app in the background (such as OpenClaw), use the same pattern:
# Keep the app in the Ubuntu foreground while proot runs in the Termux background
nohup proot-distro login ubuntu -- bash -lc "export NODE_OPTIONS=\"--require /root/.openclaw/bionic-bypass.js\"; openclaw gateway --verbose" > /data/data/com.termux/files/home/ubuntu-openclaw.log 2>&1 &

```

Save the execution permissions after exit:

```bash

chmod +x ~/.termux/boot/start-openclaw.sh

```

### 6.3 Validation script

No need to restart the phone, run directly in Termux:

```bash

bash ~/.termux/boot/start-openclaw.sh

```

After waiting a few seconds, go to Ubuntu to check the process:

```bash

proot-distro login ubuntu

ps aux | grep [o]penclaw

```

If you can see the `openclaw` and `openclaw-gateway` processes, the self-enlightening script is working properly.

---

## Daily use skills

### 7.1 Remote operation from the computer

If you feel that you are inconvenient to operate on your phone, you can connect to your phone from your computer at SSH:

```bash

# Install SSH in Termux on the phone

pkg install openssh && passwd && sshd

# Show the username and IP address

whoami && ifconfig

# Connect from the computer

ssh <username>@<phone-ip> -p 8022

```

### 7.2 Open Dashboard in your computer browser

OpenClaw comes with a web control panel. Run in Ubuntu:

```bash

openclaw dashboard

```

The terminal outputs information similar to the following:

```

Dashboard URL: http://127.0.0.1:18789/#token=a10838e85317...

No GUI detected. Open from your computer:

ssh -N -L 18789:127.0.0.1:18789 root@192.168.1.29

```

Since Dashboard is only bound to `127.0.0.1` (local) by default, it cannot be accessed directly through the local area network IP, and you need to use **SSH The tunnel (SSH Tunneling)** to map the internal port of the phone to the computer.

**Step 1: Create an SSH tunnel on your computer**

On the computer **Opened a new terminal window**., run:

```bash

ssh -N -L 18789:127.0.0.1:18789 root@<phone-ip> -p 2222

```

> **Attention**:OpenClaw No command of the prompt. `-p 2222` Because it doesn't know we've changed. SSH The port. It must be added manually.

It is normal for the terminal to get stuck after entering the password (`-N` parameter means "only tunnel is built, no command line is opened"). Keep this window closed.

**Step 2: Access in your computer browser**

Open the browser and paste the Dashboard output of **Complete URL with token**:

```

http://localhost:18789/#token=<OPENCLAW_SESSION_TOKEN>

```

> The `#token=...` at the end of URL is a one-time security token that is regenerated every time the Dashboard is started. Without tokens, you will not be able to access the control panel.

### 7.3 Background operation and log monitoring

```bash

# Run OpenClaw in the background (for manual startup)

nohup openclaw gateway --verbose > /root/openclaw.log 2>&1 &

# Follow logs in real time

tail -f /root/openclaw.log

# Show process status

ps aux | grep [o]penclaw

# Stop the process

pkill -f openclaw

```

## Appendix: Q&A

### Q1: Why report `Systemd user services are unavailable`?

Termux's proot-distro is only simulated on Android Linux Environment, without real kernel permissions, can't run `systemd`.All auto-starting features that rely on `systemctl` are not available in this environment. The solution is available in Chapter 6 (Termux: Boot Boot).

### Q2: Why does `openclaw onboard --install-daemon` fail?

`--install-daemon` The underlying layer relies on `systemd` to register the daemon, while the proot environment does not have systemd, so it fails directly. The alternative is to use `nohup openclaw gateway --verbose > /root/openclaw.log 2>&1 &` to run in the background.

### Q3: When connecting through SSH, is Ubuntu the same as the IP of Termux?

The same. proot-distro does not create a separate virtual network card, and the Ubuntu container shares the same IP address as the Termux, Android phone. Differentiating the connection target by port: `8022` = Termux outer layer, `2222` = Ubuntu inner layer (need to configure SSH separately in Ubuntu).

### Q4: Do I have to start the service manually every time I restart my phone?

Yes, unless you configure the Termux:Boot boot self-inactivation script (see Chapter 6). After the Termux is killed in the background or the phone restarts, all services in Ubuntu will stop.

### Q5: Can I access Dashboard directly with a local area network IP?

Usually not. OpenClaw Dashboard is defaultd only to bind `127.0.0.1` (local loopback address) and does not listen for local area networks. Even typing `http://192.168.x.x:18789` into your computer browser is rejected. The port must be mapped to the computer local through the SSH tunnel and accessed with `http://localhost:18789`.