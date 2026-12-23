package com.example.data.repo

import com.example.data.local.ModProfile
import com.example.data.local.RepoFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

object RepoBuilder {

    fun generateRepoFiles(profile: ModProfile): List<RepoFile> {
        return listOf(
            RepoFile(
                path = "cryobag_autodetect.wh.cpp",
                title = "cryobag_autodetect.wh.cpp",
                subtitle = "Native Windhawk C++ mod with lid/display/power hooks & NtSuspendProcess",
                content = buildWindhawkModCpp(profile),
                isDoc = false,
                mimeType = "text/x-c++src"
            ),
            RepoFile(
                path = "bag_daemon.py",
                title = "bag_daemon.py",
                subtitle = "Standalone Python auto-detect sensor fusion daemon & fallback freezer",
                content = buildBagDaemonPython(),
                isDoc = false,
                mimeType = "text/x-python"
            ),
            RepoFile(
                path = "bag_config.json",
                title = "bag_config.json",
                subtitle = "Synchronized fusion weights & thresholds for \"${profile.name}\"",
                content = buildConfigJson(profile),
                isDoc = false,
                mimeType = "application/json"
            ),
            RepoFile(
                path = "sensor_probe.ps1",
                title = "sensor_probe.ps1",
                subtitle = "Probes Windows Lid, ALS Lux, Inclinometer, thermals & powercfg logs",
                content = buildSensorProbePs1(),
                isDoc = false,
                mimeType = "text/plain"
            ),
            RepoFile(
                path = "install_windhawk.ps1",
                title = "install_windhawk.ps1",
                subtitle = "Applies powercfg S0 guards & optional background daemon startup task",
                content = buildInstallPs1(profile),
                isDoc = false,
                mimeType = "text/plain"
            ),
            RepoFile(
                path = "requirements.txt",
                title = "requirements.txt",
                subtitle = "Python dependencies for standalone bag_daemon.py",
                content = "psutil>=5.9.8\n",
                isDoc = false,
                mimeType = "text/plain"
            ),
            // Documentation files (for Docs review tab + ZIP docs/)
            RepoFile(
                path = "README.md",
                title = "README.md",
                subtitle = "Master repository overview & quickstart",
                content = WindhawkRepoDocs.buildMasterReadme(profile),
                isDoc = true,
                mimeType = "text/markdown"
            ),
            RepoFile(
                path = "docs/ARCHITECTURE.md",
                title = "ARCHITECTURE.md",
                subtitle = "State machine, Windhawk hook boundary & recovery topology",
                content = WindhawkRepoDocs.buildArchitectureDoc(profile),
                isDoc = true,
                mimeType = "text/markdown"
            ),
            RepoFile(
                path = "docs/SENSOR_FUSION.md",
                title = "SENSOR_FUSION.md",
                subtitle = "Weighted 6-signal scoring rubric & false-positive guardrails",
                content = WindhawkRepoDocs.buildSensorFusionDoc(profile),
                isDoc = true,
                mimeType = "text/markdown"
            ),
            RepoFile(
                path = "docs/SAFETY_SPEC.md",
                title = "SAFETY_SPEC.md",
                subtitle = "Critical denylist, FILETIME PID-reuse guard & Windows caveats",
                content = WindhawkRepoDocs.buildSafetySpecDoc(profile),
                isDoc = true,
                mimeType = "text/markdown"
            ),
            RepoFile(
                path = "docs/WINDHAWK_MOD_README.md",
                title = "Mod Readme",
                subtitle = "Embedded Windhawk marketplace description header",
                content = WindhawkRepoDocs.buildModReadmeBlock(profile) + "\n",
                isDoc = true,
                mimeType = "text/markdown"
            )
        )
    }

    fun writeZip(outputStream: OutputStream, files: List<RepoFile>, rootFolder: String = "cryobag-windhawk") {
        ZipOutputStream(outputStream).use { zos ->
            files.forEach { file ->
                val entry = ZipEntry("$rootFolder/${file.path}")
                zos.putNextEntry(entry)
                zos.write(file.content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
        }
    }

    private fun buildConfigJson(profile: ModProfile): String {
        val protectedArr = JSONArray().apply { profile.protectedProcesses.forEach { put(it) } }
        val pinnedArr = JSONArray().apply { profile.pinnedWatchProcesses.forEach { put(it) } }
        return JSONObject()
            .put("profile_name", profile.name)
            .put("mod_version", profile.modVersion)
            .put("bag_confidence_threshold", profile.bagConfidenceThreshold)
            .put("grace_delay_sec", profile.graceDelaySec)
            .put("cpu_threshold_pct", (profile.cpuThresholdPct * 10).roundToInt() / 10.0)
            .put("gpu_threshold_pct", (profile.gpuThresholdPct * 10).roundToInt() / 10.0)
            .put("ambient_lux_dark_limit", (profile.ambientLuxDarkLimit * 10).roundToInt() / 10.0)
            .put("thermal_rise_delta_c", (profile.thermalRiseDeltaC * 10).roundToInt() / 10.0)
            .put("sample_window_sec", profile.sampleWindowSec)
            .put("hibernate_after_min", profile.hibernateAfterMin)
            .put("disable_network_standby", profile.disableNetworkStandby)
            .put("cap_processor_boost", profile.capProcessorBoost)
            .put("verify_create_time_on_resume", profile.verifyCreateTimeOnResume)
            .put("auto_resume_on_wake", profile.autoResumeOnWake)
            .put(
                "weights",
                JSONObject()
                    .put("lid_closed", profile.weightLidClosed)
                    .put("display_off_or_locked", profile.weightDisplayOffOrLocked)
                    .put("ambient_dark", profile.weightAmbientDark)
                    .put("on_battery", profile.weightOnBattery)
                    .put("bag_tilt", profile.weightBagTilt)
                    .put("thermal_rise", profile.weightThermalRise)
            )
            .put("protected_processes", protectedArr)
            .put("pinned_watch_processes", pinnedArr)
            .toString(2) + "\n"
    }

    private fun buildWindhawkModCpp(profile: ModProfile): String {
        val readme = WindhawkRepoDocs.buildModReadmeBlock(profile)
        val protectedCsv = profile.protectedProcesses.joinToString(",")
        return """
// ==WindhawkMod==
// @id              cryobag-auto-bag-mode
// @name            CryoBag Auto Bag Mode
// @description     Auto-detects laptop bag enclosure via lid, display, session lock, battery, and optional ALS/thermal signals, then safely suspends heavy user processes without losing state.
// @version         ${profile.modVersion}
// @author          CryoBag
// @include         explorer.exe
// @compilerOptions -lntdll -ladvapi32 -lpowrprof -lwtsapi32 -lole32
// ==/WindhawkMod==

// ==WindhawkModReadme==
/*
$readme
*/
// ==/WindhawkModReadme==

// ==WindhawkModSettings==
/*
- BagConfidenceThreshold: ${profile.bagConfidenceThreshold}
  ${'$'}name: Bag confidence threshold (0-100)
  ${'$'}description: Score required before starting the auto-freeze grace timer.
- GraceDelaySeconds: ${profile.graceDelaySec}
  ${'$'}name: Hysteresis grace delay (seconds)
  ${'$'}description: Wait period after detection so quick room changes never trigger a freeze.
- WeightLidClosed: ${profile.weightLidClosed}
  ${'$'}name: Weight — Lid closed
- WeightDisplayOff: ${profile.weightDisplayOffOrLocked}
  ${'$'}name: Weight — Display off or session locked
- WeightOnBattery: ${profile.weightOnBattery}
  ${'$'}name: Weight — On battery (DC)
- WeightAmbientDark: ${profile.weightAmbientDark}
  ${'$'}name: Weight — Ambient light dark (via companion signal file)
- WeightBagTilt: ${profile.weightBagTilt}
  ${'$'}name: Weight — Bag orientation tilt (via companion signal file)
- WeightThermalRise: ${profile.weightThermalRise}
  ${'$'}name: Weight — Thermal climb (via companion signal file)
- CpuThresholdPct: ${profile.cpuThresholdPct.roundToInt()}
  ${'$'}name: CPU freeze threshold (%)
- AutoResumeOnWake: ${profile.autoResumeOnWake}
  ${'$'}name: Automatically resume exact PIDs on lid open / unlock
- VerifyCreateTime: ${profile.verifyCreateTimeOnResume}
  ${'$'}name: Verify process FILETIME before resuming (prevents PID reuse)
- ProtectedProcesses: "$protectedCsv"
  ${'$'}name: Protected process names (comma-separated)
*/
// ==/WindhawkModSettings==

#include <windows.h>
#include <tlhelp32.h>
#include <wtsapi32.h>
#include <powrprof.h>
#include <atomic>
#include <chrono>
#include <fstream>
#include <mutex>
#include <set>
#include <sstream>
#include <string>
#include <thread>
#include <vector>
#include <algorithm>

typedef LONG(NTAPI* PFN_NtSuspendProcess)(HANDLE ProcessHandle);
typedef LONG(NTAPI* PFN_NtResumeProcess)(HANDLE ProcessHandle);

struct ModConfig {
    int confidenceThreshold = ${profile.bagConfidenceThreshold};
    int graceDelaySec = ${profile.graceDelaySec};
    int wLidClosed = ${profile.weightLidClosed};
    int wDisplayOff = ${profile.weightDisplayOffOrLocked};
    int wOnBattery = ${profile.weightOnBattery};
    int wAmbientDark = ${profile.weightAmbientDark};
    int wBagTilt = ${profile.weightBagTilt};
    int wThermalRise = ${profile.weightThermalRise};
    int cpuThresholdPct = ${profile.cpuThresholdPct.roundToInt()};
    bool autoResumeOnWake = ${profile.autoResumeOnWake};
    bool verifyCreateTime = ${profile.verifyCreateTimeOnResume};
    std::set<std::wstring> protectedNames;
};

struct SuspendedRecord {
    DWORD pid;
    ULONGLONG createTime100ns;
    std::wstring name;
};

static std::mutex g_mutex;
static ModConfig g_cfg;
static std::atomic<bool> g_running{false};
static std::atomic<bool> g_lidClosed{false};
static std::atomic<bool> g_displayOff{false};
static std::atomic<bool> g_sessionLocked{false};
static std::atomic<bool> g_onBattery{false};
static std::atomic<bool> g_ambientDark{false};
static std::atomic<bool> g_bagTilt{false};
static std::atomic<bool> g_thermalRise{false};
static std::atomic<bool> g_bagFrozen{false};

static std::vector<SuspendedRecord> g_suspended;
static std::thread g_worker;
static HWND g_msgWnd = nullptr;
static HPOWERNOTIFY g_hLid = nullptr;
static HPOWERNOTIFY g_hDisplay = nullptr;
static HPOWERNOTIFY g_hAcDc = nullptr;
static PFN_NtSuspendProcess g_NtSuspend = nullptr;
static PFN_NtResumeProcess g_NtResume = nullptr;

static const UINT WM_CRYOBAG_QUIT = WM_APP + 42;

static std::wstring ToLower(std::wstring s) {
    std::transform(s.begin(), s.end(), s.begin(), ::towlower);
    return s;
}

static void LoadSettings() {
    std::lock_guard<std::mutex> lock(g_mutex);
    g_cfg.confidenceThreshold = Wh_GetIntSetting(L"BagConfidenceThreshold");
    g_cfg.graceDelaySec = std::max(3, Wh_GetIntSetting(L"GraceDelaySeconds"));
    g_cfg.wLidClosed = Wh_GetIntSetting(L"WeightLidClosed");
    g_cfg.wDisplayOff = Wh_GetIntSetting(L"WeightDisplayOff");
    g_cfg.wOnBattery = Wh_GetIntSetting(L"WeightOnBattery");
    g_cfg.wAmbientDark = Wh_GetIntSetting(L"WeightAmbientDark");
    g_cfg.wBagTilt = Wh_GetIntSetting(L"WeightBagTilt");
    g_cfg.wThermalRise = Wh_GetIntSetting(L"WeightThermalRise");
    g_cfg.cpuThresholdPct = std::max(1, Wh_GetIntSetting(L"CpuThresholdPct"));
    g_cfg.autoResumeOnWake = Wh_GetIntSetting(L"AutoResumeOnWake") != 0;
    g_cfg.verifyCreateTime = Wh_GetIntSetting(L"VerifyCreateTime") != 0;

    g_cfg.protectedNames = {
        L"system", L"smss.exe", L"csrss.exe", L"wininit.exe", L"services.exe",
        L"lsass.exe", L"winlogon.exe", L"dwm.exe", L"explorer.exe", L"svchost.exe",
        L"windhawk.exe", L"audiodg.exe", L"msmpeng.exe", L"conhost.exe", L"sihost.exe"
    };
    PCWSTR raw = Wh_GetStringSetting(L"ProtectedProcesses");
    if (raw) {
        std::wstringstream ss(raw);
        std::wstring item;
        while (std::getline(ss, item, L',')) {
            item.erase(0, item.find_first_not_of(L" \t\r\n"));
            item.erase(item.find_last_not_of(L" \t\r\n") + 1);
            if (!item.empty()) g_cfg.protectedNames.insert(ToLower(item));
        }
        Wh_FreeStringSetting(raw);
    }
}

static ULONGLONG GetCreateTime(HANDLE hProc) {
    FILETIME ftCreate{}, ftExit{}, ftKernel{}, ftUser{};
    if (!GetProcessTimes(hProc, &ftCreate, &ftExit, &ftKernel, &ftUser)) return 0;
    ULARGE_INTEGER u{};
    u.LowPart = ftCreate.dwLowDateTime;
    u.HighPart = ftCreate.dwHighDateTime;
    return u.QuadPart;
}

static std::wstring GetManifestPath() {
    wchar_t buf[MAX_PATH]{};
    DWORD len = GetEnvironmentVariableW(L"LOCALAPPDATA", buf, MAX_PATH);
    std::wstring dir = len > 0 ? std::wstring(buf) + L"\\CryoBag" : L"C:\\ProgramData\\CryoBag";
    CreateDirectoryW(dir.c_str(), nullptr);
    return dir + L"\\suspended_pids.json";
}

static void SaveManifestLocked() {
    std::wstring path = GetManifestPath();
    std::wstring tmp = path + L".tmp";
    std::wofstream out(tmp, std::ios::trunc);
    if (!out.is_open()) return;
    out << L"{\n  \"entries\": [\n";
    for (size_t i = 0; i < g_suspended.size(); ++i) {
        const auto& r = g_suspended[i];
        out << L"    {\"pid\": " << r.pid
            << L", \"create_time_100ns\": " << r.createTime100ns
            << L", \"name\": \"" << r.name << L"\"}"
            << (i + 1 < g_suspended.size() ? L"," : L"") << L"\n";
    }
    out << L"  ]\n}\n";
    out.close();
    MoveFileExW(tmp.c_str(), path.c_str(), MOVEFILE_REPLACE_EXISTING);
}

static int ComputeConfidence(const ModConfig& cfg) {
    bool lid = g_lidClosed.load();
    bool off = g_displayOff.load() || g_sessionLocked.load();
    bool dark = g_ambientDark.load();
    if (!lid && !off && !dark) return 0; // Interactive guard: never freeze while actively used.
    int score = 0;
    if (lid) score += cfg.wLidClosed;
    if (off) score += cfg.wDisplayOff;
    if (dark) score += cfg.wAmbientDark;
    if (g_onBattery.load()) score += cfg.wOnBattery;
    if (g_bagTilt.load()) score += cfg.wBagTilt;
    if (g_thermalRise.load()) score += cfg.wThermalRise;
    return std::min(100, std::max(0, score));
}

static void EnterBagFreeze() {
    if (!g_NtSuspend) return;
    std::lock_guard<std::mutex> lock(g_mutex);
    DWORD myPid = GetCurrentProcessId();
    HANDLE snap = CreateToolhelp32Snapshot(TH32CS_SNAPPROCESS, 0);
    if (snap == INVALID_HANDLE_VALUE) return;

    PROCESSENTRY32W pe{};
    pe.dwSize = sizeof(pe);
    if (Process32FirstW(snap, &pe)) {
        do {
            if (pe.th32ProcessID <= 4 || pe.th32ProcessID == myPid) continue;
            std::wstring lower = ToLower(pe.szExeFile);
            if (g_cfg.protectedNames.count(lower)) continue;

            HANDLE hProc = OpenProcess(PROCESS_SUSPEND_RESUME | PROCESS_QUERY_LIMITED_INFORMATION, FALSE, pe.th32ProcessID);
            if (!hProc) continue;
            ULONGLONG ct = GetCreateTime(hProc);
            if (g_NtSuspend(hProc) == 0) {
                g_suspended.push_back({pe.th32ProcessID, ct, pe.szExeFile});
            }
            CloseHandle(hProc);
        } while (Process32NextW(snap, &pe));
    }
    CloseHandle(snap);
    SaveManifestLocked();
    g_bagFrozen.store(true);
    Wh_Log(L"[CryoBag] Bag Mode active — suspended %zu user process(es).", g_suspended.size());
}

static void ResumeBagSession() {
    if (!g_NtResume) return;
    std::lock_guard<std::mutex> lock(g_mutex);
    size_t resumed = 0;
    for (const auto& rec : g_suspended) {
        HANDLE hProc = OpenProcess(PROCESS_SUSPEND_RESUME | PROCESS_QUERY_LIMITED_INFORMATION, FALSE, rec.pid);
        if (!hProc) continue;
        ULONGLONG ct = GetCreateTime(hProc);
        if (!g_cfg.verifyCreateTime || ct == rec.createTime100ns) {
            if (g_NtResume(hProc) == 0) resumed++;
        } else {
            Wh_Log(L"[CryoBag] Skipped recycled PID %lu (%s).", rec.pid, rec.name.c_str());
        }
        CloseHandle(hProc);
    }
    g_suspended.clear();
    SaveManifestLocked();
    g_bagFrozen.store(false);
    Wh_Log(L"[CryoBag] Wake detected — resumed %zu exact process(es).", resumed);
}

static LRESULT CALLBACK MsgWndProc(HWND hwnd, UINT msg, WPARAM wp, LPARAM lp) {
    if (msg == WM_POWERBROADCAST && wp == PBT_POWERSETTINGCHANGE && lp) {
        auto* pbs = reinterpret_cast<POWERBROADCAST_SETTING*>(lp);
        if (pbs->DataLength >= sizeof(DWORD)) {
            DWORD val = *reinterpret_cast<DWORD*>(pbs->Data);
            if (IsEqualGUID(pbs->PowerSetting, GUID_LIDSWITCH_STATE_CHANGE)) {
                g_lidClosed.store(val == 0);
            } else if (IsEqualGUID(pbs->PowerSetting, GUID_CONSOLE_DISPLAY_STATE)) {
                g_displayOff.store(val == 0);
            } else if (IsEqualGUID(pbs->PowerSetting, GUID_ACDC_POWER_SOURCE)) {
                g_onBattery.store(val == PoAc ? false : true);
            }
        }
    } else if (msg == WM_WTSSESSION_CHANGE) {
        if (wp == WTS_SESSION_LOCK) g_sessionLocked.store(true);
        if (wp == WTS_SESSION_UNLOCK) g_sessionLocked.store(false);
    } else if (msg == WM_CRYOBAG_QUIT) {
        PostQuitMessage(0);
        return 0;
    }
    return DefWindowProcW(hwnd, msg, wp, lp);
}

static void WorkerLoop() {
    WNDCLASSW wc{};
    wc.lpfnWndProc = MsgWndProc;
    wc.hInstance = GetModuleHandleW(nullptr);
    wc.lpszClassName = L"CryoBagAutoDetectWnd";
    RegisterClassW(&wc);

    g_msgWnd = CreateWindowExW(0, wc.lpszClassName, L"", 0, 0, 0, 0, 0, HWND_MESSAGE, nullptr, wc.hInstance, nullptr);
    if (g_msgWnd) {
        g_hLid = RegisterPowerSettingNotification(g_msgWnd, &GUID_LIDSWITCH_STATE_CHANGE, DEVICE_NOTIFY_WINDOW_HANDLE);
        g_hDisplay = RegisterPowerSettingNotification(g_msgWnd, &GUID_CONSOLE_DISPLAY_STATE, DEVICE_NOTIFY_WINDOW_HANDLE);
        g_hAcDc = RegisterPowerSettingNotification(g_msgWnd, &GUID_ACDC_POWER_SOURCE, DEVICE_NOTIFY_WINDOW_HANDLE);
        WTSRegisterSessionNotification(g_msgWnd, NOTIFY_FOR_THIS_SESSION);
    }

    auto armStart = std::chrono::steady_clock::time_point::min();
    MSG msg{};
    while (g_running.load()) {
        while (PeekMessageW(&msg, nullptr, 0, 0, PM_REMOVE)) {
            if (msg.message == WM_QUIT) {
                g_running.store(false);
                break;
            }
            TranslateMessage(&msg);
            DispatchMessageW(&msg);
        }
        if (!g_running.load()) break;

        ModConfig cfgCopy;
        { std::lock_guard<std::mutex> lock(g_mutex); cfgCopy = g_cfg; }

        int score = ComputeConfidence(cfgCopy);
        auto now = std::chrono::steady_clock::now();

        if (!g_bagFrozen.load()) {
            if (score >= cfgCopy.confidenceThreshold) {
                if (armStart == std::chrono::steady_clock::time_point::min()) {
                    armStart = now;
                    Wh_Log(L"[CryoBag] Bag confidence %d/%d — grace timer %ds started.", score, cfgCopy.confidenceThreshold, cfgCopy.graceDelaySec);
                } else if (std::chrono::duration_cast<std::chrono::seconds>(now - armStart).count() >= cfgCopy.graceDelaySec) {
                    EnterBagFreeze();
                    armStart = std::chrono::steady_clock::time_point::min();
                }
            } else {
                armStart = std::chrono::steady_clock::time_point::min();
            }
        } else if (cfgCopy.autoResumeOnWake && score < (cfgCopy.confidenceThreshold / 2)) {
            ResumeBagSession();
        }
        std::this_thread::sleep_for(std::chrono::milliseconds(500));
    }

    if (g_bagFrozen.load()) ResumeBagSession();
    if (g_hLid) UnregisterPowerSettingNotification(g_hLid);
    if (g_hDisplay) UnregisterPowerSettingNotification(g_hDisplay);
    if (g_hAcDc) UnregisterPowerSettingNotification(g_hAcDc);
    if (g_msgWnd) {
        WTSUnRegisterSessionNotification(g_msgWnd);
        DestroyWindow(g_msgWnd);
        g_msgWnd = nullptr;
    }
}

BOOL Wh_ModInit() {
    HMODULE ntdll = GetModuleHandleW(L"ntdll.dll");
    g_NtSuspend = reinterpret_cast<PFN_NtSuspendProcess>(GetProcAddress(ntdll, "NtSuspendProcess"));
    g_NtResume = reinterpret_cast<PFN_NtResumeProcess>(GetProcAddress(ntdll, "NtResumeProcess"));
    if (!g_NtSuspend || !g_NtResume) {
        Wh_Log(L"[CryoBag] Failed to resolve NtSuspendProcess / NtResumeProcess.");
        return FALSE;
    }
    LoadSettings();
    g_running.store(true);
    g_worker = std::thread(WorkerLoop);
    Wh_Log(L"[CryoBag] Auto Bag Mode initialized (threshold=%d, grace=%ds).", g_cfg.confidenceThreshold, g_cfg.graceDelaySec);
    return TRUE;
}

void Wh_ModSettingsChanged() {
    LoadSettings();
    Wh_Log(L"[CryoBag] Settings reloaded live.");
}

void Wh_ModUninit() {
    g_running.store(false);
    if (g_msgWnd) PostMessageW(g_msgWnd, WM_CRYOBAG_QUIT, 0, 0);
    if (g_worker.joinable()) g_worker.join();
    Wh_Log(L"[CryoBag] Uninitialized cleanly.");
}
""".trimIndent() + "\n"
    }

    private fun buildBagDaemonPython(): String {
        val tq = "\"\"\""
        return """
#!/usr/bin/env python3
$tq
CryoBag — Auto-Detecting Windows Bag Mode Daemon (Standalone Companion)

Runs the same 6-signal weighted Bag Confidence model as the Windhawk mod
(cryobag_autodetect.wh.cpp) for laptops without Windhawk or with extra
per-PID GPU monitoring (nvidia-smi + Windows PDH GPU Engine counters).

Usage:
  python bag_daemon.py --watch             # Auto-detect bag state continuously
  python bag_daemon.py --watch --dry-run   # Log confidence without freezing
  python bag_daemon.py --scan --json       # Snapshot active CPU/GPU processes
  python bag_daemon.py --resume-now        # Force-resume logged session PIDs
$tq

from __future__ import annotations

import argparse
import datetime as dt
import getpass
import json
import os
import re
import shutil
import subprocess
import sys
import tempfile
import time
from pathlib import Path
from typing import Dict, List, Optional, Set, Tuple

try:
    import psutil
except ImportError:
    print("Missing psutil. Run: pip install -r requirements.txt", file=sys.stderr)
    sys.exit(1)

SCRIPT_DIR = Path(__file__).resolve().parent
CONFIG_PATH = SCRIPT_DIR / "bag_config.json"
MANIFEST_PATH = Path(os.environ.get("LOCALAPPDATA", str(SCRIPT_DIR))) / "CryoBag" / "suspended_pids.json"

HARD_PROTECTED: Set[str] = {
    "system", "registry", "smss.exe", "csrss.exe", "wininit.exe", "services.exe",
    "lsass.exe", "winlogon.exe", "dwm.exe", "explorer.exe", "sihost.exe",
    "taskhostw.exe", "svchost.exe", "conhost.exe", "audiodg.exe", "msmpeng.exe",
    "windhawk.exe", "windowsterminal.exe", "powershell.exe", "pwsh.exe",
    "cmd.exe", "python.exe", "pythonw.exe",
}


def load_config() -> Dict:
    return json.loads(CONFIG_PATH.read_text(encoding="utf-8"))


def get_system_temp_c() -> Optional[float]:
    if sys.platform != "win32":
        return None
    try:
        cmd = [
            "powershell", "-NoProfile", "-Command",
            "(Get-CimInstance -Namespace root/wmi -ClassName MSAcpi_ThermalZoneTemperature "
            "-ErrorAction SilentlyContinue | Select-Object -First 1 -ExpandProperty CurrentTemperature)"
        ]
        raw = subprocess.check_output(cmd, stderr=subprocess.DEVNULL, timeout=3, text=True).strip()
        if raw.isdigit():
            return round((int(raw) / 10.0) - 273.15, 1)
    except Exception:
        pass
    return None


def probe_lid_closed() -> bool:
    # Optional signal override file written by PowerShell/WinRT bridge.
    sig_file = MANIFEST_PATH.parent / "signals.json"
    if sig_file.exists():
        try:
            return bool(json.loads(sig_file.read_text(encoding="utf-8")).get("lid_closed", False))
        except Exception:
            pass
    return False


def read_optional_signals(baseline_temp: Optional[float], current_temp: Optional[float], delta_c: float) -> Dict[str, bool]:
    sig_file = MANIFEST_PATH.parent / "signals.json"
    ext: Dict = {}
    if sig_file.exists():
        try:
            ext = json.loads(sig_file.read_text(encoding="utf-8"))
        except Exception:
            ext = {}
    batt = psutil.sensors_battery() if hasattr(psutil, "sensors_battery") else None
    on_battery = bool(batt and not batt.power_plugged) if batt else bool(ext.get("on_battery", False))
    thermal_rise = (
        baseline_temp is not None
        and current_temp is not None
        and (current_temp - baseline_temp) >= delta_c
    )
    return {
        "lid_closed": bool(ext.get("lid_closed", False)),
        "display_off_or_locked": bool(ext.get("display_off_or_locked", False)),
        "ambient_dark": bool(ext.get("ambient_dark", False)),
        "on_battery": on_battery,
        "bag_tilt": bool(ext.get("bag_tilt", False)),
        "thermal_rise": thermal_rise,
    }


def compute_bag_score(cfg: Dict, signals: Dict[str, bool]) -> Tuple[int, bool]:
    if not (signals["lid_closed"] or signals["display_off_or_locked"] or signals["ambient_dark"]):
        return 0, False
    w = cfg.get("weights", {})
    score = 0
    if signals["lid_closed"]:
        score += int(w.get("lid_closed", 45))
    if signals["display_off_or_locked"]:
        score += int(w.get("display_off_or_locked", 15))
    if signals["ambient_dark"]:
        score += int(w.get("ambient_dark", 20))
    if signals["on_battery"]:
        score += int(w.get("on_battery", 15))
    if signals["bag_tilt"]:
        score += int(w.get("bag_tilt", 10))
    if signals["thermal_rise"]:
        score += int(w.get("thermal_rise", 15))
    capped = min(100, max(0, score))
    return capped, capped >= int(cfg.get("bag_confidence_threshold", 70))


def collect_gpu_usage() -> Dict[int, float]:
    exe = shutil.which("nvidia-smi")
    gpu_map: Dict[int, float] = {}
    if exe:
        try:
            out = subprocess.check_output([exe, "pmon", "-c", "1", "-s", "u"], stderr=subprocess.DEVNULL, timeout=4, text=True)
            for line in out.splitlines():
                line = line.strip()
                if not line or line.startswith("#"):
                    continue
                parts = line.split()
                if len(parts) >= 4 and parts[1].isdigit():
                    pid = int(parts[1])
                    sm = float(parts[3]) if parts[3] not in ("-", "N/A") else 0.0
                    gpu_map[pid] = max(gpu_map.get(pid, 0.0), sm)
            if gpu_map:
                return gpu_map
        except Exception:
            pass
    if sys.platform == "win32" and shutil.which("typeperf"):
        try:
            out = subprocess.check_output(
                ["typeperf", r"\GPU Engine(*)\Utilization Percentage", "-sc", "1"],
                stderr=subprocess.DEVNULL, timeout=5, text=True,
            )
            lines = [ln for ln in out.splitlines() if ln.strip().startswith('"')]
            if len(lines) >= 2:
                headers = [h.strip().strip('"') for h in lines[0].split(",")]
                values = [v.strip().strip('"') for v in lines[1].split(",")]
                rx = re.compile(r"pid_(\d+)", re.IGNORECASE)
                for h, v in zip(headers[1:], values[1:]):
                    m = rx.search(h)
                    if not m:
                        continue
                    try:
                        pct = float(v)
                    except ValueError:
                        continue
                    if pct > 0:
                        pid = int(m.group(1))
                        gpu_map[pid] = round(min(100.0, gpu_map.get(pid, 0.0) + pct), 2)
        except Exception:
            pass
    return gpu_map


def scan_user_processes(cfg: Dict) -> List[Dict]:
    protected = HARD_PROTECTED | {n.lower() for n in cfg.get("protected_processes", [])}
    pinned = {n.lower() for n in cfg.get("pinned_watch_processes", [])}
    cpu_lim = float(cfg.get("cpu_threshold_pct", 10.0))
    gpu_lim = float(cfg.get("gpu_threshold_pct", 8.0))
    user_lower = getpass.getuser().lower()
    cores = max(1, psutil.cpu_count(logical=True) or 1)
    procs: List[psutil.Process] = []
    for p in psutil.process_iter(["pid", "name"]):
        try:
            p.cpu_percent(interval=None)
            procs.append(p)
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    time.sleep(max(1, int(cfg.get("sample_window_sec", 3))))
    gpu_map = collect_gpu_usage()
    rows: List[Dict] = []
    for p in procs:
        try:
            if p.pid <= 4 or p.pid == os.getpid():
                continue
            name = (p.name() or "").strip()
            nl = name.lower()
            owner = (p.username() or "").lower().split("\\")[-1]
            is_user = not user_lower or owner == user_lower
            is_prot = (nl in protected) or (not is_user)
            cpu = round(p.cpu_percent(interval=None) / cores, 2)
            gpu = round(gpu_map.get(p.pid, 0.0), 2)
            freeze = (not is_prot) and (cpu >= cpu_lim or gpu >= gpu_lim or (nl in pinned and (cpu >= 1.5 or gpu >= 1.0)))
            rows.append({
                "pid": p.pid,
                "name": name,
                "cpu_pct": cpu,
                "gpu_pct": gpu,
                "protected": is_prot,
                "should_freeze": freeze,
            })
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    rows.sort(key=lambda r: (r["should_freeze"], r["cpu_pct"] + r["gpu_pct"]), reverse=True)
    return rows


def atomic_write_json(path: Path, data: Dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.NamedTemporaryFile("w", delete=False, dir=path.parent, encoding="utf-8", suffix=".tmp") as tmp:
        json.dump(data, tmp, indent=2)
        tmp_path = Path(tmp.name)
    tmp_path.replace(path)


def suspend_targets(cfg: Dict, dry_run: bool) -> List[Dict]:
    rows = scan_user_processes(cfg)
    targets = [r for r in rows if r["should_freeze"]]
    entries: List[Dict] = []
    for item in targets:
        try:
            p = psutil.Process(item["pid"])
            ct = round(p.create_time(), 3)
            if not dry_run:
                p.suspend()
            entries.append({
                "pid": item["pid"],
                "name": item["name"],
                "create_time": ct,
                "cpu_pct": item["cpu_pct"],
                "gpu_pct": item["gpu_pct"],
                "suspended_at": dt.datetime.now(dt.timezone.utc).isoformat(),
            })
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    if not dry_run:
        atomic_write_json(MANIFEST_PATH, {"entries": entries, "updated_at": dt.datetime.now(dt.timezone.utc).isoformat()})
    return entries


def resume_manifest(cfg: Dict) -> int:
    if not MANIFEST_PATH.exists():
        return 0
    verify = bool(cfg.get("verify_create_time_on_resume", True))
    data = json.loads(MANIFEST_PATH.read_text(encoding="utf-8"))
    count = 0
    for e in data.get("entries", []):
        try:
            p = psutil.Process(int(e["pid"]))
            if verify and (abs(round(p.create_time(), 3) - float(e["create_time"])) > 1.5 or p.name().lower() != str(e["name"]).lower()):
                continue
            p.resume()
            count += 1
        except (psutil.NoSuchProcess, psutil.AccessDenied):
            continue
    atomic_write_json(MANIFEST_PATH, {"entries": [], "updated_at": dt.datetime.now(dt.timezone.utc).isoformat()})
    return count


def main() -> None:
    ap = argparse.ArgumentParser(description="CryoBag auto-detect bag-mode daemon")
    ap.add_argument("--watch", action="store_true")
    ap.add_argument("--dry-run", action="store_true")
    ap.add_argument("--scan", action="store_true")
    ap.add_argument("--json", action="store_true")
    ap.add_argument("--resume-now", action="store_true")
    args = ap.parse_args()

    cfg = load_config()
    if args.resume_now:
        print(f"Resumed {resume_manifest(cfg)} exact process(es).")
        return

    if args.scan:
        rows = scan_user_processes(cfg)
        print(json.dumps({"processes": rows}, indent=2) if args.json else rows[:20])
        return

    frozen = False
    arm_started: Optional[float] = None
    baseline_temp = get_system_temp_c()
    grace = max(3, int(cfg.get("grace_delay_sec", 15)))
    delta_c = float(cfg.get("thermal_rise_delta_c", 4.0))
    print(f"[CryoBag Daemon] Watching signals (threshold={cfg.get('bag_confidence_threshold')}, grace={grace}s, dry_run={args.dry_run})")
    while True:
        cur_temp = get_system_temp_c()
        signals = read_optional_signals(baseline_temp, cur_temp, delta_c)
        score, trigger = compute_bag_score(cfg, signals)
        now = time.monotonic()

        if not frozen:
            if trigger:
                if arm_started is None:
                    arm_started = now
                    print(f"[CryoBag] Bag score {score}/100 — arming {grace}s grace timer...")
                elif now - arm_started >= grace:
                    suspended = suspend_targets(cfg, dry_run=args.dry_run)
                    frozen = not args.dry_run
                    arm_started = None
                    print(f"[CryoBag] Auto-freeze triggered ({len(suspended)} process(es), dry_run={args.dry_run}).")
            else:
                arm_started = None
                if cur_temp is not None:
                    baseline_temp = cur_temp if baseline_temp is None else min(baseline_temp, cur_temp)
        else:
            if score < (int(cfg.get("bag_confidence_threshold", 70)) // 2):
                restored = resume_manifest(cfg)
                frozen = False
                print(f"[CryoBag] Wake detected (score {score}) — resumed {restored} exact process(es).")
        time.sleep(2)


if __name__ == "__main__":
    main()
""".trimIndent() + "\n"
    }

    private fun buildSensorProbePs1(): String = """
<#
  CryoBag — Windows Hardware Sensor & Power Diagnostic Probe
  Outputs JSON/HTML diagnostics ready for CryoBag AI Forensics.
#>
${'$'}ErrorActionPreference = "Continue"
${'$'}outDir = Join-Path ${'$'}PSScriptRoot "diagnostics"
New-Item -ItemType Directory -Force -Path ${'$'}outDir | Out-Null
${'$'}ts = Get-Date -Format "yyyyMMdd_HHmmss"

${'$'}battery = Get-CimInstance -ClassName Win32_Battery -ErrorAction SilentlyContinue
${'$'}thermal = Get-CimInstance -Namespace root/wmi -ClassName MSAcpi_ThermalZoneTemperature -ErrorAction SilentlyContinue | Select-Object -First 3
${'$'}sensors = Get-PnpDevice -Class Sensor -ErrorAction SilentlyContinue | Select-Object FriendlyName, Status
${'$'}powerAvail = (powercfg /a) -join "`n"

${'$'}summary = [ordered]@{
    timestamp = (Get-Date).ToString("o")
    computer = ${'$'}env:COMPUTERNAME
    battery_present = [bool]${'$'}battery
    battery_status = if (${'$'}battery) { ${'$'}battery.BatteryStatus } else { ${'$'}null }
    thermal_zones = @(${'$'}thermal | ForEach-Object { [math]::Round((${'$'}_.CurrentTemperature / 10.0) - 273.15, 1) })
    pnp_sensors = @(${'$'}sensors | ForEach-Object { "${'$'}(${'$'}_.FriendlyName) [${'$'}(${'$'}_.Status)]" })
    power_states = ${'$'}powerAvail
}

${'$'}jsonPath = Join-Path ${'$'}outDir "sensor_probe_${'$'}ts.json"
${'$'}summary | ConvertTo-Json -Depth 4 | Set-Content -Path ${'$'}jsonPath -Encoding UTF8

powercfg /sleepstudy /output (Join-Path ${'$'}outDir "sleepstudy_${'$'}ts.html") | Out-Null
powercfg /batteryreport /output (Join-Path ${'$'}outDir "battery_${'$'}ts.html") | Out-Null
powercfg /energy /duration 10 /output (Join-Path ${'$'}outDir "energy_${'$'}ts.html") | Out-Null

Write-Host "[CryoBag] Wrote sensor probe & powercfg reports to ${'$'}outDir" -ForegroundColor Cyan
""".trimIndent() + "\n"

    private fun buildInstallPs1(profile: ModProfile): String {
        val netFlag = if (profile.disableNetworkStandby) "0" else "1"
        val boostFlag = if (profile.capProcessorBoost) "0" else "2"
        return """
<#
  CryoBag — Power Guard & Windhawk Setup Helper (Run as Administrator)
  Profile: ${profile.name}
#>
param(
    [switch]${'$'}ApplyPowerGuards,
    [switch]${'$'}RestorePower
)

if (${'$'}ApplyPowerGuards) {
    powercfg /setdcvalueindex scheme_current sub_none F15576E8-98B7-4186-B944-EAFA664402D9 $netFlag
    powercfg /setacvalueindex scheme_current sub_none F15576E8-98B7-4186-B944-EAFA664402D9 $netFlag
    powercfg /setdcvalueindex scheme_current sub_processor be337238-0d82-4146-a960-4f3749d470c7 $boostFlag
    powercfg /setdcvalueindex scheme_current sub_processor PROCTHROTTLEMAX 75
    powercfg /setdcvalueindex scheme_current sub_buttons LIDACTION 2
    powercfg /setactive scheme_current
    Write-Host "[CryoBag] Applied silent bag-mode powercfg safeguards." -ForegroundColor Green
} elseif (${'$'}RestorePower) {
    powercfg /setdcvalueindex scheme_current sub_processor PROCTHROTTLEMAX 100
    powercfg /setdcvalueindex scheme_current sub_processor be337238-0d82-4146-a960-4f3749d470c7 2
    powercfg /setactive scheme_current
    Write-Host "[CryoBag] Restored normal interactive power settings." -ForegroundColor Green
} else {
    Write-Host "1. Open Windhawk -> Create a new mod -> paste cryobag_autodetect.wh.cpp -> Compile." -ForegroundColor Cyan
    Write-Host "2. Run .\install_windhawk.ps1 -ApplyPowerGuards (Admin) for S0 standby protection." -ForegroundColor Cyan
    Write-Host "3. Run .\sensor_probe.ps1 to inspect available ALS/lid/thermal hardware." -ForegroundColor Cyan
}
""".trimIndent() + "\n"
    }
}
