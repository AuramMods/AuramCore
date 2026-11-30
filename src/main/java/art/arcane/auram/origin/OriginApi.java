package art.arcane.auram.origin;

import art.arcane.auram.Auram;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Consumer;

public final class OriginApi {
    public static final ResourceLocation KITCHEN_SINK = new ResourceLocation(Auram.MODID, "kitchen_sink");
    private static final String PROFILE = "auram:origin";
    private static final String ID = "Id";
    private static final String DATA = "Data";
    private static final Map<ResourceLocation, OriginDefinition> DEFINITIONS = new ConcurrentSkipListMap<>();

    static {
        define(new OriginDefinition(KITCHEN_SINK, "gui.auram.origin.kitchen_sink",
                new ResourceLocation(Auram.MODID, "textures/gui/origins/kitchen_sink.png"), 0x87cdc7,
                List.of(), Map.of(), List.of(), 20, new CompoundTag()));
    }

    private OriginApi() {}

    /** Publishes the current configuration for an origin ID. Existing selections keep the same ID. */
    public static void define(OriginDefinition definition) {
        DEFINITIONS.put(definition.id(), definition);
    }

    public static Collection<OriginDefinition> definitions() {
        return List.copyOf(DEFINITIONS.values());
    }

    public static Optional<OriginDefinition> definition(ResourceLocation id) {
        return id == null ? Optional.empty() : Optional.ofNullable(DEFINITIONS.get(id));
    }

    public static Optional<ResourceLocation> currentOrigin(Player player) {
        String id = profile(player).getString(ID);
        return id.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(id));
    }

    public static Optional<OriginDefinition> currentDefinition(Player player) {
        return currentOrigin(player).flatMap(OriginApi::definition);
    }

    public static CompoundTag playerData(ServerPlayer player) {
        return profile(player).getCompound(DATA).copy();
    }

    /** Applies an update on the server thread. The editor receives an isolated copy. */
    public static void updatePlayerData(ServerPlayer player, Consumer<CompoundTag> edit) {
        CompoundTag data = playerData(player);
        edit.accept(data);
        CompoundTag profile = profile(player);
        profile.put(DATA, data.copy());
        save(player, profile);
    }

    static CompoundTag profile(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(PROFILE);
    }

    static void save(Player player, CompoundTag profile) {
        CompoundTag persisted = player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        persisted.put(PROFILE, profile);
        player.getPersistentData().put(Player.PERSISTED_NBT_TAG, persisted);
    }

    static void select(ServerPlayer player, ResourceLocation id) {
        syncSelection(player, id);
    }

    static void syncSelection(Player player, ResourceLocation id) {
        CompoundTag profile = profile(player);
        if (id == null) profile.remove(ID);
        else profile.putString(ID, id.toString());
        save(player, profile);
    }
}
