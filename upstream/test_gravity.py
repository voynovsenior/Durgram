import unittest
from prepare import overlay
from gravity import PRESETS, argb, palette, render

class GravityTests(unittest.TestCase):
    def test_signed_android_colors(self):
        self.assertEqual(argb("000000"), -16777216)
        self.assertEqual(argb("FFFFFF"), -1)
        for value in ("#abc", "GGGGGG", "00000000"):
            with self.assertRaises(ValueError):
                argb(value)
    def test_presets_are_black(self):
        for preset in PRESETS.values():
            colors = palette(*preset)
            for key in ("windowBackgroundWhite", "actionBarDefault", "chat_wallpaper"):
                self.assertEqual(colors[key], -16777216)
            self.assertEqual(colors["chat_messageTextIn"], argb("F2F3F5"))
            self.assertGreater(len(colors), 40)
    def test_deterministic_unique_keys(self):
        for preset in PRESETS.values():
            colors = palette(*preset)
            lines = render(colors).splitlines()
            self.assertEqual(len(lines), len(colors))
            self.assertEqual([line.split("=")[0] for line in lines], sorted(colors))
            self.assertTrue(all(-16777216 <= int(line.split("=")[1]) <= -1 for line in lines))
    def test_custom_accent(self):
        self.assertEqual(palette("000000", "101014", "ABCDEF")["chat_messagePanelSend"], argb("ABCDEF"))

    def test_native_overlay_preserves_unspecified_colors_and_wallpaper(self):
        original = b"oldKey=-10\nchat_wallpaper=-42\nWPS\n\xff\x00"
        result = overlay(original, {"chat_wallpaper": -16777216})
        self.assertEqual(result, b"oldKey=-10\nchat_wallpaper=-16777216\nWPS\n\xff\x00")

if __name__ == "__main__":
    unittest.main()
