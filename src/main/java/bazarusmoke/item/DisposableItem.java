package bazarusmoke.item;

import bazarusmoke.use.PotionEffects;
import bazarusmoke.use.PuffItem;
import bazarusmoke.use.PuffRules;
import bazarusmoke.use.PuffVisuals;
import java.util.List;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class DisposableItem extends PuffItem {
	private static final int CAPACITY = 6;
	private static final int STEP = 2;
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
	protected void onPuff(ItemStack stack, ServerLevel level, ServerPlayer player, int heldTicks) {
		int remaining = fuel(stack);
		PuffRules.plan(heldTicks, STEP, remaining, remaining, remaining, 0).ifPresent(puff -> {
			Liquid liquid = Liquid.read(stack).orElseThrow();
			int after = remaining - puff.spentLiquid();
			if (after == 0) {
				Liquid.clear(stack);
			} else {
				Liquid.write(stack, liquid, after);
			}
			PotionEffects.apply(level, player, liquid.resolvePotion(), puff.durationTicks(), puff.spentLiquid(), false);
			PuffVisuals.emit(level, player, PuffVisuals.Kind.VAPOR, STEP, puff.longPuff(), liquid.nicotine(), false);
		});
	}
}
