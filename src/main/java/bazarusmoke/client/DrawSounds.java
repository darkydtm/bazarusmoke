package bazarusmoke.client;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.net.ModNetwork.DrawCue;
import bazarusmoke.use.ModSounds;
import bazarusmoke.use.PuffItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID, value = Dist.CLIENT)
public final class DrawSounds {
	private static final Map<Integer, PlayerSound> PLAYING = new HashMap<>();

	private DrawSounds() {}

	public static void receive(int entityId, DrawCue cue) {
		var client = Minecraft.getInstance();
		var manager = client.getSoundManager();
		var previous = PLAYING.remove(entityId);
		if (previous != null) {
			manager.stop(previous);
		}
		if (cue != DrawCue.STOP && client.level != null && client.level.getEntity(entityId) instanceof Player player) {
			var sound = new PlayerSound(player, cue);
			PLAYING.put(entityId, sound);
			manager.play(sound);
		}
	}

	@SubscribeEvent
	public static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END || PLAYING.isEmpty()) {
			return;
		}
		var client = Minecraft.getInstance();
		var manager = client.getSoundManager();
		var sounds = PLAYING.entrySet().iterator();
		while (sounds.hasNext()) {
			var entry = sounds.next();
			var sound = entry.getValue();
			var player = sound.player;
			if (player.isRemoved() || !player.isAlive() || player.isSpectator() || client.level != player.level()
				|| (sound.cue != DrawCue.COUGH && player == client.player
					&& (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof PuffItem)))) {
				manager.stop(sound);
				sounds.remove();
			} else if (!manager.isActive(sound)) {
				if (sound.cue == DrawCue.BURN) {
					var draw = new PlayerSound(player, DrawCue.START);
					entry.setValue(draw);
					manager.play(draw);
				} else {
					sounds.remove();
				}
			}
		}
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event) {
		if (event.getLevel() instanceof ClientLevel) {
			var manager = Minecraft.getInstance().getSoundManager();
			PLAYING.values().forEach(manager::stop);
			PLAYING.clear();
		}
	}

	private static final class PlayerSound extends AbstractTickableSoundInstance {
		private final Player player;
		private final DrawCue cue;

		private PlayerSound(Player player, DrawCue cue) {
			super(event(cue), SoundSource.PLAYERS, SoundInstance.createUnseededRandom());
			this.player = player;
			this.cue = cue;
			looping = cue == DrawCue.START || cue == DrawCue.CIGARETTE_START;
			volume = cue == DrawCue.BURN ? 0.5F : 0.8F;
			pitch = cue == DrawCue.BURN ? 1.15F : 1.0F;
			tick();
		}

		@Override
		public void tick() {
			x = player.getX();
			y = player.getEyeY();
			z = player.getZ();
		}

		private static SoundEvent event(DrawCue cue) {
			return switch (cue) {
				case START -> ModSounds.DRAW.get();
				case CIGARETTE_START -> ModSounds.CIGARETTE_DRAW.get();
				case BURN -> SoundEvents.FIRE_EXTINGUISH;
				case COUGH -> ModSounds.COUGH.get();
				case STOP -> throw new IllegalArgumentException("Stop has no sound");
			};
		}
	}
}
