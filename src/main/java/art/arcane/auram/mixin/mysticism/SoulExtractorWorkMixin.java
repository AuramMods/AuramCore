package art.arcane.auram.mixin.mysticism;

import art.arcane.auram.compat.mysticism.MysticismMachines;
import com.blakebr0.cucumber.inventory.BaseItemStackHandler;
import com.blakebr0.mysticalagriculture.api.util.MobSoulUtils;
import com.blakebr0.mysticalagriculture.item.SoulJarItem;
import com.blakebr0.mysticalagriculture.tileentity.SoulExtractorTileEntity;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = SoulExtractorTileEntity.class, remap = false)
abstract class SoulExtractorWorkMixin {
    @Unique
    private static final String AURAM_PAID_JAR = "auram:MysticismPaidJar";

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lcom/blakebr0/cucumber/inventory/BaseItemStackHandler;setStackInSlot(ILnet/minecraft/world/item/ItemStack;)V"), require = 1)
    private static void auram$rememberPaidJar(BaseItemStackHandler inventory, int slot, ItemStack result, Operation<Void> original,
                                             Level level, BlockPos pos, BlockState state, SoulExtractorTileEntity tile) {
        double souls = slot == 2 ? MobSoulUtils.getSouls(inventory.getStackInSlot(2)) : 0;
        original.call(inventory, slot, result);
        var after = inventory.getStackInSlot(slot);
        if (slot == 2 && after.getItem() instanceof SoulJarItem && MobSoulUtils.getSouls(after) > souls) {
            MysticismMachines.noteExtracted(tile, after);
        }
    }

    @Inject(method = {"load", "m_142466_"}, at = @At("RETURN"), require = 1)
    private void auram$loadPaidJar(CompoundTag tag, CallbackInfo ci) {
        var tile = (SoulExtractorTileEntity) (Object) this;
        var jar = tile.getInventory().getStackInSlot(2);
        if (tag.getBoolean(AURAM_PAID_JAR) && jar.getItem() instanceof SoulJarItem) {
            MysticismMachines.noteExtracted(tile, jar);
        }
    }

    @Inject(method = {"saveAdditional", "m_183515_"}, at = @At("RETURN"), require = 1)
    private void auram$savePaidJar(CompoundTag tag, CallbackInfo ci) {
        if (MysticismMachines.isPaidJar((SoulExtractorTileEntity) (Object) this)) {
            tag.putBoolean(AURAM_PAID_JAR, true);
        }
    }
}
