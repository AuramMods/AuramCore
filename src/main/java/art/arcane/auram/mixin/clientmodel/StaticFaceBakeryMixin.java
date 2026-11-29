package art.arcane.auram.mixin.clientmodel;

import art.arcane.auram.client.model.StaticFaceCache;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.math.Transformation;
import net.minecraft.client.renderer.block.model.BlockElementRotation;
import net.minecraft.client.renderer.block.model.BlockFaceUV;
import net.minecraft.client.renderer.block.model.FaceBakery;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.Arrays;

@Mixin(FaceBakery.class)
abstract class StaticFaceBakeryMixin {
    @Shadow
    private void fillVertex(int[] vertices, int index, Vector3f position, TextureAtlasSprite sprite, BlockFaceUV uv) {
        throw new AssertionError();
    }

    @WrapMethod(method = "makeVertices")
    private int[] auram$reusePositions(BlockFaceUV uv, TextureAtlasSprite sprite, Direction face, float[] shape,
                                      Transformation transform, BlockElementRotation rotation, boolean shade,
                                      Operation<int[]> original) {
        if (!StaticFaceCache.active(transform, rotation)) {
            return original.call(uv, sprite, face, shape, transform, rotation, shade);
        }
        var key = StaticFaceCache.key(shape, face, transform, rotation);

        int[] positions = StaticFaceCache.find(key);
        if (positions == null) {
            int[] vertices = original.call(uv, sprite, face, shape, transform, rotation, shade);
            StaticFaceCache.remember(key, vertices);
            return vertices;
        }

        int[] vertices = new int[32];
        var point = new Vector3f();
        for (int i = 0; i < 4; i++) {
            point.set(Float.intBitsToFloat(positions[i * 3]), Float.intBitsToFloat(positions[i * 3 + 1]),
                    Float.intBitsToFloat(positions[i * 3 + 2]));
            fillVertex(vertices, i, point, sprite, uv);
        }
        if (StaticFaceCache.VERIFY) {
            int[] expected = original.call(uv, sprite, face, shape, transform, rotation, shade);
            if (!Arrays.equals(vertices, expected)) {
                throw new IllegalStateException("Cached static model vertices differ from Forge's bake");
            }
        }
        return vertices;
    }
}
