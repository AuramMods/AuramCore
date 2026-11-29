package art.arcane.auram.books;

import net.minecraft.world.entity.player.Player;
import net.minecraftforge.items.IItemHandlerModifiable;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.function.BiConsumer;

final class CuriosBooks {
    private CuriosBooks() {}

    static IItemHandlerModifiable slots(Player player, String id) {
        boolean cosmetic = id.startsWith("cosmetic/");
        String slot = cosmetic ? id.substring("cosmetic/".length()) : id;
        return CuriosApi.getCuriosInventory(player).resolve().flatMap(handler -> handler.getStacksHandler(slot))
                .map(handler -> cosmetic ? handler.getCosmeticStacks() : handler.getStacks()).orElse(null);
    }

    static void visit(Player player, BiConsumer<String, IItemHandlerModifiable> consumer) {
        CuriosApi.getCuriosInventory(player).ifPresent(inventory -> inventory.getCurios().forEach((id, handler) -> {
            consumer.accept(id, handler.getStacks());
            consumer.accept("cosmetic/" + id, handler.getCosmeticStacks());
        }));
    }
}
