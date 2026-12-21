package bazarusmoke.item;

import bazarusmoke.Bazarusmoke;
import bazarusmoke.catalog.Catalog;
import bazarusmoke.catalog.Catalog.Family;
import bazarusmoke.catalog.Catalog.Kind;
import bazarusmoke.catalog.Catalog.Part;
import bazarusmoke.catalog.ModItems;
import bazarusmoke.use.PuffRules;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class StackState {
	private static final String STATE = Bazarusmoke.MOD_ID + ":stack_state";
	private static final String CHARGE = "charge";
	private static final String COIL_LIFE = "coil_life";
	private static final String BURNT_PUFFS = "burnt_puffs";
	private static final String DRY_PUFFS = "dry_puffs";
	private static final String POWER = "power";
	private static final int MAX_BURNT_PUFFS = 3;
	private static final List<Kind> POD_REQUIRED = List.of(Kind.HOUSING, Kind.BATTERY, Kind.BOARD);
	private static final List<Kind> POD_SLOTS = List.of(Kind.HOUSING, Kind.BATTERY, Kind.BOARD, Kind.SCREEN, Kind.CARTRIDGE);
	private static final List<Kind> CARTRIDGE_SLOTS = List.of(Kind.TANK, Kind.COIL, Kind.MOUTHPIECE);

	private StackState() {}

	public static final class Parts {
		private final Map<Kind, ItemStack> slots;

		private Parts(Map<Kind, ItemStack> slots) {
			this.slots = slots;
		}

		public ItemStack housing() { return copy(Kind.HOUSING); }
		public ItemStack battery() { return copy(Kind.BATTERY); }
		public ItemStack board() { return copy(Kind.BOARD); }
		public ItemStack tank() { return copy(Kind.TANK); }
		public ItemStack coil() { return copy(Kind.COIL); }
		public ItemStack mouthpiece() { return copy(Kind.MOUTHPIECE); }
		public Optional<ItemStack> screen() { return optionalCopy(Kind.SCREEN); }
		public Optional<ItemStack> cartridge() { return optionalCopy(Kind.CARTRIDGE); }

		private ItemStack copy(Kind kind) {
			return slots.getOrDefault(kind, ItemStack.EMPTY).copy();
		}

		private Optional<ItemStack> optionalCopy(Kind kind) {
			return Optional.ofNullable(slots.get(kind)).map(ItemStack::copy);
		}
	}

	public static Optional<Parts> children(ItemStack stack) {
		return Optional.ofNullable(readAssembly(stack)).map(Assembly::parts);
	}

	public static ItemStack assemble(Item output, List<ItemStack> components) {
		ItemStack stack = new ItemStack(output);
		Part parent = singlePart(stack);
		if (parent == null || (parent.kind() != Kind.POD && parent.kind() != Kind.CARTRIDGE)) {
			return ItemStack.EMPTY;
		}
		List<Kind> required = required(parent.kind());
		int maxCount = required.size() + (parent.kind() == Kind.POD ? 1 : 0);
		if (components.size() < required.size() || components.size() > maxCount) {
			return ItemStack.EMPTY;
		}
		CompoundTag state = new CompoundTag();
		for (ItemStack child : components) {
			Part part = singlePart(child);
			if (part == null || (!required.contains(part.kind()) && !(parent.kind() == Kind.POD && part.kind() == Kind.SCREEN))
				|| !isComponent(child, part, parent.family()) || state.contains(slotKey(part.kind()))) {
				return ItemStack.EMPTY;
			}
			state.put(slotKey(part.kind()), child.save(new CompoundTag()));
		}
		for (Kind kind : required) {
			if (!state.contains(slotKey(kind))) {
				return ItemStack.EMPTY;
			}
		}
		if (parent.kind() == Kind.POD) {
			state.putInt(POWER, 2);
		}
		stack.getOrCreateTag().put(STATE, state);
		return readAssembly(stack) == null ? ItemStack.EMPTY : stack;
	}

	public static int charge(ItemStack battery) {
		Part part = singlePart(battery);
		if (part == null || part.kind() != Kind.BATTERY) {
			return -1;
		}
		if (!hasState(battery)) {
			return part.capacity();
		}
		CompoundTag state = readState(battery);
		return state != null && state.size() == 1 ? boundedInt(state, CHARGE, part.capacity()) : -1;
	}

	public static void setCharge(ItemStack battery, int charge) {
		if (charge < 0 || charge(battery) < 0 || charge > singlePart(battery).capacity()) {
			return;
		}
		battery.getOrCreateTagElement(STATE).putInt(CHARGE, charge);
	}

	public static int coilLife(ItemStack coil) {
		CoilState state = readCoil(coil);
		return state == null ? -1 : state.life();
	}

	public static int burntPuffs(ItemStack coil) {
		CoilState state = readCoil(coil);
		return state == null ? -1 : state.burntPuffs();
	}

	public static boolean setCoilState(ItemStack coil, int life, int burntPuffs) {
		if (life < 0 || burntPuffs < 0 || burntPuffs > MAX_BURNT_PUFFS || readCoil(coil) == null
			|| life > singlePart(coil).capacity()) {
			return false;
		}
		CompoundTag state = coil.getOrCreateTagElement(STATE);
		state.putInt(COIL_LIFE, life);
		state.putInt(BURNT_PUFFS, burntPuffs);
		return true;
	}

	private static int readDryPuffs(ItemStack housing) {
		if (!hasState(housing)) {
			return 0;
		}
		CompoundTag state = readState(housing);
		return state != null && state.size() == 1 ? boundedInt(state, DRY_PUFFS, PuffRules.MAX_DRY_PUFFS) : -1;
	}

	public static int dryPuffs(ItemStack pod) {
		Assembly assembly = readAssembly(pod);
		return assembly == null || assembly.power() < 0 ? -1 : readDryPuffs(assembly.parts().housing());
	}

	public static boolean setDryPuffs(ItemStack pod, int count) {
		Assembly assembly = readAssembly(pod);
		if (assembly == null || assembly.power() < 0 || count < 0 || count > PuffRules.MAX_DRY_PUFFS) {
			return false;
		}
		ItemStack housing = assembly.parts().housing();
		if (readDryPuffs(housing) == count) {
			return true;
		}
		if (count == 0) {
			housing.removeTagKey(STATE);
		} else {
			housing.getOrCreateTagElement(STATE).putInt(DRY_PUFFS, count);
		}
		return replaceChild(pod, Kind.HOUSING, housing);
	}

	public static int power(ItemStack pod) {
		Assembly assembly = readAssembly(pod);
		return assembly == null ? -1 : assembly.power();
	}

	public static List<Integer> powerSteps(ItemStack pod) {
		Assembly assembly = readAssembly(pod);
		return assembly == null ? List.of() : List.copyOf(assembly.steps());
	}

	public static boolean setPower(ItemStack pod, int stepInHalves) {
		Assembly assembly = readAssembly(pod);
		if (assembly == null || assembly.power() < 0 || !assembly.steps().contains(stepInHalves)) {
			return false;
		}
		readState(pod).putInt(POWER, stepInHalves);
		return true;
	}

	public static boolean setBattery(ItemStack pod, ItemStack battery) {
		return replaceChild(pod, Kind.BATTERY, battery);
	}

	public static boolean setTank(ItemStack cartridge, ItemStack tank) {
		return replaceChild(cartridge, Kind.TANK, tank);
	}

	public static boolean setCoil(ItemStack cartridge, ItemStack coil) {
		return replaceChild(cartridge, Kind.COIL, coil);
	}

	private static boolean replaceChild(ItemStack parent, Kind kind, ItemStack replacement) {
		Assembly assembly = readAssembly(parent);
		if (assembly == null) {
			return false;
		}
		ItemStack current = assembly.parts().slots.get(kind);
		Part part = singlePart(replacement);
		if (current == null || part == null || replacement.getItem() != current.getItem()
			|| !isComponent(replacement, part, singlePart(parent).family())) {
			return false;
		}
		readState(parent).put(slotKey(kind), replacement.save(new CompoundTag()));
		return true;
	}

	public static boolean setCartridge(ItemStack pod, ItemStack cartridgeOrEmpty) {
		Assembly assembly = readAssembly(pod);
		if (assembly == null || assembly.power() < 0) {
			return false;
		}
		String key = slotKey(Kind.CARTRIDGE);
		CompoundTag state = readState(pod);
		if (cartridgeOrEmpty == ItemStack.EMPTY) {
			state.remove(key);
			return true;
		}
		Part cartridgePart = singlePart(cartridgeOrEmpty);
		if (cartridgePart == null || cartridgePart.kind() != Kind.CARTRIDGE || cartridgePart.family() != Family.UNIVERSAL) {
			return false;
		}
		Assembly cartridge = readAssembly(cartridgeOrEmpty);
		if (cartridge == null) {
			return false;
		}
		int coilMax = singlePart(cartridge.parts().slots.get(Kind.COIL)).maxStep();
		int power = assembly.steps().stream()
			.filter(step -> step <= coilMax && step <= assembly.power())
			.mapToInt(Integer::intValue).max().orElse(-1);
		if (power < 0) {
			return false;
		}
		state.put(key, cartridgeOrEmpty.save(new CompoundTag()));
		if (power != assembly.power()) {
			state.putInt(POWER, power);
		}
		return true;
	}

	private record CoilState(int life, int burntPuffs) {}
	private record Assembly(Parts parts, List<Integer> steps, int power) {}

	private static CoilState readCoil(ItemStack coil) {
		Part part = singlePart(coil);
		if (part == null || part.kind() != Kind.COIL) {
			return null;
		}
		if (!hasState(coil)) {
			return new CoilState(part.capacity(), MAX_BURNT_PUFFS);
		}
		CompoundTag state = readState(coil);
		if (state == null || state.size() != 2) {
			return null;
		}
		int life = boundedInt(state, COIL_LIFE, part.capacity());
		int burnt = boundedInt(state, BURNT_PUFFS, MAX_BURNT_PUFFS);
		return life < 0 || burnt < 0 ? null : new CoilState(life, burnt);
	}

	private static Assembly readAssembly(ItemStack stack) {
		Part parent = singlePart(stack);
		CompoundTag state = readState(stack);
		if (parent == null || state == null || (parent.kind() != Kind.POD && parent.kind() != Kind.CARTRIDGE)) {
			return null;
		}
		boolean pod = parent.kind() == Kind.POD;
		Map<Kind, ItemStack> slots = new EnumMap<>(Kind.class);
		for (Kind kind : pod ? POD_SLOTS : CARTRIDGE_SLOTS) {
			String key = slotKey(kind);
			if (!state.contains(key)) {
				continue;
			}
			ItemStack child = readChild(state, key);
			Part part = singlePart(child);
			if (part == null || part.kind() != kind || !isComponent(child, part, parent.family())) {
				return null;
			}
			slots.put(kind, child);
		}
		if (!slots.keySet().containsAll(required(parent.kind())) || state.size() != slots.size() + (pod ? 1 : 0)) {
			return null;
		}
		Parts parts = new Parts(slots);
		if (!pod) {
			return new Assembly(parts, List.of(), -1);
		}
		int maxStep = singlePart(slots.get(Kind.BATTERY)).maxStep();
		if (slots.containsKey(Kind.CARTRIDGE)) {
			Assembly cartridge = readAssembly(slots.get(Kind.CARTRIDGE));
			if (cartridge == null) {
				return null;
			}
			maxStep = Math.min(maxStep, singlePart(cartridge.parts().slots.get(Kind.COIL)).maxStep());
		}
		int ceiling = maxStep;
		List<Integer> steps = singlePart(slots.get(Kind.BOARD)).steps().stream().filter(step -> step <= ceiling).toList();
		if (steps.isEmpty()) {
			return null;
		}
		int power = boundedInt(state, POWER, ceiling);
		return steps.contains(power) ? new Assembly(parts, steps, power) : null;
	}

	private static boolean isComponent(ItemStack stack, Part part, Family family) {
		if (part.family() != (part.kind() == Kind.HOUSING ? family : Family.UNIVERSAL)) {
			return false;
		}
		return switch (part.kind()) {
			case BATTERY -> charge(stack) >= 0;
			case COIL -> readCoil(stack) != null;
			case HOUSING -> readDryPuffs(stack) >= 0;
			case TANK -> !hasState(stack) && Liquid.fits(stack, part.capacity());
			case CARTRIDGE -> true;
			default -> !hasState(stack);
		};
	}

	private static ItemStack readChild(CompoundTag state, String key) {
		if (!state.contains(key, Tag.TAG_COMPOUND)) {
			return ItemStack.EMPTY;
		}
		CompoundTag child = state.getCompound(key);
		// check exact tag types before vanilla narrows Count or ignores malformed compounds
		if (!child.contains("id", Tag.TAG_STRING) || !child.contains("Count", Tag.TAG_BYTE) || child.getByte("Count") != 1) {
			return ItemStack.EMPTY;
		}
		for (String field : child.getAllKeys()) {
			if (!(field.equals("id") || field.equals("Count")
				|| ((field.equals("tag") || field.equals("ForgeCaps")) && child.contains(field, Tag.TAG_COMPOUND)))) {
				return ItemStack.EMPTY;
			}
		}
		ResourceLocation id = ResourceLocation.tryParse(child.getString("id"));
		if (id == null || !id.getNamespace().equals(Bazarusmoke.MOD_ID)) {
			return ItemStack.EMPTY;
		}
		String canonical = Catalog.legacyIds().getOrDefault(id.getPath(), id.getPath());
		if (ModItems.definition(new ItemStack(ModItems.byId(canonical))).isEmpty()) {
			return ItemStack.EMPTY;
		}
		CompoundTag copy = child.copy();
		copy.putString("id", Bazarusmoke.MOD_ID + ":" + canonical);
		return ItemStack.of(copy);
	}

	private static List<Kind> required(Kind kind) {
		return kind == Kind.POD ? POD_REQUIRED : CARTRIDGE_SLOTS;
	}

	private static String slotKey(Kind kind) {
		return kind.name().toLowerCase(Locale.ROOT);
	}

	private static Part singlePart(ItemStack stack) {
		return stack.getCount() == 1 ? ModItems.definition(stack).orElse(null) : null;
	}

	private static boolean hasState(ItemStack stack) {
		return stack.hasTag() && stack.getTag().contains(STATE);
	}

	private static CompoundTag readState(ItemStack stack) {
		return stack.getTagElement(STATE);
	}

	private static int boundedInt(CompoundTag tag, String key, int max) {
		if (!tag.contains(key, Tag.TAG_INT)) {
			return -1;
		}
		int value = tag.getInt(key);
		return value < 0 || value > max ? -1 : value;
	}
}
