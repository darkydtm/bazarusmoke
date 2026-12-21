#!/usr/bin/env python3
import re
from pathlib import Path
import subprocess
import tempfile
import unittest


ROOT = Path(__file__).resolve().parents[1]
HUD = ROOT / "src/main/java/bazarusmoke/client/PodHud.java"
TEXTURES = ROOT / "src/main/resources/assets/bazarusmoke/textures"


def run_java(source, *args):
	with tempfile.TemporaryDirectory() as directory:
		path = Path(directory) / "Check.java"
		path.write_text(source, encoding="ascii")
		return subprocess.run(["java", "--source", "17", str(path), *args], capture_output=True, text=True)


class HudResources(unittest.TestCase):
	def test_charge_and_liquid_readings_are_rounded_percentages(self):
		formatter, = re.findall(r"private static String amount\([^\n]*\n[^}]*\}", HUD.read_text(encoding="ascii"))
		result = run_java("""
class Check {
	public static void main(String[] args) {
		check(0, 96, "0%");
		check(1, 3, "33%");
		check(2, 3, "67%");
		check(1, 8, "13%");
		check(24, 24, "100%");
		check(Integer.MAX_VALUE, Integer.MAX_VALUE, "100%");
		check(Integer.MAX_VALUE, 24, "100%");
		check(-1, 24, "-");
		check(0, 0, "-");
	}

	private static void check(int value, int capacity, String expected) {
		String actual = amount(value, capacity);
		if (!expected.equals(actual)) {
			throw new AssertionError(value + "/" + capacity + ": expected " + expected + ", got " + actual);
		}
	}
""" + formatter + "\n}\n")
		self.assertEqual(result.returncode, 0, result.stderr)

	def test_gauge_fill_distinguishes_partial_levels(self):
		source = HUD.read_text(encoding="ascii")
		fill = re.search(r"private static int gaugeWidth\([^\n]*\n[^}]*\}", source)
		self.assertIsNotNone(fill, "HUD gauges need proportional fill")
		result = run_java("""
class Check {
	public static void main(String[] args) {
		check(-1, 96, 0);
		check(0, 0, 0);
		check(0, 96, 0);
		check(1, 96, 1);
		check(24, 96, 5);
		check(48, 96, 10);
		check(95, 96, 20);
		check(96, 96, 21);
		check(Integer.MAX_VALUE, Integer.MAX_VALUE, 21);
	}

	private static void check(int value, int capacity, int expected) {
		int actual = gaugeWidth(value, capacity);
		if (actual != expected) {
			throw new AssertionError(value + "/" + capacity + ": expected " + expected + ", got " + actual);
		}
	}
""" + fill.group() + "\n}\n")
		self.assertEqual(result.returncode, 0, result.stderr)

	def test_hud_frames_have_icons_without_baked_readings(self):
		source = HUD.read_text(encoding="ascii")
		frames = dict(re.findall(r'(GAUGES|SCREEN|DISPOSABLE) = texture\("([\w-]+)"\)', source))
		self.assertIn("DISPOSABLE", frames, "disposable HUD needs a liquid-only frame")
		self.assertNotIn("Component.translatable", source)
		result = run_java("""
import java.io.File;
import javax.imageio.ImageIO;

class Check {
	public static void main(String[] args) throws Exception {
		for (int i = 0; i < args.length; i++) {
			String path = args[i];
			var image = ImageIO.read(new File(path));
			boolean screen = i == 1;
			boolean disposable = i == 2;
			int width = screen ? 68 : 48;
			int height = disposable ? 17 : 28;
			if (image.getWidth() != width || image.getHeight() != height) {
				throw new AssertionError(path + ": wrong HUD size");
			}
			int chargeY = screen ? 2 : 5;
			int liquidY = disposable ? 4 : screen ? 10 : 15;
			if (!disposable && (!bright(image.getRGB(13, chargeY + 3)) || bright(image.getRGB(13, chargeY + 1)))) {
				throw new AssertionError(path + ": missing battery terminal");
			}
			if (!bright(image.getRGB(9, liquidY)) || bright(image.getRGB(7, liquidY))
					|| !bright(image.getRGB(7, liquidY + 4))) {
				throw new AssertionError(path + ": missing droplet outline");
			}
			if (screen && !bright(image.getRGB(9, 18))) {
				throw new AssertionError(path + ": missing power icon");
			}
			if (disposable && bright(image.getRGB(13, 8))) {
				throw new AssertionError(path + ": unexpected battery terminal");
			}
			for (int y = 2; y < height - 2; y++) {
				for (int x = 16; x < width - 2; x++) {
					if (bright(image.getRGB(x, y))) {
						throw new AssertionError(path + ": baked readings overlap live values");
					}
				}
			}
		}
	}

	private static boolean bright(int pixel) {
		return ((pixel >> 16) & 255) >= 100 || ((pixel >> 8) & 255) >= 100 || (pixel & 255) >= 100;
	}
}
""", *(TEXTURES / "interface" / f"{frames[slot]}.png" for slot in ("GAUGES", "SCREEN", "DISPOSABLE")))
		self.assertEqual(result.returncode, 0, result.stderr)

	def test_tobacco_sprites_are_distinct_transparent_pixel_art(self):
		names = ("tobacco-seeds", "leaf-fresh", "leaf-dried", "capsule-empty", "capsule-filled", "cigarette-capsule")
		result = run_java("""
import java.io.File;
import java.util.Arrays;
import java.util.HashSet;
import javax.imageio.ImageIO;

class Check {
	public static void main(String[] args) throws Exception {
		var sprites = new HashSet<String>();
		var leaves = new HashSet<String>();
		for (String path : args) {
			var image = ImageIO.read(new File(path));
			if (image.getWidth() != 16 || image.getHeight() != 16) {
				throw new AssertionError(path + ": expected 16x16 sprite");
			}
			int[] pixels = image.getRGB(0, 0, 16, 16, null, 0, 16);
			if (Arrays.stream(pixels).noneMatch(pixel -> pixel >>> 24 == 0)
					|| Arrays.stream(pixels).noneMatch(pixel -> pixel >>> 24 == 255)
					|| Arrays.stream(pixels).anyMatch(pixel -> pixel >>> 24 != 0 && pixel >>> 24 != 255)) {
				throw new AssertionError(path + ": expected opaque pixel art with transparent edges");
			}
			if (!sprites.add(Arrays.toString(pixels))) {
				throw new AssertionError(path + ": duplicate sprite");
			}
			if (path.contains("/leaf-") && !leaves.add(Arrays.toString(Arrays.stream(pixels).map(pixel -> pixel >>> 24).toArray()))) {
				throw new AssertionError(path + ": leaves should have distinct silhouettes");
			}
		}
	}
}
""", *(TEXTURES / "tobacco/item" / f"{name}.png" for name in names))
		self.assertEqual(result.returncode, 0, result.stderr)


if __name__ == "__main__":
	unittest.main()
