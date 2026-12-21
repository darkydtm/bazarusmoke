package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.thread.EffectiveSide;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID)
public abstract class PuffItem extends Item {
	private static final int SHORT_DRAW_TICKS = 15;
	private static final int PULSE_INTERVAL = 5;
	private static final Map<ServerPlayer, ActivePuff> ACTIVE_PUFFS = new WeakHashMap<>();

	protected PuffItem(Properties properties) {
		super(properties);
	}

	@Override
	public final InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isUsingItem() || !player.isAlive() || player.isSpectator()) {
			return InteractionResultHolder.fail(stack);
		}
		if (level.isClientSide) {
			if (!canPuff(stack)) {
				return InteractionResultHolder.fail(stack);
			}
			player.startUsingItem(hand);
			return InteractionResultHolder.consume(stack);
		}
		if (!(player instanceof ServerPlayer serverPlayer)) {
			return InteractionResultHolder.fail(stack);
		}
		ACTIVE_PUFFS.remove(serverPlayer);
		if (!canPuff(stack)) {
			explainFailedStart(stack, serverPlayer);
			return InteractionResultHolder.fail(stack);
		}

		ItemStack original = stack.copy();
		ItemStack shortStack = original.copy();
		Dose start = preparePuff(shortStack, serverPlayer, 0);
		if (start == null) {
			return InteractionResultHolder.fail(stack);
		}
		ItemStack longStack = original.copy();
		Dose upgrade = preparePuff(longStack, serverPlayer, PuffRules.LONG_PUFF_TICKS);
		boolean canUpgrade = upgrade != null && upgrade.puff().longPuff();
		player.startUsingItem(hand);
		if (!player.isUsingItem()) {
			return InteractionResultHolder.fail(stack);
		}
		if (player.getUseItem() != stack || player.getItemInHand(hand) != stack || !player.isAlive()
			|| !ItemStack.matches(stack, original)) {
			player.stopUsingItem();
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}

		pay(stack, shortStack, serverPlayer);
		ACTIVE_PUFFS.put(serverPlayer, new ActivePuff(stack, shortStack, canUpgrade ? longStack : null,
			start, canUpgrade ? upgrade.puff() : null, player.getUseItemRemainingTicks()));
		ServerLevel server = serverPlayer.serverLevel();
		PuffVisuals.emit(server, serverPlayer, start.draw(), 0);
		if (start.puff().dry()) {
			player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80));
			player.hurt(server.damageSources().magic(), 1.0F);
		} else {
			start.apply(server, serverPlayer, start.puff().durationTicks(), start.puff().spentLiquid());
		}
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
		// let the client accept the inventory sync for resources paid at the start of use
		return oldStack == newStack || (EffectiveSide.get().isClient() && oldStack.is(newStack.getItem()));
	}

	@Override
	public final void onUseTick(Level level, LivingEntity entity, ItemStack stack, int timeLeft) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) {
			return;
		}
		ActivePuff active = ACTIVE_PUFFS.get(player);
		if (active == null) {
			return;
		}
		if (active.stack() != stack || !active.stillHeldBy(player)) {
			ACTIVE_PUFFS.remove(player);
			player.stopUsingItem();
			return;
		}
		int heldTicks = active.initialDuration() - timeLeft + 1;
		int limit = active.upgrade() == null ? SHORT_DRAW_TICKS : PuffRules.LONG_PUFF_TICKS;
		if (heldTicks < limit) {
			if (heldTicks > 0 && heldTicks % PULSE_INTERVAL == 0) {
				PuffVisuals.emit(server, player, active.start().draw(), heldTicks);
			}
			return;
		}
		ACTIVE_PUFFS.remove(player);
		PuffRules.Puff upgrade = active.upgrade();
		if (upgrade != null) {
			if (!ItemStack.matches(stack, active.shortStack())) {
				return;
			}
			pay(stack, active.longStack(), player);
		}
		PuffVisuals.emit(server, player, active.start().draw(), limit);
		if (upgrade != null) {
			PuffRules.Puff start = active.start().puff();
			// preserve the paid effect time without replaying the initial dose
			int duration = upgrade.durationTicks() - Math.min(start.durationTicks(), heldTicks);
			active.start().apply(server, player, duration, upgrade.spentLiquid() - start.spentLiquid());
		}
	}

	@Override
	public final void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		if (entity instanceof ServerPlayer player) {
			ACTIVE_PUFFS.remove(player);
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
			ActivePuff active = ACTIVE_PUFFS.get(player);
			if (active != null && !active.stillHeldBy(player)) {
				ACTIVE_PUFFS.remove(player);
			}
		}
	}

	protected boolean canPuff(ItemStack stack) {
		return !stack.isEmpty();
	}

	protected void explainFailedStart(ItemStack stack, ServerPlayer player) {}

	protected abstract Dose preparePuff(ItemStack draft, ServerPlayer player, int heldTicks);

	protected record Dose(PuffRules.Puff puff, Potion potion, PuffRules.Draw draw, int liquidScale) {
		public Dose {}

		public Dose(PuffRules.Puff puff, Potion potion, PuffRules.Draw draw) {
			this(puff, potion, draw, 1);
		}

		private void apply(ServerLevel level, ServerPlayer player, int durationTicks, int spentUnits) {
			PotionEffects.apply(level, player, potion, durationTicks, (double) spentUnits / liquidScale, puff.burnt());
		}
	}

	private static void pay(ItemStack held, ItemStack paid, ServerPlayer player) {
		var tag = paid.getTag();
		held.setTag(tag == null ? null : tag.copy());
		player.getInventory().setChanged();
	}

	private record ActivePuff(ItemStack stack, ItemStack shortStack, ItemStack longStack, Dose start,
		PuffRules.Puff upgrade, int initialDuration) {
		private boolean stillHeldBy(ServerPlayer player) {
			return player.isAlive() && !player.isSpectator() && player.isUsingItem() && player.getUseItem() == stack
				&& player.getItemInHand(player.getUsedItemHand()) == stack;
		}
	}
}
