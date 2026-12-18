package art.arcane.auram.compat.nomadictents;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.atmos.compat.nomadictents.TentDimensions;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import nomadictents.block.FrameBlock;
import nomadictents.block.TentBlock;
import nomadictents.item.MalletItem;
import nomadictents.item.TentItem;
import nomadictents.structure.TentPlacer;
import nomadictents.tileentity.TentDoorBlockEntity;
import nomadictents.util.Tent;
import nomadictents.util.TentLayers;
import nomadictents.util.TentSize;
import nomadictents.util.TentType;

import java.util.Set;
import java.util.function.Consumer;

public final class NomadicProgress {
    public static final String MOD = "nomadictents";
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "nomadic");
    public static final ResourceLocation ICON = id("mallet");
    private static final String DATA = "auram.nomadic";
    private static final Set<String> MATERIALS = Set.of("tent_canvas", "yurt_section", "tepee_section", "bedouin_section",
            "indlu_section", "shamiyana_section", "golden_crossbeams", "obsidian_crossbeams", "diamond_crossbeams");
    private static final Set<String> TOOLS = Set.of("mallet", "golden_mallet", "stone_tent_shovel", "iron_tent_shovel",
            "golden_tent_shovel", "obsidian_tent_shovel", "diamond_tent_shovel");
    private static final Set<String> BEAMS = Set.of("golden_crossbeams", "obsidian_crossbeams", "diamond_crossbeams");
    private static PlayerSection<Enrollment> enrollment;

    private NomadicProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Nomadic", "Pitch portable homes, furnish pocket rooms, and travel between camps.", ICON, 0xD7B373);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(NomadicProgress::crafted);
        bus.addListener(NomadicProgress::tick);
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("nomadic_enrollment", Enrollment.class, Enrollment::new);
        NomadicAdaptations.register(registrar);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.tryParse(path.contains(":") ? path : MOD + ":" + path);
    }

    public static boolean eligible(Player actor) {
        return actor instanceof ServerPlayer player && GameplaySkillXp.eligible(player);
    }

    public static boolean has(ServerPlayer player, String proof) {
        return state(player).getBoolean(proof);
    }

    public static boolean qualifies(ServerPlayer player, String proof) {
        if (!proof.startsWith("gear/")) return has(player, proof);
        ResourceLocation key = id(proof.substring(5));
        if (key == null) return false;
        var item = BuiltInRegistries.ITEM.get(key);
        return item != Items.AIR && (player.getOffhandItem().is(item)
                || player.getInventory().items.stream().anyMatch(stack -> stack.is(item))
                || player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0);
    }

    private static String key(TentSize size, TentType style) {
        return size.getSerializedName() + "_" + style.getSerializedName();
    }

    private static void work(ServerPlayer player, String proof, int first, String activity, int repeat, int cap) {
        discover(player);
        boolean known = has(player, proof);
        if (!known) save(player, data -> data.putBoolean(proof, true));
        GameplaySkillXp.first(player, SKILL, proof, proof, first);
        if (known && repeat > 0) GameplaySkillXp.repeated(player, SKILL, activity, repeat, cap);
    }

    private static void discover(ServerPlayer player) {
        if (!has(player, "discovery")) save(player, data -> data.putBoolean("discovery", true));
        var profile = enrollment == null ? null : AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (state.enrolled) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.enrolled = true;
            GameplaySkillXp.first(player, SKILL, "discovery", "camp", 10);
            profile.requestSave();
        }
    }

    private static void tick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !eligible(event.player) || event.player.tickCount % 20 != 0
                || enrollment == null) return;
        ServerPlayer player = (ServerPlayer) event.player;
        var profile = AuramAdapt.profile(player);
        if (profile == null) return;
        var state = profile.section(enrollment);
        if (!state.checked) {
            state.checked = true;
            for (String tool : TOOLS) {
                if (oldCraft(player, tool) && BuiltInRegistries.ITEM.get(id(tool)) instanceof MalletItem)
                    work(player, "make/" + tool, 7, "craft", 0, 0);
            }
            for (TentType style : TentType.values()) {
                for (TentSize size : TentSize.values()) {
                    String item = key(size, style);
                    if (oldCraft(player, item)) work(player, "make/" + item, 8, "craft", 0, 0);
                }
            }
        }
        if (has(player, "discovery")) discover(player);
    }

    private static boolean oldCraft(ServerPlayer player, String name) {
        var item = BuiltInRegistries.ITEM.get(id(name));
        return item != Items.AIR && player.getStats().getValue(Stats.ITEM_CRAFTED.get(item)) > 0;
    }

    private static Tent packedTent(ItemStack stack) {
        String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
        int separator = path.indexOf('_');
        if (separator < 0) return null;
        var size = TentSize.getByName(path.substring(0, separator)).result().orElse(null);
        var style = TentType.getByName(path.substring(separator + 1)).result().orElse(null);
        return size == null || style == null ? null : Tent.from(stack, style, size);
    }

    private static void crafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !eligible(player)) return;
        ItemStack output = event.getCrafting();
        ResourceLocation result = BuiltInRegistries.ITEM.getKey(output.getItem());
        if (!MOD.equals(result.getNamespace())) return;
        String path = result.getPath();
        if (!(output.getItem() instanceof TentItem)) {
            if (output.getItem() instanceof MalletItem || has(player, "discovery") && (TOOLS.contains(path) || MATERIALS.contains(path)))
                work(player, "make/" + path, 7, "craft", 1, 12);
            return;
        }

        ItemStack prior = ItemStack.EMPTY;
        var grid = event.getInventory();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            ItemStack ingredient = grid.getItem(i);
            if (ingredient.getItem() instanceof TentItem) {
                prior = ingredient;
                break;
            }
        }
        Tent updated = packedTent(output);
        if (updated == null) return;
        if (prior.isEmpty()) {
            work(player, "make/" + path, 8, "craft", 1, 12);
            return;
        }
        Tent former = packedTent(prior);
        if (former == null || former.getType() != updated.getType() || former.getId() != updated.getId()) return;
        if (updated.getSize().ordinal() == former.getSize().ordinal() + 1) {
            work(player, "size/" + updated.getSize().getSerializedName(), 12, "size", 2, 16);
            for (int i = 0; i < grid.getContainerSize(); i++) {
                ItemStack ingredient = grid.getItem(i);
                ResourceLocation material = BuiltInRegistries.ITEM.getKey(ingredient.getItem());
                if (!MOD.equals(material.getNamespace()) || !BEAMS.contains(material.getPath())) continue;
                int rate = NomadicAdaptations.benefit(player, NomadicAdaptations.Perk.BRACE);
                if (accrue(player, "refund/" + material.getPath(), rate)) refund(player, ingredient);
                work(player, "size/crossbeams", 9, "size", 0, 0);
                break;
            }
        } else if (former.getSize() == updated.getSize() && updated.getLayers() == former.getLayers() + 1
                && updated.getLayers() <= TentLayers.getMaxLayers(updated.getSize())) {
            int available = NomadicAdaptations.benefit(player, NomadicAdaptations.Perk.DIG);
            for (int i = 0; i < grid.getContainerSize() && available > 0; i++) {
                ItemStack ingredient = grid.getItem(i);
                if (!ingredient.is(ItemTags.DIRT)) continue;
                refund(player, ingredient);
                available--;
            }
            work(player, "floor/layer", 8, "floor", 1, 10);
            work(player, "floor/" + updated.getLayers(), 9, "floor", 0, 0);
        } else if (former.getSize() == updated.getSize() && former.getLayers() == updated.getLayers()
                && former.getType() == TentType.SHAMIYANA && updated.getColor() != former.getColor()) {
            work(player, "color/dyed", 9, "color", 1, 8);
        }
    }

    public static void pitched(ServerPlayer player, ServerLevel level, BlockPos pos, TentDoorBlockEntity door) {
        Tent tent = door.getTent();
        if (!door.isOwner(player) || tent.getId() <= 0) return;
        work(player, "site/pitched", 9, "pitch", 1, 10);
        CompoundTag state = state(player);
        if (state.getInt("packed_id") == tent.getId() && (!state.getString("packed_world").equals(dimension(level))
                || state.getLong("packed_pos") != pos.asLong())) {
            save(player, data -> {
                data.putInt("moved_id", tent.getId());
                data.putString("moved_world", dimension(level));
                data.putLong("moved_pos", pos.asLong());
            });
            work(player, "move/pitched", 10, "pitch", 0, 0);
        }
    }

    public static void finishedFrame(ServerPlayer player, ServerLevel world, BlockPos panel) {
        BlockPos found = FrameBlock.locateDoor(world, panel, block -> block instanceof TentBlock);
        if (found == null || !(world.getBlockEntity(found) instanceof TentDoorBlockEntity door)
                || door.getTent().getId() <= 0) return;
        work(player, "frame/finished", 8, "assembly", 1, 15);
        Tent tent = door.getTent();
        if (TentPlacer.getInstance().isTent(world, found, tent.getType(),
                TentPlacer.getOverworldSize(tent.getSize()), door.getDirection())) {
            work(player, "frame/assembled", 13, "assembly", 2, 12);
            work(player, "style/" + tent.getType().getSerializedName(), 6, "assembly", 0, 0);
        }
    }

    public static void packed(ServerPlayer player, ServerLevel world, BlockPos pos, Tent tent) {
        int id = tent.getId();
        if (id <= 0) return;
        work(player, "site/packed", 10, "packing", 1, 10);
        save(player, data -> {
            data.putInt("packed_id", id);
            data.putString("packed_world", dimension(world));
            data.putLong("packed_pos", pos.asLong());
        });
    }

    public static void traveled(ServerPlayer player, ServerLevel source, BlockPos doorPos, Tent tent) {
        ServerLevel destination = player.serverLevel();
        boolean inside = TentDimensions.isTent(destination);
        if (destination == source || inside == TentDimensions.isTent(source) || tent.getId() <= 0) return;
        if (!inside) {
            int seconds = NomadicAdaptations.benefit(player, NomadicAdaptations.Perk.TRAIL);
            work(player, "travel/exit", 8, "travel", 1, 8);
            long now = player.server.overworld().getGameTime();
            CompoundTag state = state(player);
            if (seconds > 0 && (!state.contains("trail_tick") || now - state.getLong("trail_tick") >= 600)) {
                player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, seconds * 20));
                save(player, data -> data.putLong("trail_tick", now));
            }
            return;
        }

        BlockPos insideDoor = Tent.calculatePos(tent.getId());
        if (!(destination.getBlockEntity(insideDoor) instanceof TentDoorBlockEntity inner)
                || inner.getTent().getId() != tent.getId()) return;
        work(player, "travel/enter", 12, "travel", 1, 8);
        work(player, "pocket/" + inner.getTent().getSize().getSerializedName(), 8, "travel", 0, 0);
        int layers = inner.getTent().getLayers();
        if (layers > 0) work(player, "pocket/layer_" + layers, 7 + layers, "travel", 0, 0);
        CompoundTag state = state(player);
        if (state.getInt("moved_id") == tent.getId() && state.getLong("moved_pos") == doorPos.asLong()
                && state.getString("moved_world").equals(dimension(source))
                && state.getString("last_pocket").equals(dimension(destination))) {
            work(player, "move/pocket", 17, "travel", 0, 0);
            save(player, data -> data.remove("moved_id"));
        }
        save(player, data -> data.putString("last_pocket", dimension(destination)));
    }

    public static boolean saveMalletWear(ServerPlayer player) {
        return accrue(player, "refund/mallet", NomadicAdaptations.benefit(player, NomadicAdaptations.Perk.STEWARD));
    }

    private static boolean accrue(ServerPlayer player, String key, int rate) {
        if (rate <= 0) return false;
        int balance = state(player).getInt(key) + rate;
        save(player, data -> data.putInt(key, balance % 100));
        return balance >= 100;
    }

    private static void refund(ServerPlayer player, ItemStack cost) {
        ItemStack returned = cost.copyWithCount(1);
        if (!player.getInventory().add(returned)) player.drop(returned, false);
    }

    private static String dimension(Level world) {
        return world.dimension().location().toString();
    }

    private static CompoundTag state(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private static void save(ServerPlayer player, Consumer<CompoundTag> change) {
        var root = player.getPersistentData();
        var persisted = root.getCompound(Player.PERSISTED_NBT_TAG);
        var progression = persisted.getCompound(DATA);
        change.accept(progression);
        persisted.put(DATA, progression);
        root.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static final class Enrollment {
        private boolean enrolled;
        private transient boolean checked;
    }
}
