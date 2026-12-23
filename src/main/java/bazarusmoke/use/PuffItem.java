package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.item.CigaretteItem;
import bazarusmoke.net.ModNetwork;
import bazarusmoke.net.ModNetwork.DrawCue;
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
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.thread.EffectiveSide;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID)
public abstract class PuffItem extends Item {
	private static final int PULSE_INTERVAL = 5;
	private static final int COUGH_COOLDOWN = 20;
	private static final Map<ServerPlayer, ActivePuff> ACTIVE_PUFFS = new WeakHashMap<>();

	protected PuffItem(Properties properties) {
		super(properties);
	}

	@Override
	public final InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (player.isUsingItem() || !player.isAlive() || player.isSpectator() || player.getCooldowns().isOnCooldown(this)) {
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
		endPuff(serverPlayer);
		if (!canPuff(stack)) {
			explainFailedStart(stack, serverPlayer);
			return InteractionResultHolder.fail(stack);
		}

		ItemStack original = stack.copy();
		if (drawTick(original.copy(), serverPlayer, true) == null) {
			return InteractionResultHolder.fail(stack);
		}
		player.startUsingItem(hand);
		if (!player.isUsingItem() || player.getUseItem() != stack || player.getItemInHand(hand) != stack
			|| !player.isAlive() || !ItemStack.matches(stack, original)) {
			player.stopUsingItem();
			return InteractionResultHolder.fail(player.getItemInHand(hand));
		}
		var active = new ActivePuff(stack, hand, original);
		ACTIVE_PUFFS.put(serverPlayer, active);
		ModNetwork.sendDrawSound(serverPlayer, active.startCue());
		return InteractionResultHolder.consume(stack);
	}

	@Override
	public int getUseDuration(ItemStack stack) {
		return Integer.MAX_VALUE;
	}

	@Override
	public UseAnim getUseAnimation(ItemStack stack) {
		return UseAnim.NONE;
	}

	@Override
	public boolean canContinueUsing(ItemStack oldStack, ItemStack newStack) {
		return oldStack == newStack || (EffectiveSide.get().isClient() && oldStack.is(newStack.getItem()));
	}

	@Override
	public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
		return slotChanged || !oldStack.is(newStack.getItem());
	}

	@Override
	public final void onUseTick(Level level, LivingEntity entity, ItemStack stack, int timeLeft) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) {
			return;
		}
		ActivePuff active = ACTIVE_PUFFS.get(player);
		if (active == null || active.stack != stack || !active.stillHeldBy(player)) {
			return;
		}
		if (!ItemStack.matches(stack, active.expected)) {
			endPuff(player);
			player.stopUsingItem();
			return;
		}
		ItemStack draft = stack.copy();
		Dose dose = canPuff(draft) ? drawTick(draft, player, false) : null;
		if (dose == null || (active.last != null && dose.dry() != active.last.dry())) {
			endPuff(player);
			player.stopUsingItem();
			active.finish(server, player);
			return;
		}
		stack.setTag(draft.getTag() == null ? null : draft.getTag().copy());
		player.getInventory().setChanged();
		active.expected = draft;
		boolean newlyBurnt = dose.draw().burnt() && (active.last == null || !active.last.draw().burnt());
		active.last = dose;
		int held = ++active.ticks;
		active.vapor += dose.draw().vaporRate();
		if (newlyBurnt) {
			ModNetwork.sendDrawSound(player, DrawCue.BURN);
		}
		if (newlyBurnt || (dose.draw().burnt() && held % 40 == 0)) {
			player.addEffect(new MobEffectInstance(MobEffects.POISON, 40));
		}
		active.instantUnits += dose.instantUnits() * (dose.draw().burnt() ? 0.5 : 1);
		if (held >= PuffRules.COUGH_TICKS) {
			endPuff(player);
			player.stopUsingItem();
			player.getCooldowns().addCooldown(this, COUGH_COOLDOWN);
			player.swing(active.hand, true);
			ModNetwork.sendDrawSound(player, DrawCue.COUGH);
			active.finish(server, player);
			return;
		}
		if (held == 1 || (held <= PuffRules.LONG_PUFF_TICKS && held % PULSE_INTERVAL == 0)) {
			PuffVisuals.draw(player, dose.draw(), held);
			active.applyTimed(server, player);
		}
		if (held % PuffRules.LONG_PUFF_TICKS == 0) {
			active.applyInstant(server, player);
		}
	}

	@Override
	public final void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
		if (!(level instanceof ServerLevel server) || !(entity instanceof ServerPlayer player)) {
			return;
		}
		ActivePuff active = endPuff(player);
		if (active != null && active.stack == stack && active.stillHeldBy(player)) {
			active.finish(server, player);
		}
	}

	@SubscribeEvent
	public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
		if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player) {
			ActivePuff active = ACTIVE_PUFFS.get(player);
			if (active != null && !active.stillHeldBy(player)) {
				endPuff(player);
			}
		}
	}

	@SubscribeEvent
	public static void onStartTracking(PlayerEvent.StartTracking event) {
		if (event.getEntity() instanceof ServerPlayer listener && event.getTarget() instanceof ServerPlayer player) {
			ActivePuff active = ACTIVE_PUFFS.get(player);
			if (active != null && active.stillHeldBy(player)) {
				ModNetwork.syncDrawSound(listener, player, active.startCue());
			}
		}
	}

	private static ActivePuff endPuff(ServerPlayer player) {
		ActivePuff active = ACTIVE_PUFFS.remove(player);
		if (active != null) {
			ModNetwork.sendDrawSound(player, DrawCue.STOP);
		}
		return active;
	}

	protected boolean canPuff(ItemStack stack) {
		return !stack.isEmpty();
	}

	protected void explainFailedStart(ItemStack stack, ServerPlayer player) {}

	protected abstract Dose drawTick(ItemStack draft, ServerPlayer player, boolean probing);

	protected record Dose(Potion potion, PuffRules.Draw draw, int boardTier, boolean dry, double instantUnits) {
		public Dose {}
	}

	protected static int spend(ItemStack resource, String key, int units, int rate) {
		var tag = resource.getOrCreateTag();
		// keep progress in existing save units while calculating fractional rates exactly
		long saved = Math.round(tag.getDouble(key) * PuffRules.PROGRESS_SCALE);
		int remainder = (int) Math.max(0, Math.min(PuffRules.UNIT - 1, saved));
		var paid = PuffRules.Spend.from(units, remainder, rate);
		if (paid.remainder() == 0) {
			tag.remove(key);
		} else {
			tag.putDouble(key, paid.remainder() / (double) PuffRules.PROGRESS_SCALE);
		}
		return paid.units();
	}

	private static final class ActivePuff {
		private final ItemStack stack;
		private final InteractionHand hand;
		private ItemStack expected;
		private Dose last;
		private int ticks;
		private int vapor;
		private double instantUnits;

		private ActivePuff(ItemStack stack, InteractionHand hand, ItemStack expected) {
			this.stack = stack;
			this.hand = hand;
			this.expected = expected;
		}

		private DrawCue startCue() {
			return stack.getItem() instanceof CigaretteItem ? DrawCue.CIGARETTE_START : DrawCue.START;
		}

		private boolean stillHeldBy(ServerPlayer player) {
			return player.isAlive() && !player.isSpectator() && player.isUsingItem() && !stack.isEmpty()
				&& player.getUsedItemHand() == hand && player.getUseItem() == stack && player.getItemInHand(hand) == stack;
		}

		private void finish(ServerLevel level, ServerPlayer player) {
			if (last != null) {
				applyTimed(level, player);
				applyInstant(level, player);
				PuffVisuals.exhale(level, player, last.draw(), ticks, vapor);
			}
		}

		private void applyTimed(ServerLevel level, ServerPlayer player) {
			if (!last.dry()) {
				int duration = PuffRules.effectDuration(last.draw().power(), last.boardTier(), ticks, last.draw().burnt());
				PotionEffects.apply(level, player, last.potion(), duration, 0, false);
			}
		}

		private void applyInstant(ServerLevel level, ServerPlayer player) {
			if (instantUnits > 0) {
				PotionEffects.apply(level, player, last.potion(), 0, instantUnits, false);
				instantUnits = 0;
			}
		}
	}
}
