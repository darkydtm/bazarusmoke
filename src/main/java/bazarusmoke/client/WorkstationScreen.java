package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.menu.WorkstationMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

final class WorkstationScreen extends AbstractContainerScreen<WorkstationMenu> {
	private enum Hint {
		HOUSING, TANK, POD, CARTRIDGE, BATTERY, COIL, BOARD, MOUTHPIECE, SCREEN, POTION, DRIED_LEAF, CONCENTRATE, REDSTONE
	}

	private static final int WORK_AREA_BOTTOM = 80;
	private static final int HINT_SIZE = 16;
	private static final int HINTS_WIDTH = Hint.values().length * HINT_SIZE;
	private static final ResourceLocation SLOT_HINTS = new ResourceLocation(Bazarusmoke.MOD_ID, "textures/interface/slot-hints.png");
	private static final Hint[][] ASSEMBLY_HINTS = {
		{Hint.HOUSING, Hint.TANK, Hint.POD, Hint.CARTRIDGE}, {Hint.BATTERY, Hint.COIL},
		{Hint.BOARD, Hint.MOUTHPIECE}, {Hint.SCREEN}
	};
	private static final Hint[][] MIXER_HINTS = {
		{Hint.POTION, Hint.DRIED_LEAF}, {Hint.CONCENTRATE}, {Hint.CONCENTRATE}, {Hint.CONCENTRATE}
	};
	private static final Hint[][] CHARGER_HINTS = {{Hint.BATTERY, Hint.POD}, {Hint.REDSTONE}};
	private final ResourceLocation panel;
	private final Hint[][] slotHints;

	WorkstationScreen(WorkstationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		panel = new ResourceLocation(Bazarusmoke.MOD_ID, "textures/interface/panel-" + switch (menu.kind()) {
			case ASSEMBLY -> "assembly.png";
			case MIXER -> "mixer.png";
			case CHARGER -> "charger.png";
		});
		slotHints = switch (menu.kind()) {
			case ASSEMBLY -> ASSEMBLY_HINTS;
			case MIXER -> MIXER_HINTS;
			case CHARGER -> CHARGER_HINTS;
		};
	}

	@Override
	protected void init() {
		super.init();
		switch (menu.kind()) {
			case ASSEMBLY -> {
				addAction(7, "assemble", WorkstationMenu.ASSEMBLE_BUTTON);
				addAction(90, "disassemble", WorkstationMenu.DISASSEMBLE_BUTTON);
			}
			case MIXER -> {
				addAction(7, "mix", WorkstationMenu.MIX_BUTTON);
				addAction(90, "concentrate", WorkstationMenu.CONCENTRATE_BUTTON);
			}
			case CHARGER -> {}
		}
	}

	private void addAction(int x, String action, int id) {
		addRenderableWidget(Button.builder(Component.translatable("gui.bazarusmoke." + action), button -> {
			if (minecraft.gameMode != null) {
				minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
			}
		}).bounds(leftPos + x, topPos + 25, 79, 12).build());
	}

	@Override
	public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
		renderBackground(graphics);
		super.render(graphics, mouseX, mouseY, partialTick);
		renderTooltip(graphics, mouseX, mouseY);
	}

	@Override
	protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
		graphics.blit(panel, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
		Slot first = menu.getSlot(0);
		for (Slot slot : menu.slots) {
			if (slot.isActive() && slot.y < WORK_AREA_BOTTOM) {
				graphics.blit(panel, leftPos + slot.x - 1, topPos + slot.y - 1, first.x - 1, first.y - 1,
					18, 18, imageWidth, imageHeight);
			}
		}
		long hintFrame = Util.getMillis() / 1250;
		for (int i = 0; i < slotHints.length; i++) {
			Slot slot = menu.getSlot(i);
			if (slot.isActive() && !slot.hasItem()) {
				Hint[] hints = slotHints[i];
				int u = hints[(int) (hintFrame % hints.length)].ordinal() * HINT_SIZE;
				graphics.blit(SLOT_HINTS, leftPos + slot.x, topPos + slot.y, u, 0, HINT_SIZE, HINT_SIZE, HINTS_WIDTH, HINT_SIZE);
			}
		}
		if (menu.kind() == WorkstationMenu.Kind.CHARGER) {
			int progress = Mth.clamp(menu.progress(), 0, WorkstationBlockEntity.CHARGE_DURATION);
			int filled = 66 * progress / WorkstationBlockEntity.CHARGE_DURATION;
			graphics.fill(leftPos + 55, topPos + 64, leftPos + 123, topPos + 72, 0xff716458);
			if (progress > 0) {
				graphics.fill(leftPos + 56, topPos + 65, leftPos + 56 + Math.max(1, filled), topPos + 71, 0xffba6e57);
			}
		}
	}

	@Override
	protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
		graphics.fill(29, 11, 160, 23, 0xff716458);
		var label = Language.getInstance().getVisualOrder(font.substrByWidth(title, 127));
		graphics.drawString(font, label, 31, 12, 0xfff5eee2, false);
	}
}
