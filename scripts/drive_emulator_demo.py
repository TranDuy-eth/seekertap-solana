#!/usr/bin/env python3
"""
Automated UIAutomator + Screenrecord E2E driver for SeekerTap on Android Emulator.
Walks through:
1. Live CoinGecko POS checkout quote & Solana Pay QR
2. Seeker Connect -> Solana Mobile Fake Wallet MWA authorization
3. Pay & Sign -> Fake Wallet MWA transaction signing -> Verified Signed Payment Receipt
4. Token Safety X-Ray & 24h OHLCV sparkline
5. Native Push Alert notification & 1-tap POS deep link
6. Seeker Hub wallet valuation & Home-Screen Widget sync
"""

import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET
from pathlib import Path

OUT_DIR = Path("demo-artifacts")
SHOTS_DIR = OUT_DIR / "screenshots"
SHOTS_DIR.mkdir(parents=True, exist_ok=True)


def run_adb(*args: str, check: bool = False) -> subprocess.CompletedProcess:
    return subprocess.run(
        ["adb", *args],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
        check=check,
    )


def screencap(filename: str) -> None:
    res = subprocess.run(["adb", "exec-out", "screencap", "-p"], stdout=subprocess.PIPE, check=True)
    out_path = SHOTS_DIR / filename
    out_path.write_bytes(res.stdout)
    print(f"[screencap] Saved {out_path} ({len(res.stdout)} bytes)")


def dump_ui() -> ET.Element | None:
    run_adb("shell", "uiautomator", "dump", "/sdcard/ui.xml")
    res = run_adb("exec-out", "cat", "/sdcard/ui.xml")
    raw = res.stdout.decode("utf-8", errors="ignore").strip()
    idx = raw.find("<hierarchy")
    if idx == -1:
        return None
    try:
        return ET.fromstring(raw[idx:])
    except ET.ParseError:
        return None


def parse_bounds(bounds: str) -> tuple[int, int] | None:
    m = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", bounds or "")
    if not m:
        return None
    x1, y1, x2, y2 = map(int, m.groups())
    return (x1 + x2) // 2, (y1 + y2) // 2


def find_node(root: ET.Element | None, predicate) -> ET.Element | None:
    if root is None:
        return None
    for node in root.iter("node"):
        if predicate(node):
            return node
    return None


def wait_for(predicate, timeout: float = 15.0, scroll_if_missing: bool = False) -> ET.Element | None:
    deadline = time.time() + timeout
    swiped = 0
    while time.time() < deadline:
        root = dump_ui()
        if dismiss_any_system_dialog(root):
            time.sleep(0.8)
            continue
        node = find_node(root, predicate)
        if node is not None:
            return node
        if scroll_if_missing and swiped < 2:
            run_adb("shell", "input", "swipe", "540", "1750", "540", "700", "350")
            swiped += 1
        time.sleep(1.0)
    return None


def tap_node(node: ET.Element, label: str) -> None:
    coords = parse_bounds(node.attrib.get("bounds", ""))
    if not coords:
        raise RuntimeError(f"Could not parse bounds for {label}: {node.attrib}")
    x, y = coords
    print(f"[tap] {label} @ ({x}, {y})")
    run_adb("shell", "input", "tap", str(x), str(y), check=True)


def wait_and_tap(predicate, label: str, timeout: float = 15.0, scroll_if_missing: bool = False) -> None:
    node = wait_for(predicate, timeout=timeout, scroll_if_missing=scroll_if_missing)
    if node is None:
        root = dump_ui()
        snippet = ""
        if root is not None:
            texts = [
                f"{n.attrib.get('package','')}|{n.attrib.get('resource-id','')}|{n.attrib.get('content-desc','')}|{n.attrib.get('text','')}"
                for n in root.iter("node")
                if any(n.attrib.get(k) for k in ("resource-id", "content-desc", "text"))
            ]
            snippet = "\n".join(texts[:40])
        raise RuntimeError(f"Timeout waiting for node '{label}'. Visible UI:\n{snippet}")
    tap_node(node, label)


def dismiss_any_system_dialog(root: ET.Element | None = None) -> bool:
    if root is None:
        root = dump_ui()
    if root is None:
        return False
    anr_btn = find_node(
        root,
        lambda n: n.attrib.get("resource-id") in ("android:id/aerr_close", "android:id/aerr_wait")
        or (n.attrib.get("package") == "android" and n.attrib.get("text") in ("Close app", "OK")),
    )
    if anr_btn is not None:
        tap_node(anr_btn, "Dismiss system/ANR dialog")
        time.sleep(1.0)
        return True
    btn = find_node(
        root,
        lambda n: n.attrib.get("package", "") in ("com.google.android.permissioncontroller", "com.android.permissioncontroller")
        and n.attrib.get("text", "") in ("Allow", "While using the app"),
    )
    if btn is not None:
        tap_node(btn, "Permission Allow")
        time.sleep(1.0)
        return True
    return False


def main() -> int:
    print("[init] Launching SeekerTap...")
    run_adb("shell", "am", "force-stop", "com.seekertap.solana")
    run_adb("shell", "am", "force-stop", "com.solana.mobilewalletadapter.fakewallet")
    run_adb("shell", "am", "start", "-W", "-n", "com.seekertap.solana/.MainActivity", check=True)

    time.sleep(2.5)
    for _ in range(3):
        if not dismiss_any_system_dialog():
            break

    print("[step 1] Waiting for live CoinGecko quote to settle...")
    quote_node = wait_for(
        lambda n: "NFC BEAM READY" in n.attrib.get("text", "") or "Pay & Sign with Seeker Connect" in n.attrib.get("text", ""),
        timeout=25.0,
    )
    if quote_node is None:
        print("[warn] Quote node text did not appear within 25s; continuing anyway.")
    dismiss_any_system_dialog()
    time.sleep(2.0)

    print("[record] Starting emulator screenrecord...")
    rec_proc = subprocess.Popen(
        ["adb", "shell", "screenrecord", "--size", "720x1600", "--bit-rate", "6000000", "/sdcard/raw-mwa-demo.mp4"],
        stdout=subprocess.PIPE,
        stderr=subprocess.PIPE,
    )
    time.sleep(1.5)
    screencap("01-pos-live-quote.png")

    print("[step 2] Connecting wallet via Seeker Connect -> Fake Wallet MWA...")
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "btn_connect_wallet"
        or n.attrib.get("text", "").strip() == "Connect with Seeker",
        label="btn_connect_wallet",
        timeout=15.0,
    )

    wait_for(
        lambda n: n.attrib.get("package") == "com.solana.mobilewalletadapter.fakewallet"
        and n.attrib.get("resource-id", "").endswith(":id/btn_authorize"),
        timeout=20.0,
    )
    time.sleep(2.5)
    screencap("02-mwa-authorize.png")

    wait_and_tap(
        lambda n: n.attrib.get("package") == "com.solana.mobilewalletadapter.fakewallet"
        and n.attrib.get("resource-id", "").endswith(":id/btn_authorize"),
        label="Fake Wallet Authorize dApp",
        timeout=10.0,
    )

    wait_for(
        lambda n: n.attrib.get("package") == "com.seekertap.solana",
        timeout=15.0,
    )
    time.sleep(1.8)

    print("[step 3] Paying & signing Solana transaction via MWA...")
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "btn_pay_sign"
        or n.attrib.get("text") == "Pay & Sign with Seeker Connect",
        label="btn_pay_sign",
        timeout=15.0,
        scroll_if_missing=True,
    )

    wait_for(
        lambda n: n.attrib.get("package") == "com.solana.mobilewalletadapter.fakewallet"
        and n.attrib.get("resource-id", "").endswith(":id/btn_authorize"),
        timeout=22.0,
    )
    time.sleep(2.0)
    screencap("03-mwa-sign-transaction.png")

    wait_and_tap(
        lambda n: n.attrib.get("package") == "com.solana.mobilewalletadapter.fakewallet"
        and n.attrib.get("resource-id", "").endswith(":id/btn_authorize"),
        label="Fake Wallet Sign Transaction",
        timeout=10.0,
    )

    wait_for(
        lambda n: n.attrib.get("package") == "com.seekertap.solana",
        timeout=15.0,
    )
    time.sleep(1.5)
    run_adb("shell", "input", "swipe", "540", "1750", "540", "650", "400")
    receipt_node = wait_for(
        lambda n: "Verified Signed Payment Receipt" in n.attrib.get("text", ""),
        timeout=12.0,
        scroll_if_missing=True,
    )
    if receipt_node is None:
        screencap("04-error-missing-receipt.png")
        raise RuntimeError("MWA signing returned to SeekerTap, but 'Verified Signed Payment Receipt' was not rendered!")
    time.sleep(2.5)
    screencap("04-pos-signed-receipt.png")

    print("[step 4] Opening Scan & X-Ray tab...")
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "Scan & X-Ray" or n.attrib.get("text") == "Scan & X-Ray",
        label="Tab Scan & X-Ray",
        timeout=10.0,
    )
    time.sleep(2.8)
    run_adb("shell", "input", "swipe", "540", "1650", "540", "950", "350")
    time.sleep(2.0)
    screencap("05-token-xray-safety.png")

    print("[step 5] Opening Alerts tab & firing native push alert...")
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "Alerts" or n.attrib.get("text") == "Alerts",
        label="Tab Alerts",
        timeout=10.0,
    )
    time.sleep(1.5)
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "btn_test_alert" or n.attrib.get("text") == "Test Push Alert",
        label="btn_test_alert",
        timeout=10.0,
        scroll_if_missing=True,
    )
    time.sleep(1.5)
    run_adb("shell", "cmd", "statusbar", "expand-notifications")
    time.sleep(2.2)
    screencap("06-push-alert-notification.png")
    run_adb("shell", "cmd", "statusbar", "collapse")
    time.sleep(1.2)

    print("[step 6] Opening Seeker Hub tab & syncing home widget...")
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "Seeker Hub" or n.attrib.get("text") == "Seeker Hub",
        label="Tab Seeker Hub",
        timeout=10.0,
    )
    time.sleep(2.0)
    wait_and_tap(
        lambda n: n.attrib.get("content-desc") == "btn_sync_widget"
        or n.attrib.get("text") == "Sync Android Home-Screen Widget",
        label="btn_sync_widget",
        timeout=10.0,
        scroll_if_missing=True,
    )
    time.sleep(2.2)
    screencap("07-seeker-hub-wallet.png")

    print("[record] Finalizing MP4 recording...")
    run_adb("shell", "pkill -INT -f screenrecord || killall -2 screenrecord || true")
    for _ in range(25):
        if rec_proc.poll() is not None:
            break
        pid_res = run_adb("shell", "pidof", "screenrecord")
        if not pid_res.stdout.strip():
            break
        time.sleep(0.8)
    try:
        rec_proc.wait(timeout=10)
    except Exception:
        pass
    run_adb("shell", "sync")
    time.sleep(1.0)

    raw_mp4 = OUT_DIR / "raw-mwa-demo.mp4"
    run_adb("pull", "/sdcard/raw-mwa-demo.mp4", str(raw_mp4), check=True)
    size = raw_mp4.stat().st_size if raw_mp4.exists() else 0
    print(f"[done] Pulled {raw_mp4} ({size} bytes)")
    if size < 100_000:
        raise RuntimeError(f"Recorded MP4 unexpectedly small: {size} bytes")
    return 0


if __name__ == "__main__":
    sys.exit(main())
