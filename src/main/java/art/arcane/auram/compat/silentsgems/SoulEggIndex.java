package art.arcane.auram.compat.silentsgems;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import java.util.IdentityHashMap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraftforge.event.server.ServerStartingEvent;

public final class SoulEggIndex {
    private static final ThreadLocal<IdentityHashMap<EntityType<?>, SpawnEggItem>> ACTIVE = new ThreadLocal<>();

    public static void buildSouls(ServerStartingEvent event, Operation<Void> build) {
        var eggs = new IdentityHashMap<EntityType<?>, SpawnEggItem>();
        for (SpawnEggItem egg : SpawnEggItem.eggs()) {
            eggs.putIfAbsent(egg.getType(null), egg);
        }
        var previous = ACTIVE.get();
        ACTIVE.set(eggs);
        try {
            build.call(event);
        } finally {
            if (previous == null) ACTIVE.remove();
            else ACTIVE.set(previous);
        }
    }

    public static SpawnEggItem lookup(EntityType<?> type, Operation<SpawnEggItem> original) {
        var eggs = ACTIVE.get();
        return eggs == null ? original.call(type) : eggs.get(type);
    }

    private SoulEggIndex() {}
}
