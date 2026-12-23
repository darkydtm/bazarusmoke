package bazarusmoke.use;

import bazarusmoke.catalog.Catalog.MaterialTier;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.item.InventoryService;
import bazarusmoke.item.ItemDetails;
import bazarusmoke.item.Liquid;
import bazarusmoke.item.PartItem;
import bazarusmoke.item.StackState;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;

public class PodItem extends PuffItem {
	public PodItem(Properties properties) {
		super(properties);
	}

	public static boolean changePower(ItemStack pod, int direction) {
		if (direction != -1 && direction != 1) {
			return false;
		}
		int current = StackState.power(pod);
		List<Integer> steps = StackState.powerSteps(pod);
		int index = steps.indexOf(current);
		if (index < 0) {
			return false;
		}
		int next = index + direction;
		if (next < 0 || next >= steps.size()) {
			return false;
		}
		return StackState.setPower(pod, steps.get(next));
	}

	@Override
	public boolean overrideOtherStackedOnMe(ItemStack target, ItemStack cursorStack, Slot slot, ClickAction action,
		Player player, SlotAccess cursor) {
		return InventoryService.tryClick(target, cursorStack, slot, action, player, cursor);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		ModItems.definition(stack).ifPresent(part -> PartItem.appendPartTooltip(part, tooltip));
		ItemDetails.appendPod(stack, tooltip);
	}

	@Override
	protected void explainFailedStart(ItemStack stack, ServerPlayer player) {
		String key = StackState.children(stack).isPresent()
			? "message.bazarusmoke.pod.install_cartridge" : "message.bazarusmoke.pod.invalid";
		player.displayClientMessage(Component.translatable(key), true);
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return StackState.children(stack).flatMap(StackState.Parts::cartridge).isPresent();
	}

	@Override
	protected Dose drawTick(ItemStack draft, ServerPlayer player, boolean probing) {
		var parts = StackState.children(draft).orElseThrow();
		ItemStack cartridge = parts.cartridge().orElseThrow();
		var cartridgeParts = StackState.children(cartridge).orElseThrow();
		ItemStack battery = parts.battery();
		ItemStack coil = cartridgeParts.coil();
		ItemStack tank = cartridgeParts.tank();
		Liquid liquid = Liquid.read(tank).orElse(null);
		int charge = StackState.charge(battery);
		int originalLife = StackState.coilLife(coil);
		int life = originalLife;
		int burntPuffs = StackState.burntPuffs(coil);
		int dryPuffs = StackState.dryPuffs(draft);
		boolean dry = liquid == null;
		if (charge <= 0 || (life == 0 && burntPuffs == 0) || (dry && dryPuffs >= PuffRules.MAX_DRY_PUFFS)) {
			if (probing) {
				String key = life == 0 && burntPuffs == 0 ? "message.bazarusmoke.pod.replace_coil"
					: charge <= 0 ? "message.bazarusmoke.pod.low_charge" : "message.bazarusmoke.pod.empty_tank";
				player.displayClientMessage(Component.translatable(key), true);
			}
			return null;
		}
		int power = StackState.power(draft);
		var coilPart = ModItems.definition(coil).orElseThrow();
		var draw = new PuffRules.Draw(power, dry ? 0 : liquid.nicotine(), false, dry || originalLife == 0,
			tier(coil).ordinal(), coilPart.capacity(), originalLife);
		int burntRate = draw.resourceRate(PuffRules.BASE_RATE, PuffRules.DRY_REFERENCE_VAPOR);
		var rates = PuffRules.rates(draw, tier(battery), tier(coil), tier(tank));
		StackState.setCharge(battery, spend(battery, "ChargeProgress", charge, rates.charge()));
		if (life == 0) {
			burntPuffs = spend(coil, "BurntProgress", burntPuffs, burntRate);
		} else {
			life = spend(coil, "WearProgress", life, rates.wear());
		}
		if (!StackState.setCoilState(coil, life, burntPuffs)) {
			return null;
		}
		if (dry) {
			dryPuffs = PuffRules.MAX_DRY_PUFFS - spend(draft, "DryProgress", PuffRules.MAX_DRY_PUFFS - dryPuffs, burntRate);
		} else {
			int units = spend(tank, "LiquidProgress", Liquid.units(tank), rates.liquid());
			if (units == 0) {
				Liquid.clear(tank);
			} else {
				Liquid.write(tank, liquid, units);
			}
			if (!StackState.setTank(cartridge, tank)) {
				return null;
			}
			draft.removeTagKey("DryProgress");
			dryPuffs = 0;
		}
		if (!StackState.setCoil(cartridge, coil) || !StackState.setCartridge(draft, cartridge)
			|| !StackState.setBattery(draft, battery) || !StackState.setDryPuffs(draft, dryPuffs)) {
			return null;
		}
		return new Dose(dry ? Potions.EMPTY : liquid.resolvePotion(), draw, tier(parts.board()).ordinal(), dry,
			dry ? 0 : PuffRules.effectUnitsPerTick(power, true));
	}

	private static MaterialTier tier(ItemStack part) {
		return ModItems.definition(part).orElseThrow().tier().orElseThrow();
	}
}
