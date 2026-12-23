package com.example.data.repo

import com.example.data.local.ModProfile
import kotlin.math.roundToInt

object WindhawkRepoDocs {

    fun buildModReadmeBlock(profile: ModProfile): String = """
# CryoBag Auto Bag Mode (Windhawk Mod)

Automatically detects when your Windows 10/11 laptop is enclosed in a bag and enters a **silent, low-heat freeze state**—without killing a single app—so you resume from *exactly where you left off* the instant the lid opens.

## Why Windhawk?
- Runs natively inside a single lightweight `.wh.cpp` mod with live YAML settings (`Wh_ModSettingsChanged`).
- Listens directly to OS hardware notifications (`GUID_LIDSWITCH_STATE_CHANGE`, `GUID_CONSOLE_DISPLAY_STATE`, `GUID_ACDC_POWER_SOURCE`, and `WTS_SESSION_LOCK`).
- Uses `ntdll.dll!NtSuspendProcess` + `FILETIME` creation-time checks instead of terminating user work.

## Active Profile Snapshot: ${profile.name}
- **Confidence Trigger:** `${profile.bagConfidenceThreshold}/100`
- **Hysteresis Grace Delay:** `${profile.graceDelaySec}s`
- **CPU / GPU Freeze Ceilings:** `CPU >= ${profile.cpuThresholdPct.roundToInt()}%` | `GPU >= ${profile.gpuThresholdPct.roundToInt()}%`
- **ALS Darkness Cutoff:** `< ${profile.ambientLuxDarkLimit.roundToInt()} lux`
- **Protected Processes:** `${profile.protectedProcesses.size}` entries
- **Auto-Resume on Wake:** `${if (profile.autoResumeOnWake) "Enabled" else "Manual"}`
""".trimIndent()

    fun buildMasterReadme(profile: ModProfile): String = """
# CryoBag — Auto-Detecting Laptop Bag Mode (Windhawk Mod + Repo)

> **Status:** Draft ready for document & architecture review  
> **Target Platform:** Windows 10 / 11 (x64) with [Windhawk](https://windhawk.net) + optional standalone Python daemon

CryoBag turns Windows into a **self-protecting travel machine**. Instead of relying on manual scripts or letting Modern Standby (S0) cook your laptop inside a backpack, CryoBag fuses real hardware signals to **automatically detect enclosure**, freeze high CPU/GPU user-session processes safely, cap thermal boost, and **resume your exact session** when opened.

## Repository Contents

- `cryobag_autodetect.wh.cpp` — Native Windhawk C++ mod (`==WindhawkMod==`, YAML settings, power/lid/session hooks, `NtSuspendProcess`, `FILETIME` PID manifest)
- `bag_daemon.py` — Standalone Python auto-detection daemon using identical fusion math (for machines without Windhawk or deeper `nvidia-smi` / `typeperf` GPU polling)
- `sensor_probe.ps1` — PowerShell diagnostic tool auditing Lid Switch, Ambient Light Sensor, Inclinometer, ACPI thermal zones, `sleepstudy`, `batteryreport`, and `energy`
- `install_windhawk.ps1` — PowerShell helper applying `powercfg` Modern Standby guards and optional startup task
- `bag_config.json` — Live exported thresholds and fusion weights for profile **${profile.name}**
- `docs/` — Architecture, Sensor Fusion math, and Safety Specification for review

## Quickstart (Windhawk Mode)

1. Open **Windhawk** → **Create a new mod**.
2. Paste `cryobag_autodetect.wh.cpp` and click **Compile Mod**.
3. Adjust thresholds directly in Windhawk's generated **Settings** tab (live reload via `Wh_ModSettingsChanged`).
4. Run `sensor_probe.ps1` in PowerShell to inspect which hardware sensors your laptop exposes.

## Quickstart (Standalone Python Daemon)

```powershell
python -m venv .venv
.venv\Scripts\activate
pip install -r requirements.txt
python bag_daemon.py --watch
```

Use `--dry-run` first to verify Bag Confidence scoring and candidate processes before enabling automatic suspension.

## Resume Guarantee

Every suspended process is recorded atomically in `%LOCALAPPDATA%\CryoBag\suspended_pids.json` alongside its exact PID, executable name, and creation timestamp (`FILETIME` / `create_time`). On wake, CryoBag **refuses to resume any recycled PID** whose creation time no longer matches.
""".trimIndent() + "\n"

    fun buildArchitectureDoc(profile: ModProfile): String = """
# Architecture — CryoBag Auto Bag Mode

## Design Goals

1. **Zero manual friction:** behaves like a native Windows / Windhawk feature triggered by enclosure, not a button you remember to click.
2. **State preservation first:** freezes threads at ~0% CPU via `NtSuspendProcess` rather than killing apps.
3. **False-positive resistance:** multi-signal weighted fusion + interactive guard + `${profile.graceDelaySec}s` grace window.
4. **Recoverability:** atomic JSON manifest survives crashes, sleep cycles, and PID reuse.

## System Topology

```text
┌────────────────────────────────────────────────────────────────────┐
│                    Windows 10/11 Hardware & OS                     │
│  Lid Switch │ Display/WTS │ ALS Lux │ Battery DC │ Tilt │ Thermals │
└──────┬──────┴──────┬──────┴────┬────┴─────┬──────┴──┬───┴────┬─────┘
       └─────────────┴───────────┴──────────┴─────────┴────────┘
                                 ▼
              ┌─────────────────────────────────────┐
              │    Sensor Fusion & State Machine    │
              │  Score 0..100  >=  ${profile.bagConfidenceThreshold} (Grace ${profile.graceDelaySec}s)  │
              └──────────┬───────────────────┬──────┘
                         │ ENTER BAG         │ WAKE / OPEN
                         ▼                   ▼
        ┌─────────────────────────┐   ┌──────────────────────────┐
        │   Freeze Engine (NT)    │   │   Exact Resume Engine    │
        │  CPU >= ${profile.cpuThresholdPct.roundToInt()}% / GPU >= ${profile.gpuThresholdPct.roundToInt()}% │   │  Verify PID+create_time  │
        │  NtSuspendProcess()     │   │  NtResumeProcess()       │
        │  powercfg S0 Net = OFF  │   │  Restore power settings  │
        └────────────┬────────────┘   └──────────────────────────┘
                     ▼
       %LOCALAPPDATA%\CryoBag\suspended_pids.json
```

## State Machine Lifecycle

1. **`INTERACTIVE`** — Lid open or display unlocked. No user process is ever suspended.
2. **`ARMING`** — Score is within 15 points of `${profile.bagConfidenceThreshold}` (or crossed it and grace timer `${profile.graceDelaySec}s` is counting down). Any lid-open or unlock event immediately resets the timer.
3. **`BAG_FROZEN`** — Grace timer elapsed with sustained enclosure confidence. High CPU/GPU user-session processes are suspended, manifest is written atomically, and `powercfg` guards apply (if configured).
4. **`HIBERNATE_ESCALATION`** — Optional fallback after `${profile.hibernateAfterMin} min` inside `BAG_FROZEN` so zero watts are drawn during long transit.
5. **`RESUMING`** — Triggered immediately when lid opens, display turns on, or user unlocks (`WTS_SESSION_UNLOCK`). Verifies every logged PID's creation timestamp before calling `NtResumeProcess`.

## Windhawk Hook Boundary

The mod attaches to `explorer.exe` solely as a lightweight host for a dedicated background message-only window (`HWND_MESSAGE`) that receives `WM_POWERBROADCAST` and `WM_WTSSESSION_CHANGE` notifications. It does **not** hook unrelated Explorer shell UI paths, keeping latency and crash risk near zero.

## Open Review Questions

- Confirm whether your laptop hardware supports true **S3 Sleep** or only **Modern Standby (S0 Low Power Idle)** via `powercfg /a`.
- Decide whether `${profile.hibernateAfterMin} min` hibernate escalation fits your daily commute length.
- Verify whether Windhawk's `explorer.exe` process has sufficient privilege to suspend elevated developer tools (e.g., Docker Desktop or admin terminals); non-elevated apps work cleanly.
""".trimIndent() + "\n"

    fun buildSensorFusionDoc(profile: ModProfile): String {
        val totalPossible = profile.weightLidClosed +
            profile.weightDisplayOffOrLocked +
            profile.weightAmbientDark +
            profile.weightOnBattery +
            profile.weightBagTilt +
            profile.weightThermalRise
        return """
# Sensor Fusion Specification — Bag Detection Rubric

CryoBag avoids unreliable single-sensor triggers by scoring **six independent Windows signals** every polling cycle and applying a safety guard plus hysteresis timer.

## Active Weight Table (${profile.name})

| Signal | Source API | Weight | Notes |
| :--- | :--- | ---: | :--- |
| **Lid Closed** | `GUID_LIDSWITCH_STATE_CHANGE` | `+${profile.weightLidClosed}` | Primary enclosure indicator; resets timer immediately when opened |
| **Display Off / Locked** | `GUID_CONSOLE_DISPLAY_STATE` / `WTS` | `+${profile.weightDisplayOffOrLocked}` | Confirms screen is dark or user locked workstation |
| **Ambient Light Dark** | `Windows.Devices.Sensors.LightSensor` | `+${profile.weightAmbientDark}` | Triggered below `${profile.ambientLuxDarkLimit.roundToInt()} lux` |
| **On Battery (DC)** | `GUID_ACDC_POWER_SOURCE` | `+${profile.weightOnBattery}` | Distinguishes unplugged travel from docked desk use |
| **Bag Orientation Tilt** | `Inclinometer` / `Accelerometer` | `+${profile.weightBagTilt}` | Sustained near-vertical pitch/roll common in backpacks |
| **Thermal Climb** | ACPI / WMI Thermal Zone | `+${profile.weightThermalRise}` | Rise of `>= +${profile.thermalRiseDeltaC} °C` while enclosed |

- **Raw Maximum Possible Score:** `$totalPossible` (clamped to `0..100`)
- **Bag Trigger Threshold:** **`${profile.bagConfidenceThreshold} / 100`**
- **Hysteresis Grace Delay:** **`${profile.graceDelaySec} seconds`** before freezing

## Safety Guardrail (Interactive Lockout)

> **Hard Rule:** Even if secondary weights sum above `${profile.bagConfidenceThreshold}`, CryoBag **blocks automatic suspension** while all three primary enclosure signals (`Lid Closed`, `Display Off / Locked`, `Ambient Light Dark`) are `false`. This guarantees active desk work is never frozen.

## Common Calibration Scenarios

| Scenario | Active Signals | Score | Result |
| :--- | :--- | ---: | :--- |
| Active coding at desk (unplugged) | Battery only | `${profile.weightOnBattery}` | `INTERACTIVE` (safe) |
| External monitor, lid closed on AC | Lid + Tilt (0) | `${profile.weightLidClosed}` | Below `${profile.bagConfidenceThreshold}` if desk-docked |
| Closed lid in dark backpack on battery | Lid + Display + Dark + Battery | `${(profile.weightLidClosed + profile.weightDisplayOffOrLocked + profile.weightAmbientDark + profile.weightOnBattery).coerceAtMost(100)}` | **`BAG_FROZEN` after ${profile.graceDelaySec}s** |
| Brief walk between rooms (5s lid shut) | Lid + Display + Battery | `${(profile.weightLidClosed + profile.weightDisplayOffOrLocked + profile.weightOnBattery).coerceAtMost(100)}` | Resets before `${profile.graceDelaySec}s` expires |

## Fallback Behavior on Laptops Without ALS / Tilt Sensors

Many Windows laptops omit an Ambient Light Sensor or Inclinometer. Run `sensor_probe.ps1` to verify available hardware. When optional sensors are absent, `bag_daemon.py` treats them as `false` rather than crashing; adjust `Lid Closed` + `Display Off` + `On Battery` weights so their sum reaches `${profile.bagConfidenceThreshold}`.
""".trimIndent() + "\n"
    }

    fun buildSafetySpecDoc(profile: ModProfile): String = """
# Safety & Recovery Specification

Suspending arbitrary Windows processes carries real risk if critical OS services or PIDs are mishandled. CryoBag enforces five non-negotiable guardrails.

## 1. Hard-Coded Protected Process Denylist

Never eligible for suspension even if CPU or GPU spikes:

- Kernel / session core: `System`, `Registry`, `smss.exe`, `csrss.exe`, `wininit.exe`, `services.exe`, `lsass.exe`, `winlogon.exe`
- Desktop & shell hosts: `dwm.exe`, `explorer.exe`, `sihost.exe`, `taskhostw.exe`, `fontdrvhost.exe`, `conhost.exe`, `ctfmon.exe`
- System services & security: `svchost.exe`, `MsMpEng.exe`, `SecurityHealthService.exe`, `audiodg.exe`, `spoolsv.exe`
- CryoBag & Windhawk hosts: `windhawk.exe`, `powershell.exe`, `pwsh.exe`, `cmd.exe`, `WindowsTerminal.exe`, `python.exe`, `pythonw.exe`
- Profile custom allowlist (`${profile.protectedProcesses.size}` items): ${profile.protectedProcesses.joinToString(", ") { "`$it`" }}

## 2. User-Session Isolation

Only processes owned by the **interactive logged-in user** can be suspended. `NT AUTHORITY\SYSTEM`, `LOCAL SERVICE`, `NETWORK SERVICE`, and Session 0 services are always ignored.

## 3. PID-Reuse Protection (`FILETIME` / `create_time`)

Windows recycles PIDs rapidly across sleep cycles and reboots. On suspend, CryoBag stores:

```json
{
  "pid": 14820,
  "name": "chrome.exe",
  "create_time_utc": 13379428102.412,
  "cpu_pct": 18.4,
  "gpu_pct": 12.1
}
```

On resume, CryoBag calls `GetProcessTimes` (in Windhawk C++) or `psutil.Process.create_time()` (in Python) and **skips any entry** whose name or creation timestamp differs by more than `1.5s`.

## 4. Atomic Manifest Writes & Crash Recovery

The manifest is written to a temporary file (`suspended_pids.json.tmp`) and atomically renamed into place so sudden battery loss never leaves a corrupt JSON file. If Windhawk or the daemon restarts, it reads the existing manifest and allows instant recovery via:

```powershell
python bag_daemon.py --resume-now
```

## 5. Known Windows Limitations to Confirm

- **Audio/Network Glitches on Resume:** Streaming media or active SSH/TCP sockets may time out during long freezes even though the process stays alive. Add latency-sensitive apps (e.g., `Spotify.exe`, `Teams.exe`) to the protected allowlist if needed.
- **Anti-Cheat / DRM Processes:** Protected kernel-driver games reject `OpenProcess(PROCESS_SUSPEND_RESUME)` with `ACCESS_DENIED`. CryoBag logs and skips them safely.
- **Elevated Processes:** Suspending admin processes requires running Windhawk or `bag_daemon.py` elevated.
""".trimIndent() + "\n"
}
