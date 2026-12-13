package art.arcane.auram.command;

import cpw.mods.modlauncher.api.INameMappingService;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

public enum IncendiumTypeHint implements EntityTypeTest<Entity, Entity> {
    MOBS_NO_PLAYER("mobs_no_player"), MOBS("mobs"), OTHER("other");

    // Keep custom alive/health/type implementations in the broad path. Their values or side effects can change.
    private static final ClassValue<Boolean> STABLE_TYPE_AND_ALIVE = new ClassValue<>() {
        private final String type = ObfuscationReflectionHelper.remapName(INameMappingService.Domain.METHOD, "m_6095_");
        private final String alive = ObfuscationReflectionHelper.remapName(INameMappingService.Domain.METHOD, "m_6084_");
        private final String health = ObfuscationReflectionHelper.remapName(INameMappingService.Domain.METHOD, "m_21223_");

        @Override
        protected Boolean computeValue(Class<?> kind) {
            try {
                if (kind.getMethod(type).getDeclaringClass() != Entity.class) return false;
                Class<?> aliveOwner = kind.getMethod(alive).getDeclaringClass();
                return aliveOwner == Entity.class || (aliveOwner == LivingEntity.class
                        && kind.getMethod(health).getDeclaringClass() == LivingEntity.class);
            } catch (NoSuchMethodException | SecurityException | LinkageError unavailable) {
                return false;
            }
        }
    };

    private static volatile Object tagGeneration = new Object();
    private final TagKey<EntityType<?>> tag;

    IncendiumTypeHint(String path) {
        tag = TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("incendium", path));
    }

    public static IncendiumTypeHint forTag(TagKey<EntityType<?>> tag) {
        if (tag == MOBS_NO_PLAYER.tag) return MOBS_NO_PLAYER;
        if (tag == MOBS.tag) return MOBS;
        return tag == OTHER.tag ? OTHER : null;
    }

    public static void tagsUpdated() {
        tagGeneration = new Object();
    }

    public static Object generation() {
        return tagGeneration;
    }

    public boolean includes(Entity entity) {
        return !STABLE_TYPE_AND_ALIVE.get(entity.getClass()) || entity.getType().is(tag);
    }

    // Lookups without a tag index retain the selector's original broad type test.
    @Override public Entity tryCast(Entity entity) {
        return entity;
    }

    @Override public Class<? extends Entity> getBaseClass() {
        return Entity.class;
    }

    public interface Parser {
        void auram$leadingTypeTag(TagKey<EntityType<?>> tag);
    }

    public interface Selector {
        void auram$typeHint(IncendiumTypeHint hint);
    }
}
