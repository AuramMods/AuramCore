package art.arcane.auram.client.settings;

import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;

final class DynamicSoundSettings {
    private static final String PACKAGE = "org.orecruncher.dsurround.";
    static final int MAX_VOLUME = 400;

    private final Access access;
    private final Object library;
    private final Object player;
    private final Map<ResourceLocation, Rule> rules = new TreeMap<>();
    private final Set<Rule> changed = new HashSet<>();
    private Rule previewed;
    private SoundInstance preview;

    static final class Rule {
        final ResourceLocation id;
        final boolean registered;
        final SoundSource category;
        final Component subtitle;
        final String mod;
        final String searchText;
        private final SoundDraft<Values> draft;

        private Rule(ResourceLocation id, boolean registered, SoundSource category, Component title,
                     Component subtitle, int volume, boolean block, boolean cull, boolean startup) {
            this.id = id;
            this.registered = registered;
            this.category = category;
            this.subtitle = subtitle;
            this.mod = ModList.get().getModContainerById(id.getNamespace())
                    .map(container -> container.getModInfo().getDisplayName())
                    .orElseGet(() -> id.getNamespace().equals("minecraft") ? "Minecraft" : id.getNamespace());
            String idText = id.toString();
            this.searchText = String.join(" ", idText, idText.replaceAll("[._:/-]", " "), mod,
                    category.getName(), title.getString(), subtitle.getString());
            this.draft = new SoundDraft<>(new Values(volume, block, cull, startup));
        }

        Values values() { return draft.value(); }

        List<Component> tooltip() {
            return List.of(Component.literal(mod).withStyle(style -> style.withColor(SettingsTabs.ACCENT & 0xffffff)),
                    Component.literal(id.toString()), Component.translatable("soundCategory." + category.getName()), subtitle);
        }
    }

    record Values(int volume, boolean block, boolean cull, boolean startup) {
        Values withVolume(int volume) { return new Values(volume, block, cull, startup); }
        Values withBlock(boolean block) { return new Values(volume, block, cull, startup); }
        Values withCull(boolean cull) { return new Values(volume, block, cull, startup); }
        boolean customized() { return volume != 100 || block || cull || startup; }
    }

    DynamicSoundSettings() throws ReflectiveOperationException {
        access = Access.link();
        library = access.resolve().invoke(null, access.libraryType());
        player = access.resolve().invoke(null, access.playerType());
        var configured = new TreeMap<ResourceLocation, Object>();
        for (Object rule : (Collection<?>) access.configured().invoke(library)) {
            configured.put((ResourceLocation) access.id().get(rule), rule);
        }
        for (Object event : (Collection<?>) access.registered().invoke(library)) {
            ResourceLocation id = ((SoundEvent) event).getLocation();
            rules.put(id, readRule(id, configured.remove(id), true));
        }
        for (var entry : configured.entrySet()) rules.put(entry.getKey(), readRule(entry.getKey(), entry.getValue(), false));
    }

    private Rule readRule(ResourceLocation id, Object stored, boolean registered) throws ReflectiveOperationException {
        Object metadata = access.metadata().invoke(library, id);
        var category = (SoundSource) access.category().invoke(metadata);
        var title = (Component) access.title().invoke(metadata);
        var subtitle = (Component) access.subtitle().invoke(metadata);
        return new Rule(id, registered, category, title == null ? Component.empty() : title,
                subtitle == null ? Component.empty() : subtitle,
                stored == null ? 100 : access.volume().getInt(stored), stored != null && access.block().getBoolean(stored),
                stored != null && access.cull().getBoolean(stored), stored != null && access.startup().getBoolean(stored));
    }

    Collection<Rule> rules() { return rules.values(); }

    boolean changed() { return !changed.isEmpty(); }

    void edit(Rule rule, Values values) {
        rule.draft.set(values);
        if (rule.draft.changed()) changed.add(rule);
        else changed.remove(rule);
    }

    void discard() {
        changed.forEach(rule -> rule.draft.discard());
        changed.clear();
    }

    void save() throws ReflectiveOperationException {
        var changes = new ArrayList<>();
        for (Rule rule : rules.values()) {
            var values = rule.values();
            if (values.customized()) {
                changes.add(access.rule().newInstance(rule.id, values.volume(), values.block(), values.cull(), values.startup()));
            }
        }
        access.save().invoke(library, changes);
        changed.forEach(rule -> rule.draft.applied());
        changed.clear();
    }

    Rule previewed() { return previewed; }

    void preview(Rule rule) throws ReflectiveOperationException {
        boolean stop = previewed == rule;
        stopPreview();
        if (stop) return;
        Supplier<Float> volume = () -> rule.values().volume() / 100f;
        preview = (SoundInstance) access.createPreview().invoke(null, rule.id, rule.category, volume);
        access.play().invoke(player, preview);
        previewed = rule;
    }

    void tick() throws ReflectiveOperationException {
        if (preview != null && !(boolean) access.isPlaying().invoke(player, preview)) {
            preview = null;
            previewed = null;
        }
    }

    void stopPreview() throws ReflectiveOperationException {
        if (preview != null) access.stop().invoke(player, preview);
        preview = null;
        previewed = null;
    }

    private record Access(Method resolve, Class<?> libraryType, Class<?> playerType, Method registered, Method configured,
                          Method metadata, Method save, Constructor<?> rule, Field id, Field volume, Field block, Field cull,
                          Field startup, Method title, Method subtitle, Method category, Method createPreview, Method play,
                          Method stop, Method isPlaying) {
        static Access link() throws ReflectiveOperationException {
            var container = Class.forName(PACKAGE + "lib.di.ContainerManager");
            var library = Class.forName(PACKAGE + "config.libraries.ISoundLibrary");
            var rule = Class.forName(PACKAGE + "config.IndividualSoundConfigEntry");
            var metadata = Class.forName(PACKAGE + "sound.SoundMetadata");
            var audio = Class.forName(PACKAGE + "sound.IAudioPlayer");
            var sound = Class.forName(PACKAGE + "gui.sound.ConfigSoundInstance");
            return new Access(container.getMethod("resolve", Class.class), library, audio, library.getMethod("getRegisteredSoundEvents"),
                    library.getMethod("getIndividualSoundConfigs"), library.getMethod("getSoundMetadata", ResourceLocation.class),
                    library.getMethod("saveIndividualSoundConfigs", Collection.class),
                    rule.getConstructor(ResourceLocation.class, Integer.class, Boolean.class, Boolean.class, Boolean.class),
                    rule.getField("soundEventId"), rule.getField("volumeScale"), rule.getField("block"), rule.getField("cull"),
                    rule.getField("startup"), metadata.getMethod("getTitle"), metadata.getMethod("getSubTitle"),
                    metadata.getMethod("getCategory"), sound.getMethod("create", ResourceLocation.class, SoundSource.class, Supplier.class),
                    audio.getMethod("play", SoundInstance.class), audio.getMethod("stop", SoundInstance.class),
                    audio.getMethod("isPlaying", SoundInstance.class));
        }
    }
}
