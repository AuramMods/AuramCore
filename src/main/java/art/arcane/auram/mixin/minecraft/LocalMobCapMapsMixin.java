package art.arcane.auram.mixin.minecraft;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Mixin(LocalMobCapCalculator.class)
abstract class LocalMobCapMapsMixin {
    @Shadow @Final @Mutable private Long2ObjectMap<List<ServerPlayer>> playersNearChunk;
    @Shadow @Final @Mutable private Map<ServerPlayer, ?> playerMobCounts;

    @WrapOperation(method = "<init>", at = @At(value = "NEW",
            target = "it/unimi/dsi/fastutil/longs/Long2ObjectOpenHashMap", remap = false), require = 1)
    private Long2ObjectOpenHashMap<?> auram$deferChunks(Operation<Long2ObjectOpenHashMap<?>> original) {
        return null;
    }

    @Redirect(method = "<init>", at = @At(value = "INVOKE",
            target = "Lcom/google/common/collect/Maps;newHashMap()Ljava/util/HashMap;", remap = false), require = 1)
    private HashMap<?, ?> auram$deferPlayerCounts() {
        return null;
    }

    @ModifyExpressionValue(method = "getPlayersNear", at = @At(value = "FIELD", target =
            "Lnet/minecraft/world/level/LocalMobCapCalculator;playersNearChunk:Lit/unimi/dsi/fastutil/longs/Long2ObjectMap;"), require = 1)
    private Long2ObjectMap<List<ServerPlayer>> auram$chunksForLookup(Long2ObjectMap<List<ServerPlayer>> current) {
        if (current == null) playersNearChunk = current = new Long2ObjectOpenHashMap<>();
        return current;
    }

    @ModifyExpressionValue(method = "addMob", at = @At(value = "FIELD", target =
            "Lnet/minecraft/world/level/LocalMobCapCalculator;playerMobCounts:Ljava/util/Map;"), require = 1)
    private Map<ServerPlayer, ?> auram$countsForWrite(Map<ServerPlayer, ?> current) {
        if (current == null) playerMobCounts = current = new HashMap<>();
        return current;
    }

    @Redirect(method = "canSpawn", at = @At(value = "INVOKE",
            target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;", remap = false), require = 1)
    private Object auram$existingCounts(Map<?, ?> counts, Object player) {
        return counts == null ? null : counts.get(player);
    }
}
