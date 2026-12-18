package bazarusmoke.use;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.Level;

public abstract class PuffItem extends Item {
	protected PuffItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!canPuff(stack) || player.isUsingItem()) {
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return 72000;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
		return oldStack == newStack;
	}

	@Override
	public final void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)
			|| !player.isAlive() || !player.isUsingItem() || player.getUseItem() != stack
			|| player.getItemInHand(player.getUsedItemHand()) != stack || stack.getItem() != this
			|| timeLeft <= 0 || timeLeft > getUseDuration(stack) || !canPuff(stack)) {
			return;
		}
		int heldTicks = getUseDuration(stack) - timeLeft;
		if (heldTicks >= 10) {
			onPuff(stack, server, player, heldTicks);
		}
	}

	protected boolean canPuff(ItemStack stack) {
		return !stack.isEmpty();
	}

	protected abstract void onPuff(ItemStack stack, ServerLevel level, ServerPlayer player, int heldTicks);

	protected static void applyPuff(ServerLevel level, LivingEntity player, Potion potion, int durationTicks, int spentUnits, boolean burnt) {
		PotionEffects.apply(level, player, potion, durationTicks, spentUnits, burnt);
	}
}
