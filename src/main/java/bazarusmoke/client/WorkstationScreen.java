package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.block.WorkstationBlockEntity;
import bazarusmoke.menu.WorkstationMenu;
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
	private static final int WORK_AREA_BOTTOM = 80;
	private final ResourceLocation panel;

	WorkstationScreen(WorkstationMenu menu, Inventory inventory, Component title) {
		super(menu, inventory, title);
		panel = new ResourceLocation(Bazarusmoke.MOD_ID, "textures/interface/panel-" + switch (menu.kind()) {
			case ASSEMBLY -> "assembly.png";
			case MIXER -> "mixer.png";
			case CHARGER -> "charger.png";
		});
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
