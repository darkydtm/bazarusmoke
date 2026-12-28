#!/usr/bin/env python3
import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
SHADER = ROOT / "src/main/resources/assets/bazarusmoke/shaders/post/torque_blur.json"
VIEW = ROOT / "src/main/java/bazarusmoke/client/TorqueView.java"


def main():
	shader = json.loads(SHADER.read_text())
	targets = set(shader.get("targets", []))
	if not {"swap", "output"} <= targets:
		raise SystemExit("torque blur needs swap and output targets")
	passes = shader.get("passes", [])
	if [(item.get("intarget"), item.get("outtarget")) for item in passes] != [
		("minecraft:main", "swap"),
		("swap", "output"),
	]:
		raise SystemExit("torque blur must leave the visible main target untouched")
	view = VIEW.read_text()
	if "torqueDebug" in view or "nonBlackSamples" in view:
		raise SystemExit("torque blur must not require diagnostic flags or pixel readbacks")
	for marker in ("GL_READ_FRAMEBUFFER", "glBlitFrameBuffer", "main.frameBufferId"):
		if marker not in view:
			raise SystemExit(f"torque view is missing safe framebuffer copy: {marker}")
	ordered_steps = (
		"TorqueRenderGuard.blockReason()",
		"new PostChain(",
		"TorqueRenderGuard.prepareSampler()",
		"blur.process(",
		"HUD_BLEND.apply()",
		"glBlitFrameBuffer(",
	)
	positions = [view.find(step) for step in ordered_steps]
	if -1 in positions or positions != sorted(positions):
		raise SystemExit("torque blur must guard post-chain creation, sampling, and framebuffer copy")
	print("Torque view shader contract passed")


if __name__ == "__main__":
	main()
