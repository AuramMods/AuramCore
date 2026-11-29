package art.arcane.auram.compat.wicken;

import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.ArrayList;
import java.util.List;

public final class WickenWorkstation {
    private static final String DATA = "auram.wicken_operator";

    private WickenWorkstation() {}

    public static <T extends BlockEntity & Container> void record(T station, String key, Player actor,
                                                                   int slot, int slots) {
        if (!(station.getLevel() instanceof ServerLevel) || !(actor instanceof ServerPlayer player)
                || !GameplaySkillXp.eligible(player)) return;
        CompoundTag data = station.getPersistentData().getCompound(DATA);
        CompoundTag proof = new CompoundTag();
        proof.putUUID("player", player.getUUID());
        ListTag input = new ListTag();
        for (int i = slot; i < slot + slots; i++) {
            input.add(station.getItem(i).save(new CompoundTag()));
        }
        proof.put("input", input);
        data.put(key, proof);
        station.getPersistentData().put(DATA, data);
        station.getLevel().blockEntityChanged(station.getBlockPos());
    }

    public static <T extends BlockEntity & Container> ServerPlayer operator(T station, String key, int slot, int slots) {
        CompoundTag proof = station.getPersistentData().getCompound(DATA).getCompound(key);
        if (!proof.hasUUID("player") || !(station.getLevel() instanceof ServerLevel level)) return null;
        ListTag input = proof.getList("input", Tag.TAG_COMPOUND);
        if (input.size() != slots) return null;
        for (int i = 0; i < slots; i++) {
            if (!sameStack(ItemStack.of(input.getCompound(i)), station.getItem(slot + i))) return null;
        }
        return online(station, proof);
    }

    public static ServerPlayer igniter(BlockEntity station) {
        CompoundTag proof = station.getPersistentData().getCompound(DATA).getCompound("sage");
        return proof.hasUUID("player") ? online(station, proof) : null;
    }

    private static ServerPlayer online(BlockEntity station, CompoundTag proof) {
        if (!(station.getLevel() instanceof ServerLevel level)) return null;
        var player = level.getServer().getPlayerList().getPlayer(proof.getUUID("player"));
        return GameplaySkillXp.eligible(player) && player.level() == level ? player : null;
    }

    public static void clear(BlockEntity station, String key) {
        CompoundTag data = station.getPersistentData().getCompound(DATA);
        if (!data.contains(key) || !(station.getLevel() instanceof ServerLevel)) return;
        data.remove(key);
        station.getLevel().blockEntityChanged(station.getBlockPos());
    }

    public static List<ItemStack> snapshot(Container container, int slots) {
        List<ItemStack> items = new ArrayList<>(slots);
        for (int i = 0; i < slots; i++) items.add(container.getItem(i).copy());
        return items;
    }

    public static <T extends BlockEntity & Container> void recordBatch(T station, Player actor, List<ItemStack> before) {
        for (int i = 0; i < before.size(); i++) {
            ItemStack prior = before.get(i);
            ItemStack current = station.getItem(i);
            if (!current.isEmpty() && (current.getCount() > prior.getCount() || !sameItem(current, prior))) {
                record(station, "batch", actor, 0, before.size());
                return;
            }
        }
    }

    private static boolean sameStack(ItemStack first, ItemStack second) {
        return first.getCount() == second.getCount() && sameItem(first, second);
    }

    private static boolean sameItem(ItemStack first, ItemStack second) {
        if (first.isEmpty() && second.isEmpty()) return true;
        if (!first.is(second.getItem())) return false;
        CompoundTag firstTag = first.getTag();
        CompoundTag secondTag = second.getTag();
        if (firstTag == null || firstTag.isEmpty()) return secondTag == null || secondTag.isEmpty();
        return firstTag.equals(secondTag);
    }
}
