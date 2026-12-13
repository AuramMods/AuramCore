package art.arcane.auram.client.horizon;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import fr.clixmods.livinghorizon.render.impostor.ImpostorKey;
import it.unimi.dsi.fastutil.HashCommon;
import java.util.concurrent.atomic.AtomicReferenceArray;

public final class OctahedralVariants {
    private record Entry(ImpostorKey base, int grid, boolean shader, boolean normals, ImpostorKey derived,
                         ImpostorKey.Octahedral registration) {}

    private final AtomicReferenceArray<Entry> slots = new AtomicReferenceArray<>(32);

    public ImpostorKey resolve(ImpostorKey base, int grid, boolean shader, boolean normals, Operation<ImpostorKey> register) {
        int hash = (31 * base.hashCode() + grid) * 4 + (shader ? 2 : 0) + (normals ? 1 : 0);
        int slot = HashCommon.mix(hash) & (slots.length() - 1);
        Entry cached = slots.get(slot);
        if (cached != null && cached.grid == grid && cached.shader == shader && cached.normals == normals
                && base.equals(cached.base) && ImpostorKey.octahedral(cached.derived) == cached.registration) {
            return cached.derived;
        }
        ImpostorKey derived = register.call(base, grid, shader, normals);
        var registration = ImpostorKey.octahedral(derived);
        if (registration != null) {
            slots.set(slot, new Entry(base, grid, shader, normals, derived, registration));
        }
        return derived;
    }

    public void forget(ImpostorKey key) {
        for (int i = 0; i < slots.length(); i++) {
            Entry cached = slots.get(i);
            if (cached != null && cached.derived.equals(key)) slots.compareAndSet(i, cached, null);
        }
    }

    public void clear() {
        for (int i = 0; i < slots.length(); i++) slots.set(i, null);
    }
}
