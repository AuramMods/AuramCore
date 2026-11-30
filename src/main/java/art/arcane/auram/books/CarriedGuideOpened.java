package art.arcane.auram.books;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Server-side discovery from the exact book resolved by the Books menu. */
public final class CarriedGuideOpened extends Event {
    private final ServerPlayer player;
    private final ItemStack guide;

    CarriedGuideOpened(ServerPlayer player, ItemStack guide) {
        this.player = player;
        this.guide = guide;
    }

    public static void listen(Predicate<ItemStack> matches, Consumer<ServerPlayer> discover) {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, CarriedGuideOpened.class, event -> {
            if (matches.test(event.guide)) discover.accept(event.player);
        });
    }

    static void post(ServerPlayer player, ItemStack guide) {
        if (!player.isCreative()) MinecraftForge.EVENT_BUS.post(new CarriedGuideOpened(player, guide));
    }
}
