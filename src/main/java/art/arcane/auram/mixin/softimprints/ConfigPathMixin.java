package art.arcane.auram.mixin.softimprints;

import com.nine.softimprints.config.ConfigValue;
import com.nine.softimprints.config.option.ConfigSection;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ConfigValue.class, remap = false)
public abstract class ConfigPathMixin {
    @Shadow @Final private ConfigSection section;
    @Shadow @Final public String key;
    @Unique private String auram$path;

    @Inject(method = "<init>(Lcom/electronwill/nightconfig/core/file/CommentedFileConfig;Ljava/lang/String;"
            + "Ljava/lang/Object;Lcom/nine/softimprints/config/option/ConfigRange;"
            + "Lcom/nine/softimprints/config/option/ConfigSection;Lcom/nine/softimprints/config/option/ConfigSide;"
            + "Lcom/nine/softimprints/config/LoaderTarget;ZLjava/lang/Class;Ljava/lang/Class;)V", at = @At("RETURN"))
    private void auram$storePath(CallbackInfo ci) {
        String prefix = section.getFullKey();
        auram$path = prefix.isBlank() ? key : prefix + "." + key;
    }

    /**
     * @author cyberpwn
     * @reason The section and key are fixed when the option is constructed.
     */
    @Overwrite
    public String path() {
        return auram$path;
    }
}
