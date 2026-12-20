#!/usr/bin/env python3
"""Gravity palette for the native Telegram Android theme format.
SPDX-License-Identifier: GPL-2.0-or-later
"""
import argparse
from pathlib import Path
import re

PRESETS = {
    "Gravity": ("000000", "101014", "E8E9EF"),
    "Obsidian": ("000000", "141418", "B7C0CF"),
    "Lunar": ("000000", "14171B", "D6DFED"),
    "Eclipse": ("000000", "17101D", "C5A7FF"),
    "Nebula": ("000000", "10191B", "8BDCD6"),
    "Ember": ("000000", "1D1414", "F0B0A3"),
}

def argb(rgb):
    if not re.fullmatch(r"[0-9a-fA-F]{6}", rgb):
        raise ValueError("RGB must have six hexadecimal digits")
    return int(rgb, 16) - (1 << 24)

def palette(base, panel, accent):
    groups = [
        (base, "windowBackgroundWhite windowBackgroundGray actionBarDefault chat_wallpaper chat_messagePanelBackground chat_inBubble"),
        (panel, "actionBarDefaultSubmenuBackground chat_outBubble chat_inBubbleSelected chat_outBubbleSelected chat_messagePanelShadow profile_actionBackground dialogBackground"),
        ("F2F3F5", "windowBackgroundWhiteBlackText actionBarDefaultTitle actionBarDefaultSearch actionBarDefaultIcon actionBarDefaultSubmenuItem chat_messageTextIn chat_messageTextOut chats_name chat_messagePanelText dialogTextBlack"),
        ("A7A9B2", "windowBackgroundWhiteGrayText windowBackgroundWhiteGrayText2 windowBackgroundWhiteGrayText3 chats_message chats_date chat_inTimeText chat_outTimeText chat_messagePanelHint actionBarDefaultSubtitle dialogTextGray"),
        ("292C33", "divider chat_inBubbleShadow chat_outBubbleShadow"),
        (accent, "windowBackgroundWhiteBlueText windowBackgroundWhiteBlueText2 windowBackgroundWhiteBlueHeader actionBarDefaultSearchPlaceholder chat_messagePanelSend chat_outSentCheck chat_outSentCheckRead chats_actionBackground chats_unreadCounter chat_inReplyLine chat_outReplyLine chat_inReplyNameText chat_outReplyNameText chat_inForwardedNameText chat_outForwardedNameText dialogTextBlue"),
        ("101014", "chats_unreadCounterText chats_actionIcon"),
        ("E78888", "windowBackgroundWhiteRedText dialogTextRed"),
    ]
    colors = {}
    for value, keys in groups:
        for key in keys.split():
            colors[key] = argb(value)
    # Search field background isn't the same as the input foreground.
    colors["actionBarDefaultSearch"] = argb("F2F3F5")
    return colors

def render(colors):
    return "".join(f"{key}={value}\n" for key, value in sorted(colors.items()))

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--out", type=Path, default=Path(__file__).parent / "themes")
    parser.add_argument("--accent", help="Custom six-digit RGB")
    args = parser.parse_args()
    args.out.mkdir(parents=True, exist_ok=True)
    for name, rgb in PRESETS.items():
        (args.out / f"{name}.attheme").write_text(render(palette(*rgb)), encoding="utf-8")
    if args.accent:
        (args.out / "Custom.attheme").write_text(render(palette("000000", "101014", args.accent)), encoding="utf-8")

if __name__ == "__main__":
    main()
