package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.net.ModNetwork;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = Bazarusmoke.MOD_ID)
public final class PassiveSmoke {
	private static final Map<ServerLevel, List<PassiveSmokeCloud>> CLOUDS = new HashMap<>();

	private PassiveSmoke() {}

	static void add(ServerLevel level, UUID owner, Vec3 mouth, int lifetime, int strength, int ticks) {
		if (strength > 0 && ticks > 0) {
			var cloud = new PassiveSmokeCloud(owner, mouth.x, mouth.y, mouth.z, level.getGameTime(), lifetime, strength, ticks);
			CLOUDS.computeIfAbsent(level, key -> new ArrayList<>()).add(cloud);
		}
	}

	@SubscribeEvent
	public static void onLevelTick(TickEvent.LevelTickEvent event) {
		if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) {
			return;
		}
		List<PassiveSmokeCloud> clouds = CLOUDS.get(level);
		if (clouds == null) {
			return;
		}
		long now = level.getGameTime();
		clouds.removeIf(cloud -> cloud.expired(now));
		if (clouds.isEmpty()) {
			CLOUDS.remove(level);
			return;
		}
		for (ServerPlayer player : level.players()) {
			Vec3 eye = player.getEyePosition();
			for (PassiveSmokeCloud cloud : clouds) {
				if (cloud.expose(now, player.getUUID(), player.isAlive(), player.isSpectator(), eye.x, eye.y, eye.z)) {
					ModNetwork.sendTorque(player, cloud.strength(), cloud.ticks(), true);
				}
			}
		}
	}

	@SubscribeEvent
	public static void onLevelUnload(LevelEvent.Unload event) {
		if (event.getLevel() instanceof ServerLevel level) {
			CLOUDS.remove(level);
		}
	}
}
