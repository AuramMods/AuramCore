package art.arcane.auram.mixin.imperium;

import art.arcane.auram.origin.AristocratProgress;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import java.util.Collection;
import java.util.Map;

@Pseudo
@Mixin(targets = "art.arcane.imperium.network.RohFundingEngine", remap = false)
abstract class AristocratRohSupplyMixin {
    @WrapOperation(method = "creditIntake(Lart/arcane/imperium/network/RohFundingEngine$IntakeGroup;DLart/arcane/imperium/customization/ResourceType;)V",
            at = @At(value = "INVOKE", target =
                    "Lart/arcane/imperium/network/RohEndpoint;creditInput(DLjava/util/Map;Ljava/util/Collection;)D"))
    private double auram$recordPoweredCore(@Coerce Object endpoint, double roh, Map<String, Double> filled,
                                         Collection<String> requests, Operation<Double> credit,
                                         @Coerce Object group, double units, @Coerce Object resource) {
        double credited = credit.call(endpoint, roh, filled, requests);
        if (!(credited > 0) || !(endpoint instanceof AristocratPortableOwnerAccess portable)
                || !(resource instanceof Enum<?> source)) return credited;
        var owner = portable.auram$owner();
        if (owner == null) return credited;
        switch (source.name()) {
            case "VIS", "STARLIGHT" -> AristocratProgress.prove(owner, "AmbientRoh");
            case "FE" -> {
                if (!requests.isEmpty()) AristocratProgress.prove(owner, "PoweredRoh");
            }
        }
        return credited;
    }
}
