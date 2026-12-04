package dev.moddeus.client;

import dev.moddeus.live.Gear;
import dev.moddeus.live.OnReload;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.core.ClientAsset;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Player skin overrides for every mod, no mixin: each player's PlayerInfo.skinLookup is wrapped (reflection) once.
 * PlayerSkins.put("<key>", uuid -> skin or null) adds an override (first non-null wins; re-put in @OnReload, remove in @OnUnload).
 * PlayerSkins.hidden() = fully transparent skin: the vanilla body disappears, so a suit or 3D body drawn on the player's pose
 * (GearArmor parts, render layers) IS the body and can have any shape. The first-person arm, inventory doll and tab list keep
 * the painted skin. Built in: a full suit (mc worn --suit on all four armor slots) hides the wearer's body.
 */
public final class PlayerSkins {
	private PlayerSkins() {}

	static Map<String, Function<UUID, PlayerSkin>> OVERRIDES;
	static Map<PlayerInfo, Boolean> wrapped;
	static PlayerSkin HIDDEN;
	static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

	@OnReload
	public static void hook() {
		if (OVERRIDES == null) OVERRIDES = new LinkedHashMap<>();
		if (wrapped == null) wrapped = new WeakHashMap<>();
		OVERRIDES.put("moddeus:suit", PlayerSkins::suit);
		System.getProperties().put("moddeus.skins", (Function<UUID, Object>) PlayerSkins::skinFor); // wrappers read through this, so swaps reach them
		if (System.getProperties().putIfAbsent("moddeus.skins.tick", Boolean.TRUE) == null) ClientTickEvents.END_CLIENT_TICK.register(PlayerSkins::tick);
	}

	public static void put(String key, Function<UUID, PlayerSkin> skin) { if (OVERRIDES == null) hook(); OVERRIDES.put(key, skin); }
	public static void remove(String key) { if (OVERRIDES != null) OVERRIDES.remove(key); }

	public static PlayerSkin hidden() {
		if (HIDDEN == null) HIDDEN = PlayerSkin.insecure(new ClientAsset.ResourceTexture(Identifier.fromNamespaceAndPath("moddeus", "hidden_skin"),
			Identifier.fromNamespaceAndPath("moddeus", "textures/entity/hidden_skin.png")), null, null, PlayerModelType.WIDE);
		return HIDDEN;
	}

	static Object skinFor(UUID u) {
		if (OVERRIDES == null) return null;
		for (Function<UUID, PlayerSkin> f : OVERRIDES.values()) {
			PlayerSkin s;
			try { s = f.apply(u); } catch (Throwable e) { continue; }
			if (s != null) return s == HIDDEN && (selfFirstPerson(u) || paintedCaller()) ? null : s;
		}
		return null;
	}

	/** First person never draws your own body, only the arm: keep it painted (the stack check misses 26.3's arm path: invisible arm). */
	static boolean selfFirstPerson(UUID u) {
		Minecraft mc = Minecraft.getInstance();
		return mc.player != null && mc.player.getUUID().equals(u) && mc.options.getCameraType().isFirstPerson();
	}

	/** Callers that keep the painted skin even when the body is hidden: first-person arm, inventory doll, tab list / face icons. */
	static boolean paintedCaller() {
		return StackWalker.getInstance().walk(st -> st.limit(30).anyMatch(f -> { String c = f.getClassName();
			return c.contains("ItemInHandRenderer") || c.contains("FirstPersonHandsAndItems") || c.contains("InventoryScreen")
				|| c.contains("PlayerTabOverlay") || c.contains("PlayerFaceExtractor") || c.contains("SpectatorGui"); }));
	}

	/** A full suit (every armor slot a Gear.SUIT item): the suit's own model is the body. */
	static PlayerSkin suit(UUID u) {
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || Gear.SUIT == null || Gear.SUIT.isEmpty()) return null;
		Player p = mc.level.getPlayerByUUID(u);
		if (p == null) return null;
		for (EquipmentSlot s : ARMOR) if (!Gear.SUIT.contains(BuiltInRegistries.ITEM.getKey(p.getItemBySlot(s).getItem()))) return null;
		return hidden();
	}

	static void tick(Minecraft mc) {
		if (mc.level == null || mc.getConnection() == null || wrapped == null) return;
		for (Player pl : mc.level.players()) {
			PlayerInfo info = mc.getConnection().getPlayerInfo(pl.getUUID());
			if (info == null || wrapped.containsKey(info)) continue;
			try {
				var f = PlayerInfo.class.getDeclaredField("skinLookup");
				f.setAccessible(true);
				info.getSkin(); // skinLookup is lazy (null until the first getSkin): a null orig crashed the render frame
				@SuppressWarnings("unchecked") Supplier<PlayerSkin> orig = (Supplier<PlayerSkin>) f.get(info);
				if (orig == null) continue;
				UUID id = pl.getUUID();
				Supplier<PlayerSkin> w = () -> {
					if (System.getProperties().get("moddeus.skins") instanceof Function<?, ?> g) {
						@SuppressWarnings("unchecked") Object s = ((Function<UUID, Object>) g).apply(id);
						if (s instanceof PlayerSkin ps) return ps;
					}
					return orig.get();
				};
				f.set(info, w);
				wrapped.put(info, Boolean.TRUE);
			} catch (ReflectiveOperationException e) { dev.moddeus.Moddeus.LOG.warn("PlayerSkins: can't wrap {}", pl.getName().getString(), e); wrapped.put(info, Boolean.FALSE); }
		}
	}
}
