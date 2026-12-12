"""Keep only assertions from device runs of the exact APK being distributed."""

import hashlib
import json
import os
import re
from pathlib import Path

os.chdir(Path(__file__).resolve().parents[1])
apk = Path("release/Bodao-Android.apk")
digest = hashlib.sha256(apk.read_bytes()).hexdigest()
versions = {
    29: "10",
    30: "11",
    31: "12",
    32: "12L",
    33: "13",
    34: "14",
    35: "15",
    36: "16",
    37: "17",
}
# A successful partial run must not be presented as full UI coverage.
required = {
    "Keystore decryption",
    "persisted 15 min Android minimum",
    "independent list mode",
    "pin after reconnect",
    "system back returns to board",
    "archive action fits on one line",
    "notification opens first unread",
    "partial offline page leaves missing reply unread",
}
results = []
for api, version in versions.items():
    for suffix in ("", "-denied") if api >= 33 else ("",):
        folder = Path("build/results") / f"api-{api}{suffix}"
        record = folder / "results.log"
        fingerprint = folder / "apk.sha256"
        if not record.exists() or not fingerprint.exists():
            continue
        if fingerprint.read_text().split()[0] != digest:
            continue
        raw = record.read_text()
        passed = re.search(r"INSTRUMENTATION_RESULT: result=PASS (\d+)", raw)
        checks = re.findall(r"^INSTRUMENTATION_STATUS: pass=(.+)$", raw, re.MULTILINE)
        if (
            not passed
            or int(passed[1]) != len(checks)
            or len(checks) != len(set(checks))
            or "INSTRUMENTATION_RESULT: result=FAIL" in raw
            or not required.issubset(checks)
            or f"tested Android API {api}" not in checks
            or "INSTRUMENTATION_CODE: -1" not in raw
        ):
            continue
        if "both native notifications present" in checks:
            notifications = True
        elif "no notification before permission" in checks:
            notifications = False
        else:
            raise ValueError(f"Missing notification state for {api}")
        if len(checks) != (60 if notifications else 56):
            raise ValueError(f"Incomplete run for API {api}{suffix}")
        if suffix and notifications:
            raise ValueError(f"Wrong authorization state for {api}{suffix}")
        if any(
            x["api"] == api and x["systemNotifications"] == notifications
            for x in results
        ):
            continue
        screen = folder / "display.txt"
        display = {}
        if screen.is_file():
            info = screen.read_text()
            dims = re.findall(r"(?:Physical|Override) size: (\d+)x(\d+)", info)
            densities = re.findall(r"(?:Physical|Override) density: (\d+)", info)
            if dims and densities:
                w, h = dims[-1]
                display = {
                    "display": {
                        "widthPx": int(w),
                        "heightPx": int(h),
                        "densityDpi": int(densities[-1]),
                    }
                }
        extra = {}
        # If a system dialog intercepted Back, keep the manual keypress visible.
        intervention = folder / "repeated-back.sha256"
        if (
            intervention.is_file()
            and intervention.stat().st_mtime_ns >= record.stat().st_mtime_ns
            and intervention.read_text().strip()
            == hashlib.sha256(record.read_bytes()).hexdigest()
        ):
            extra["repeatedSystemBackAfterDialog"] = True
        results.append(
            {
                **display,
                **extra,
                "api": api,
                "android": version,
                "systemNotifications": notifications,
                "forcedActivityRecreation": "lifecycle=new activity and open database"
                in raw,
                "passed": len(checks),
                "checks": checks,
            }
        )
        print(
            f"Android {version} · API {api} · system alerts {notifications} · passed {len(checks)}"
        )
data = {
    "apkSha256": digest,
    "environment": "Android Emulator, AOSP x86_64",
    "runs": results,
}
path = Path("android/compatibility.json")
path.write_text(json.dumps(data, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
print(len(results), "device results matched this APK.")
