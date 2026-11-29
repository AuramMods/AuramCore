package art.arcane.auram.item;

import com.simibubi.create.infrastructure.gui.CreateMainMenuScreen;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.ModList;

public final class CreateInspirationBook extends Item {
    private static final String CREATE = "create";

    public CreateInspirationBook() {
        super(new Properties().stacksTo(1));
    }

    @Override
    public String getCreatorModId(ItemStack stack) {
        // Akashic Tome uses the creator mod ID as the slot key when attaching a book.
        return CREATE;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack book = player.getItemInHand(hand);
        if (!ModList.get().isLoaded(CREATE)) return InteractionResultHolder.pass(book);
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> Client::open);
        }
        return InteractionResultHolder.sidedSuccess(book, level.isClientSide);
    }

    private static final class Client {
        private static void open() {
            ScreenOpener.open(null, new CreateMainMenuScreen(null));
        }
    }
}
