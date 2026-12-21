package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.DisposableItem;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.StackState;
import bazarusmoke.net.ModNetwork;
import bazarusmoke.use.PodItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.gui.overlay.ForgeGui;

final class PodHud {
	private static final ResourceLocation GAUGES = texture("pod-gauges");
	private static final ResourceLocation SCREEN = texture("pod-display");
	private static final ResourceLocation DISPOSABLE = texture("disposable-gauge");
	private static final int X = 8;
	private static final int Y = 8;
	private static final int HEIGHT = 28;
	private static final int CHARGE_COLOR = 0xff8daba0;
	private static final int LIQUID_COLOR = 0xff6696ad;

	private PodHud() {}

	static void render(ForgeGui gui, GuiGraphics graphics, float partialTick, int width, int height) {
		Minecraft minecraft = gui.getMinecraft();
		if (minecraft.options.hideGui || minecraft.options.renderDebug || minecraft.player == null
				|| minecraft.player.isSpectator() || minecraft.screen != null) {
			return;
		}
		var player = minecraft.player;
		ItemStack main = player.getMainHandItem();
		ItemStack offhand = player.getOffhandItem();
		ItemStack active = player.isUsingItem() ? player.getItemInHand(player.getUsedItemHand()) : main;
		gui.setupOverlayRenderState(true, false);
		if (active.getItem() instanceof DisposableItem) {
			renderDisposable(graphics, active);
			return;
		}
		ItemStack pod = ModNetwork.selectedPod(player);
		if (pod.isEmpty()) {
			if (main.getItem() instanceof DisposableItem) {
				renderDisposable(graphics, main);
			} else if (offhand.getItem() instanceof DisposableItem) {
				renderDisposable(graphics, offhand);
			} else if (main.getItem() instanceof PodItem || offhand.getItem() instanceof PodItem) {
				renderGauges(graphics, -1, 0, -1, 0);
			}
			return;
		}
		var parts = StackState.children(pod).orElse(null);
		if (parts == null) {
			renderGauges(graphics, -1, 0, -1, 0);
			return;
		}
		ItemStack battery = parts.battery();
		ItemStack tank = parts.cartridge().flatMap(StackState::children).map(StackState.Parts::tank).orElse(ItemStack.EMPTY);
		int charge = StackState.charge(battery);
		int chargeCapacity = capacity(battery);
		int units = tank.isEmpty() ? -1 : Liquid.units(tank);
		int tankCapacity = capacity(tank);

		if (parts.screen().isPresent()) {
			renderScreen(graphics, charge, chargeCapacity, units, tankCapacity, StackState.power(pod));
		} else {
			renderGauges(graphics, charge, chargeCapacity, units, tankCapacity);
		}
	}

	private static void renderDisposable(GuiGraphics graphics, ItemStack stack) {
		graphics.blit(DISPOSABLE, X, Y, 0, 0, 48, 17, 48, 17);
		renderGauge(graphics, Y + 6, DisposableItem.fuel(stack), DisposableItem.CAPACITY, LIQUID_COLOR);
	}

	private static void renderGauges(GuiGraphics graphics, int charge, int chargeCapacity, int units, int tankCapacity) {
		graphics.blit(GAUGES, X, Y, 0, 0, 48, HEIGHT, 48, HEIGHT);
		renderGauge(graphics, Y + 7, charge, chargeCapacity, CHARGE_COLOR);
		renderGauge(graphics, Y + 17, units, tankCapacity, LIQUID_COLOR);
	}

	private static void renderScreen(GuiGraphics graphics, int charge, int chargeCapacity, int units, int tankCapacity, int power) {
		graphics.blit(SCREEN, X, Y, 0, 0, 68, HEIGHT, 68, HEIGHT);
		String powerValue = power < 0 ? "-" : power / 2 + (power % 2 == 0 ? "" : ".5");
		renderReading(graphics, Y + 2, amount(charge, chargeCapacity), 0xffa8c9bc);
		renderReading(graphics, Y + 10, amount(units, tankCapacity), 0xff96cde3);
		renderReading(graphics, Y + 18, powerValue, 0xffecd69b);
	}

	private static void renderReading(GuiGraphics graphics, int y, String value, int color) {
		var font = Minecraft.getInstance().font;
		graphics.drawString(font, value, X + 62 - font.width(value), y, color, false);
	}

	private static void renderGauge(GuiGraphics graphics, int y, int value, int capacity, int color) {
		if (value < 0 || capacity <= 0) {
			graphics.drawString(Minecraft.getInstance().font, "-", X + 26, y - 2, color, false);
			return;
		}
		int remaining = gaugeWidth(value, capacity);
		for (int x = X + 16; remaining > 0; x += 8, remaining -= 7) {
			graphics.fill(x, y, x + Math.min(7, remaining), y + 4, color);
		}
	}

	private static int gaugeWidth(int value, int capacity) {
		return value <= 0 || capacity <= 0 ? 0 : Math.max(1, (int) (21L * Math.min(value, capacity) / capacity));
	}

	private static String amount(int value, int capacity) {
		return value < 0 || capacity <= 0 ? "-" : Math.round(100.0 * Math.min(value, capacity) / capacity) + "%";
	}

	private static int capacity(ItemStack part) {
		return ModItems.definition(part).map(Catalog.Part::capacity).orElse(0);
	}

	private static ResourceLocation texture(String name) {
		return new ResourceLocation(Bazarusmoke.MOD_ID, "textures/interface/" + name + ".png");
	}
}
