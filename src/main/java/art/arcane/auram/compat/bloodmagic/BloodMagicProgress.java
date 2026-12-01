package art.arcane.auram.compat.bloodmagic;

import art.arcane.adapt.api.addon.ContentRegistrar;
import art.arcane.adapt.api.player.PlayerSection;
import art.arcane.auram.books.CarriedGuideOpened;
import art.arcane.auram.compat.adapt.AuramAdapt;
import art.arcane.auram.compat.adapt.AuramSkills;
import art.arcane.auram.compat.adapt.GameplaySkillXp;
import art.arcane.auram.mixin.bloodmagic.SoulNetworksAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEquipmentChangeEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import wayoftime.bloodmagic.altar.IBloodAltar;
import wayoftime.bloodmagic.api.compat.IDemonWill;
import wayoftime.bloodmagic.api.compat.IDemonWillGem;
import wayoftime.bloodmagic.common.item.BloodMagicItems;
import wayoftime.bloodmagic.common.item.IBloodOrb;
import wayoftime.bloodmagic.common.item.IBindable;
import wayoftime.bloodmagic.common.item.soul.ItemMonsterSoul;
import wayoftime.bloodmagic.common.item.soul.ItemSentientSword;
import wayoftime.bloodmagic.common.tile.TileAlchemicalReactionChamber;
import wayoftime.bloodmagic.common.tile.TileAlchemyArray;
import wayoftime.bloodmagic.common.tile.TileAlchemyTable;
import wayoftime.bloodmagic.common.tile.TileAltar;
import wayoftime.bloodmagic.common.tile.TileInventory;
import wayoftime.bloodmagic.common.tile.TileSoulForge;
import wayoftime.bloodmagic.core.data.BMWorldSavedData;
import wayoftime.bloodmagic.ritual.Ritual;
import wayoftime.bloodmagic.api.compat.EnumDemonWillType;

public final class BloodMagicProgress {
    public static final ResourceLocation SKILL = ResourceLocation.fromNamespaceAndPath("auram", "demonic");
    private static final ResourceLocation DUNGEON = ResourceLocation.fromNamespaceAndPath("bloodmagic", "dungeon");
    private static final ResourceLocation PATCHOULI_BOOK = ResourceLocation.fromNamespaceAndPath("patchouli", "guide_book");
    private static final String BLOOD_MAGIC_GUIDE = "bloodmagic:guide";
    private static final String DATA = "auram.bloodmagic";
    private static final String OFFERING_OWNER = "auram.bloodmagic.offering_owner";
    private static PlayerSection<Enrollment> enrollment;

    private BloodMagicProgress() {}

    public static void install() {
        AuramSkills.register(SKILL.getPath(), "Demonic",
                "Practice blood rites, shape Demon Will, and carve a path through the Demon Realm.",
                ResourceLocation.fromNamespaceAndPath("bloodmagic", "weakbloodorb"), 0xA83D50);
        CarriedGuideOpened.listen(BloodMagicProgress::isDiscoveryBook, BloodMagicProgress::discover);
        var bus = MinecraftForge.EVENT_BUS;
        bus.addListener(BloodMagicProgress::onPickup);
        bus.addListener(BloodMagicProgress::onCraft);
        bus.addListener(BloodMagicProgress::onLogin);
        bus.addListener(BloodMagicProgress::onEquipmentChanged);
        bus.addListener(BloodMagicProgress::onTick);
        bus.addListener(BloodMagicProgress::onTravel);
        bus.addListener(EventPriority.LOWEST, BloodMagicProgress::onDeath);
        bus.addListener(EventPriority.LOWEST, BloodMagicProgress::onBreak);
        BloodMagicAdaptations.install();
    }

    public static void register(ContentRegistrar registrar) {
        enrollment = registrar.playerSection("demonic_enrollment", Enrollment.class, Enrollment::new);
        BloodMagicAdaptations.register(registrar);
    }

    static boolean discovered(ServerPlayer player) {
        return has(player, "discovery");
    }

    private static boolean reveals(ItemStack stack) {
        return stack.is(BloodMagicItems.BLOOD_ALTAR_ITEM.get()) || stack.getItem() instanceof IBloodOrb;
    }

    private static boolean isDiscoveryBook(ItemStack stack) {
        if (stack.is(BloodMagicItems.EXPERIENCE_TOME.get())) return true;
        var tag = stack.getTag();
        return tag != null && PATCHOULI_BOOK.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()))
                && BLOOD_MAGIC_GUIDE.equals(tag.getString("patchouli:book"));
    }

    private static void onEquipmentChanged(LivingEquipmentChangeEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getSlot().getType() == EquipmentSlot.Type.HAND
                && !discovered(player) && isDiscoveryBook(event.getTo())) discover(player);
    }

    private static void onPickup(PlayerEvent.ItemPickupEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        if (reveals(event.getStack())) discover(player);
        if (event.getStack().getItem() instanceof ItemMonsterSoul && discovered(player)) {
            mark(player, "will");
            GameplaySkillXp.first(player, SKILL, "harvest_will", "first_pickup", 16);
        }
    }

    private static void onCraft(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        ItemStack result = event.getCrafting();
        if (reveals(result)) discover(player);
        if (result.isEmpty() || !discovered(player)) return;
        var key = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (!key.getNamespace().equals("bloodmagic")) return;
        int count = 0;
        var grid = event.getInventory();
        for (int i = 0; i < grid.getContainerSize(); i++) {
            if (!grid.getItem(i).isEmpty()) count++;
        }
        if (count > 1 && !key.getPath().startsWith("dungeon_")) {
            output(player, result);
            GameplaySkillXp.repeated(player, SKILL, "crafting", 4 + count, 120);
        }
    }

    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        reconcile(player);
        if (inDungeon(player)) arrived(player);
    }

    private static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && event.player instanceof ServerPlayer player
                && player.tickCount % 40 == 0) reconcile(player);
    }

    private static void reconcile(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player)) return;
        var profile = AuramAdapt.profile(player);
        if (profile == null || enrollment == null || profile.section(enrollment).processed) return;
        if (!discovered(player) && (isDiscoveryBook(player.getMainHandItem()) || isDiscoveryBook(player.getOffhandItem()))) {
            mark(player, "discovery");
        }
        if (!discovered(player)) {
            var slots = player.getInventory();
            for (int i = 0; i < slots.getContainerSize(); i++) {
                if (reveals(slots.getItem(i))) {
                    mark(player, "discovery");
                    break;
                }
            }
            if (!discovered(player) && orbTier(player) > 0) {
                mark(player, "discovery");
            }
        }
        if (discovered(player)) discover(player);
    }

    public static void discover(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player)) return;
        mark(player, "discovery");
        var profile = AuramAdapt.profile(player);
        if (profile == null || enrollment == null) return;
        var state = profile.section(enrollment);
        if (state.processed) return;
        var result = AuramSkills.assign(player, SKILL);
        if (result == AuramSkills.Change.CHANGED || result == AuramSkills.Change.UNCHANGED) {
            state.processed = true;
            profile.requestSave();
        }
    }

    public static boolean hasUsedAltarTier(ServerPlayer player, int tier) {
        return has(player, "altar_tier/" + tier);
    }

    public static boolean hasMadeImbuedSlate(ServerPlayer player) {
        return has(player, "item/infusedslate");
    }

    public static void touchedAltar(Player actor, TileAltar altar) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        discover(player);
        int tier = Math.min(altar.getTier(), 5);
        for (int i = 2; i <= tier; i++) {
            if (!has(player, "altar_tier/" + i)) {
                mark(player, "altar_tier/" + i);
                GameplaySkillXp.first(player, SKILL, "altar_tier", Integer.toString(i), 8 * i);
            }
        }
    }

    public static void supplied(TileInventory tile, Player actor, int slot) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        if (tile instanceof TileAltar || tile instanceof TileAlchemyArray) {
            tile.getPersistentData().putUUID(ownerKey(slot), player.getUUID());
            tile.setChanged();
        }
    }

    public static void inputChanged(TileInventory tile, int slot) {
        if ((tile instanceof TileAltar && slot == 0) || (tile instanceof TileAlchemyArray && slot < 2)) {
            tile.getPersistentData().remove(ownerKey(slot));
        }
    }

    private static String ownerKey(int slot) {
        return OFFERING_OWNER + slot;
    }

    public static ServerPlayer supplier(TileInventory tile, int slot) {
        var data = tile.getPersistentData();
        return data.hasUUID(ownerKey(slot)) && tile.getLevel() instanceof ServerLevel level
                ? level.getServer().getPlayerList().getPlayer(data.getUUID(ownerKey(slot))) : null;
    }

    public static void altarCraft(ServerPlayer player, TileAltar altar, ItemStack stack) {
        if (stack.isEmpty() || !GameplaySkillXp.eligible(player)) return;
        touchedAltar(player, altar);
        mark(player, "altar_craft");
        if (stack.getItem() instanceof IBloodOrb) mark(player, "orb_made");
        output(player, stack);
        GameplaySkillXp.repeated(player, SKILL, "altar", 10 + 4 * altar.getTier(), 260);
    }

    public static void filledAltar(ServerPlayer player, IBloodAltar altar, int before) {
        if (!GameplaySkillXp.eligible(player) || altar.getCurrentBlood() <= before) return;
        discover(player);
        mark(player, "offering");
        GameplaySkillXp.repeated(player, SKILL, "offering", 5 + Math.min(10, (altar.getCurrentBlood() - before) / 400), 70);
    }

    public static ServerPlayer alchemist(TileAlchemyTable table) {
        ItemStack orb = table.getItem(TileAlchemyTable.orbSlot);
        if (!(orb.getItem() instanceof IBloodOrb) || !(orb.getItem() instanceof IBindable bindable)
                || !(table.getLevel() instanceof ServerLevel level)) return null;
        var binding = bindable.getBinding(orb);
        return binding == null ? null : level.getServer().getPlayerList().getPlayer(binding.getOwnerId());
    }

    public static void alchemyCraft(TileAlchemyTable table, ItemStack result, boolean flask) {
        var player = alchemist(table);
        if (result.isEmpty() || !GameplaySkillXp.eligible(player)) return;
        discover(player);
        mark(player, "alchemy");
        if (flask) mark(player, "flask");
        output(player, result);
        GameplaySkillXp.repeated(player, SKILL, flask ? "flask" : "alchemy", flask ? 23 : 13, 240);
    }

    public static void collectedWorkshopOutput(Player actor, TileInventory tile, int slot, ItemStack formerOutput) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player) || formerOutput.isEmpty()) return;
        var remaining = tile.getItem(slot);
        if (ItemStack.isSameItemSameTags(remaining, formerOutput) && remaining.getCount() >= formerOutput.getCount()) return;
        boolean forge = tile instanceof TileSoulForge;
        boolean chamber = tile instanceof TileAlchemicalReactionChamber;
        if (!forge && !chamber) return;
        discover(player);
        String activity = forge ? "hellfire" : "reaction_chamber";
        mark(player, activity);
        output(player, formerOutput);
        GameplaySkillXp.repeated(player, SKILL, activity, forge ? 17 : 14, 240);
    }

    public static void arrayCraft(TileAlchemyArray array) {
        var player = supplier(array, 1);
        if (!GameplaySkillXp.eligible(player)) return;
        discover(player);
        mark(player, "array");
        GameplaySkillXp.repeated(player, SKILL, "array", 16, 220);
    }

    public static void activatedRitual(Player actor, Ritual ritual) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)) return;
        discover(player);
        mark(player, "ritual");
        mark(player, "ritual/" + ritual.getName());
        GameplaySkillXp.first(player, SKILL, "ritual", ritual.getName(),
                24 + Math.min(36, ritual.getActivationCost() / 3000));
    }

    public static void openedRoom(Player actor, Item key) {
        if (!(actor instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !discovered(player) || !inDungeon(player)) return;
        var id = BuiltInRegistries.ITEM.getKey(key);
        if (!id.getNamespace().equals("bloodmagic")) return;
        mark(player, "key/" + id.getPath());
        GameplaySkillXp.repeated(player, SKILL, "realm_rooms", id.getPath().equals("mineentrancekey") ? 40 : 22, 220);
    }

    public static boolean inDungeon(ServerPlayer player) {
        return player.serverLevel().dimension().location().equals(DUNGEON);
    }

    private static void onTravel(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && inDungeon(player)) arrived(player);
    }

    private static void arrived(ServerPlayer player) {
        if (!GameplaySkillXp.eligible(player) || !discovered(player)) return;
        mark(player, "realm");
        GameplaySkillXp.first(player, SKILL, "realm", "arrival", 45);
    }

    static boolean hostile(LivingEntity entity) {
        return entity.getType().getCategory() == MobCategory.MONSTER;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !discovered(player) || !hostile(event.getEntity())) return;
        if (inDungeon(player)) {
            mark(player, "realm_combat");
            GameplaySkillXp.repeated(player, SKILL, "realm_combat", 11, 150);
        }
        if (event.getSource().getDirectEntity() == player && player.getMainHandItem().getItem() instanceof ItemSentientSword) {
            mark(player, "sentient_kill");
            mark(player, "will");
            GameplaySkillXp.repeated(player, SKILL, "sentient_combat", 9, 130);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !GameplaySkillXp.eligible(player)
                || !discovered(player) || !inDungeon(player) || !player.hasCorrectToolForDrops(event.getState())) return;
        var key = BuiltInRegistries.BLOCK.getKey(event.getState().getBlock());
        if (key.getNamespace().equals("bloodmagic") && key.getPath().equals("dungeon_ore")) {
            mark(player, "demonite_mined");
            GameplaySkillXp.repeated(player, SKILL, "demonite", 14, 140);
        }
    }

    static void trainedArmour(ServerPlayer player) {
        mark(player, "living_trained");
        GameplaySkillXp.first(player, SKILL, "living_armour", "first_training", 30);
    }

    private static void output(ServerPlayer player, ItemStack result) {
        var key = BuiltInRegistries.ITEM.getKey(result.getItem());
        if (key.getNamespace().equals("bloodmagic")) mark(player, "item/" + key.getPath());
    }

    static boolean evidence(ServerPlayer player, String milestone) {
        if (has(player, milestone)) return true;
        if (milestone.equals("bound_orb")) return orbTier(player) > 0;
        var inventory = player.getInventory();
        if (milestone.equals("will")) {
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (hasWill(inventory.getItem(slot))) return true;
            }
        }
        if (milestone.startsWith("item/")) {
            var item = ResourceLocation.tryParse("bloodmagic:" + milestone.substring(5));
            if (item == null) return false;
            var wanted = BuiltInRegistries.ITEM.getOptional(item).orElse(null);
            if (wanted == null) return false;
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                if (inventory.getItem(slot).is(wanted)) return true;
            }
            if (wanted instanceof IBloodOrb orb) {
                var recognizedOrb = orb.getOrb(new ItemStack(wanted));
                return recognizedOrb != null && orbTier(player) >= recognizedOrb.getTier();
            }
        }
        return false;
    }

    private static boolean hasWill(ItemStack item) {
        if (item.getItem() instanceof IDemonWill will) return will.getWill(will.getType(item), item) > 0;
        if (item.getItem() instanceof IDemonWillGem gem) {
            for (var type : EnumDemonWillType.values()) {
                if (gem.getWill(type, item) > 0) return true;
            }
        }
        return false;
    }

    private static int orbTier(ServerPlayer player) {
        var data = player.server.overworld().getDataStorage().get(BMWorldSavedData::load, BMWorldSavedData.ID);
        if (data == null) return 0;
        var network = ((SoulNetworksAccess) data).auram$existingNetworks().get(player.getUUID());
        return network == null ? 0 : network.getOrbTier();
    }

    static boolean has(ServerPlayer player, String milestone) {
        return data(player).getBoolean(milestone);
    }

    private static void mark(ServerPlayer player, String milestone) {
        var persistent = player.getPersistentData();
        var persisted = persistent.getCompound(Player.PERSISTED_NBT_TAG);
        var data = persisted.getCompound(DATA);
        if (data.getBoolean(milestone)) return;
        data.putBoolean(milestone, true);
        persisted.put(DATA, data);
        persistent.put(Player.PERSISTED_NBT_TAG, persisted);
    }

    private static CompoundTag data(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG).getCompound(DATA);
    }

    private static final class Enrollment {
        private boolean processed;
    }
}
