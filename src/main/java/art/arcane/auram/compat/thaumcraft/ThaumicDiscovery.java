package art.arcane.auram.compat.thaumcraft;

import art.arcane.adapt.api.AdaptApi;
import art.arcane.adapt.api.event.DiscoveryEvent;
import art.arcane.adapt.api.player.DiscoveryKind;
import art.arcane.adapt.api.player.DiscoverySubject;
import art.arcane.adapt.content.skill.SkillDiscovery;
import art.arcane.adapt.mod.platform.ModRefs;
import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.adapt.platform.event.Handle;
import art.arcane.adapt.platform.value.Id;
import art.arcane.auram.compat.adapt.AuramAdapt;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanKeys;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanTarget;
import com.leclowndu93150.thaumaturge.api.research.scan.ScanningManager;
import com.leclowndu93150.thaumaturge.api.research.scan.ScannedEntityType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import java.util.concurrent.TimeUnit;

public final class ThaumicDiscovery {
    private static final Id DISCOVERY_SKILL = Id.of("adapt", "discovery");
    private static final long CATCH_UP_INTERVAL = TimeUnit.MINUTES.toNanos(1);
    private static final Map<ServerPlayer, Observation> OBSERVATIONS = new WeakHashMap<>();
    private static final List<DiscoveryKind> HISTORICAL_KINDS =
            List.of(DiscoveryKind.BLOCK, DiscoveryKind.ITEM, DiscoveryKind.MOB);

    @Handle
    public void discovered(DiscoveryEvent event) {
        if (!(event.player() instanceof ModPlayerRef ref) || event.subject() == null) return;
        ServerPlayer player = ref.handle();
        if (!player.server.isSameThread() || !enabled(player)) return;
        if (event.subject() instanceof DiscoverySubject.Item item) {
            inspect(player, ScanTarget.stack(ModRefs.item(item.stack()).copy()));
        } else if (event.subject() instanceof DiscoverySubject.Mob mob) {
            var entity = ModRefs.entity(mob.entity());
            if (entity != player && entity.level() == player.level() && entity.isAlive()
                    && player.distanceToSqr(entity) <= 25.0 && player.hasLineOfSight(entity)) {
                inspect(player, ScanTarget.entity(entity));
            }
        } else if (event.subject() instanceof DiscoverySubject.Block block
                && ModRefs.world(block.location().world()) == player.level()) {
            var pos = new BlockPos(block.location().blockX(), block.location().blockY(), block.location().blockZ());
            var target = player.pick(5.0, 1.0F, false);
            if (target instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                    && hit.getBlockPos().equals(pos) && player.serverLevel().hasChunkAt(pos)) {
                inspect(player, ScanTarget.block(pos));
            }
        }
    }

    static void openedChest(PlayerContainerEvent.Open event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getContainer() instanceof ChestMenu chest)
                || !chest.stillValid(player) || !enabled(player)) return;
        SkillDiscovery discovery = discovery();
        if (discovery == null) return;
        var ref = ModRefs.player(player);
        var presented = new ArrayList<ItemStack>();
        for (var slot : chest.slots) {
            ItemStack stack = slot.getItem();
            if (slot.container == player.getInventory() || !slot.isActive() || stack.isEmpty()
                    || presented.stream().anyMatch(prior -> ItemStack.isSameItemSameTags(prior, stack))) continue;
            presented.add(stack.copy());
            discovery.seeItem(ref, ModRefs.item(stack));
        }
        ScanningManager.scanSilently(player, ScanningManager.unscanned(player,
                presented.stream().map(ScanTarget::stack).toList()));
    }

    static void tick(ServerPlayer player) {
        if (!enabled(player)) {
            OBSERVATIONS.remove(player);
            return;
        }
        SkillDiscovery discovery = discovery();
        if (discovery == null) return;
        var state = OBSERVATIONS.computeIfAbsent(player, key -> new Observation());
        var looked = ThaumcraftTargeting.lookedAtEntity(player, 5.0);
        var level = player.serverLevel();
        if (looked instanceof LivingEntity living && living.isAlive()) {
            if (!Objects.equals(state.target, living.getUUID())) {
                state.target = living.getUUID();
                discovery.seeEntity(ModRefs.player(player), ModRefs.entity(living));
                inspect(player, ScanTarget.entity(living));
            }
        } else {
            var hit = player.pick(5.0, 1.0F, false);
            if (hit instanceof BlockHitResult block && hit.getType() == HitResult.Type.BLOCK
                    && level.hasChunkAt(block.getBlockPos())) {
                var pos = block.getBlockPos();
                var key = new BlockObservation(level.dimension().location(), pos.immutable(), level.getBlockState(pos));
                if (!key.equals(state.target)) {
                    state.target = key;
                    var blockRef = ModRefs.block(level, pos);
                    discovery.seeBlock(ModRefs.player(player), blockRef.state(), blockRef.location());
                    inspect(player, ScanTarget.block(pos));
                }
            } else {
                state.target = null;
            }
        }
        long time = System.nanoTime();
        if (state.nextCatchup == 0) {
            state.nextCatchup = time + CATCH_UP_INTERVAL;
        } else if (time - state.nextCatchup >= 0) {
            state.nextCatchup = time + CATCH_UP_INTERVAL;
            state.cursor = catchUp(player, state.cursor);
        }
    }

    private static SkillDiscovery discovery() {
        var skill = AdaptApi.content().skill(DISCOVERY_SKILL).orElse(null);
        return skill instanceof SkillDiscovery found && found.isEnabled() ? found : null;
    }

    private static boolean enabled(ServerPlayer player) {
        return !player.isSpectator() && ThaumcraftAdaptations.rank(player, ThaumcraftAdaptations.Ability.SENSE) >= 2;
    }

    private static void inspect(ServerPlayer player, ScanTarget target) {
        if (ScanningManager.isStillScannable(player, target)) ScanningManager.scanSilently(player, List.of(target));
    }

    private static int catchUp(ServerPlayer player, int cursor) {
        var profile = AuramAdapt.profile(player);
        if (profile == null) return 0;
        var unique = new LinkedHashMap<ResourceLocation, ScanTarget>();
        for (var kind : HISTORICAL_KINDS) {
            for (String key : profile.discoveries(kind)) {
                var target = historical(kind, key);
                if (target == null) continue;
                var item = ScanningManager.stackOf(player, target);
                ResourceLocation identity = target instanceof ScannedEntityType mob ? ScanKeys.entity(mob.type())
                        : item.isEmpty() ? null : ScanKeys.item(item.getItem());
                if (identity != null) unique.putIfAbsent(identity, target);
            }
        }
        var eligible = ScanningManager.unscanned(player, unique.values());
        int size = eligible.size();
        if (size == 0) return 0;
        int count = (int) ((size * 3L + 9L) / 10L);
        int start = Math.floorMod(cursor, size);
        var batch = new ArrayList<ScanTarget>(count);
        for (int i = 0; i < count; i++) batch.add(eligible.get((start + i) % size));
        ScanningManager.scanSilently(player, batch);
        return start + count;
    }

    private static ScanTarget historical(DiscoveryKind kind, String key) {
        int properties = key.indexOf('[');
        if (kind == DiscoveryKind.BLOCK && properties >= 0) key = key.substring(0, properties);
        var id = ResourceLocation.tryParse(key.toLowerCase(Locale.ROOT));
        if (id == null) return null;
        return switch (kind) {
            case BLOCK -> BuiltInRegistries.BLOCK.getOptional(id).map(ScanTarget::blockType).orElse(null);
            case ITEM -> BuiltInRegistries.ITEM.getOptional(id).map(item -> ScanTarget.stack(new ItemStack(item))).orElse(null);
            case MOB -> BuiltInRegistries.ENTITY_TYPE.getOptional(id).map(ScanTarget::entityType).orElse(null);
            default -> null;
        };
    }

    private record BlockObservation(ResourceLocation dimension, BlockPos pos, BlockState state) {}

    private static final class Observation {
        private Object target;
        private long nextCatchup;
        private int cursor;
    }
}
