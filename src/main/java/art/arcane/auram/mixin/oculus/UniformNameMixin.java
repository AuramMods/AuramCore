package art.arcane.auram.mixin.oculus;

import com.mojang.blaze3d.shaders.Uniform;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.programs.ExtendedShader")
abstract class UniformNameMixin extends ShaderInstance {
    @Unique private Map<String, String> auram$uniformNames;

    private UniformNameMixin(ResourceProvider resources, ResourceLocation id, VertexFormat format) throws IOException {
        super(resources, id, format);
    }

    /**
     * @author Auram
     * @reason Reuse prefixed names while consulting the current uniform map on every lookup.
     */
    @Override
    @Overwrite(remap = false)
    public Uniform getUniform(String name) {
        if (!RenderSystem.isOnRenderThread()) return super.getUniform("iris_" + name);

        // ShaderInstance calls this override before the ExtendedShader constructor body.
        if (auram$uniformNames == null) auram$uniformNames = new HashMap<>();
        String prefixed = auram$uniformNames.get(name);
        if (prefixed == null) {
            prefixed = "iris_" + name;
            if (auram$uniformNames.size() == 64) auram$uniformNames.clear();
            auram$uniformNames.put(name, prefixed);
        }
        return super.getUniform(prefixed);
    }
}
