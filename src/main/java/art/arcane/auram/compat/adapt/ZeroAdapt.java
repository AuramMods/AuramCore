package art.arcane.auram.compat.adapt;

import art.arcane.adapt.mod.platform.entity.ModPlayerRef;
import art.arcane.adapt.platform.entity.PlayerRef;
import art.arcane.auram.origin.ZeroDimension;

public final class ZeroAdapt {
    private ZeroAdapt() {}

    public static boolean suspended(PlayerRef player) {
        return player instanceof ModPlayerRef ref && ref.handle() != null && ZeroDimension.contains(ref.handle().level());
    }
}
