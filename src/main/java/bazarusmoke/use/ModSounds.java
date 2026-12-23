package bazarusmoke.use;

import bazarusmoke.Bazarusmoke;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModSounds {
	private static final DeferredRegister<SoundEvent> SOUNDS =
		DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, Bazarusmoke.MOD_ID);

	public static final RegistryObject<SoundEvent> DRAW = SOUNDS.register("puff_draw",
		() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Bazarusmoke.MOD_ID, "puff_draw")));
	public static final RegistryObject<SoundEvent> CIGARETTE_DRAW = SOUNDS.register("puff_draw_cigarette",
		() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Bazarusmoke.MOD_ID, "puff_draw_cigarette")));
	public static final RegistryObject<SoundEvent> COUGH = SOUNDS.register("puff_cough",
		() -> SoundEvent.createVariableRangeEvent(new ResourceLocation(Bazarusmoke.MOD_ID, "puff_cough")));

	private ModSounds() {}

	public static void register(IEventBus modBus) {
		SOUNDS.register(modBus);
	}
}
