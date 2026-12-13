package art.arcane.auram.mixin.holdmyitems;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import mrtjp.projectred.integration.item.BaseGatePartItem;
import mrtjp.projectred.transmission.item.FaceWirePartItem;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemInHandRenderer.class)
abstract class ProjectRedGripMixin {
    @WrapMethod(method = "renderItem", require = 1)
    private void auram$holdFlatPart(LivingEntity entity, ItemStack stack, ItemDisplayContext context, boolean leftHand,
                                   PoseStack poses, MultiBufferSource buffers, int light, Operation<Void> original) {
        if (!context.firstPerson() || !auram$isFlatPart(stack.getItem())) {
            original.call(entity, stack, context, leftHand, poses, buffers, light);
            return;
        }

        int side = context == ItemDisplayContext.FIRST_PERSON_LEFT_HAND ? -1 : 1;
        poses.pushPose();
        try {
            poses.translate(-0.025F * side, 0.34F, -0.025F);
            poses.mulPose(Axis.XP.rotationDegrees(-10));
            poses.mulPose(Axis.ZP.rotationDegrees(18 * side));
            original.call(entity, stack, context, leftHand, poses, buffers, light);
        } finally {
            poses.popPose();
        }
    }

    @Unique
    private static boolean auram$isFlatPart(Item item) {
        ModList mods = ModList.get();
        return (mods.isLoaded("projectred_transmission") && item instanceof FaceWirePartItem)
                || (mods.isLoaded("projectred_integration") && item instanceof BaseGatePartItem);
    }
}
