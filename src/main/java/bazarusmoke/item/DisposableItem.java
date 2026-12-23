package bazarusmoke.item;

import bazarusmoke.use.PuffItem;
import bazarusmoke.use.PuffRules;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class DisposableItem extends PuffItem {
	public static final int CAPACITY = 6 * PuffRules.LIQUID_CAPACITY_MULTIPLIER;
	private static final int STEP = 2;
	private static final int REFERENCE_VAPOR = new PuffRules.Draw(STEP, 0, false, false, 0, 0, 0).vaporRate();
	private static final String INITIALIZED = "Initialized";

	public DisposableItem(Properties properties) {
		super(properties);
	}

	@Override
	public void appendHoverText(ItemStack stack, Level level, List<Component> tooltip, TooltipFlag flag) {
		ItemDetails.appendLiquid(stack, tooltip, fuel(stack), CAPACITY);
	}

	public static void initialize(ItemStack stack, Liquid liquid) {
		if (stack.getCount() == 1 && stack.getItem() instanceof DisposableItem
			&& (stack.getTag() == null || !stack.getTag().contains(INITIALIZED)) && Liquid.read(stack).isEmpty()) {
			Liquid.write(stack, liquid, CAPACITY);
			stack.getOrCreateTag().putBoolean(INITIALIZED, true);
		}
	}

	public static int fuel(ItemStack stack) {
		var tag = stack.getTag();
		if (stack.getCount() != 1 || !(stack.getItem() instanceof DisposableItem)
			|| tag == null || !tag.contains(INITIALIZED, Tag.TAG_BYTE) || !tag.getBoolean(INITIALIZED)) {
			return 0;
		}
		int remaining = Liquid.units(stack);
		return remaining <= CAPACITY ? remaining : 0;
	}

	public static int appearance(ItemStack stack) {
		return fuel(stack) == 0 ? 1 : 0;
	}

	@Override
	protected boolean canPuff(ItemStack stack) {
		return fuel(stack) > 0;
	}

	@Override
	protected Dose drawTick(ItemStack draft, ServerPlayer player, boolean probing) {
		int remaining = fuel(draft);
		Liquid liquid = Liquid.read(draft).orElseThrow();
		var draw = new PuffRules.Draw(STEP, liquid.nicotine(), false, remaining == 1, 0, 0, 0);
		int after = spend(draft, "LiquidProgress", remaining, draw.resourceRate(PuffRules.BASE_RATE * 2 / 3, REFERENCE_VAPOR));
		if (after == 0) {
			Liquid.clear(draft);
		} else {
			Liquid.write(draft, liquid, after);
		}
		return new Dose(liquid.resolvePotion(), draw,
			0, false, PuffRules.effectUnitsPerTick(STEP, false));
	}
}
