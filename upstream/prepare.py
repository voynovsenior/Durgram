#!/usr/bin/env python3
"""Overlay Gravity on the native dark asset; never alter widgets or networking.
SPDX-License-Identifier: GPL-2.0-or-later
"""
import argparse
import re
import subprocess
from pathlib import Path
from gravity import palette, PRESETS, render

UPSTREAM = "4a0740dc2a41e53bbb563eee9dafdcf3999bb8d7"
def overlay(source, colors):
    # Native themes may have binary wallpaper appended. Preserve it exactly.
    header, separator, wallpaper = source.partition(b"\nWPS\n")
    lines = header.decode("utf-8").splitlines()
    result = []
    for line in lines:
        if line.partition("=")[0] not in colors:
            result.append(line)
    prefix = ("\n".join(result) + "\n") if result else ""
    return (prefix + render(colors)).encode("utf-8").rstrip(b"\n") + (separator + wallpaper if separator else b"\n")

def prepare(root):
    sha = subprocess.check_output(["git", "-C", str(root), "rev-parse", "HEAD"], text=True).strip()
    if sha != UPSTREAM:
        raise SystemExit("Unexpected upstream commit")
    theme_java = root / "TMessagesProj/src/main/java/org/telegram/ui/ActionBar/Theme.java"
    source = theme_java.read_text(encoding="utf-8")
    assets = root / "TMessagesProj/src/main/assets"
    candidates = sorted(p for p in assets.rglob("*.attheme") if p.stem.lower() in {"dark", "night", "nightblack", "darkblue"} and p.name in source)
    if not candidates:
        raise SystemExit("No recognized native dark theme asset; inspect upstream without modifying it")
    colors = palette(*PRESETS["Gravity"])
    # Do not silently write keys unsupported by the pinned theme engine.
    supported = {key: value for key, value in colors.items() if re.search(r'\bkey_' + re.escape(key) + r'\b', source)}
    required = {"windowBackgroundWhite", "actionBarDefault", "chat_wallpaper", "chat_messageTextIn"}
    if not required <= supported.keys():
        raise SystemExit("Required theme keys not available")
    print(f"Supported theme colors: {len(supported)}/{len(colors)}")
    for path in candidates:
        original = path.read_bytes()
        path.write_bytes(overlay(original, supported))
        print("Patched native asset:", path.relative_to(root))
    changed = subprocess.check_output(["git", "-C", str(root), "diff", "--name-only"], text=True).splitlines()
    if set(changed) != {str(p.relative_to(root)) for p in candidates}:
        raise SystemExit("Unexpected source changes")
    subprocess.run(["git", "-C", str(root), "diff", "--check"], check=True)

if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("upstream", type=Path)
    prepare(parser.parse_args().upstream.resolve())
