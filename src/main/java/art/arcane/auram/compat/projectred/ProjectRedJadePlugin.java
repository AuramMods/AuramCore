package art.arcane.auram.compat.projectred;

import art.arcane.auram.compat.multipart.MultipartTargeting;
import codechicken.multipart.api.part.MultiPart;
import codechicken.multipart.block.BlockMultipart;
import codechicken.multipart.block.TileMultipart;
import codechicken.multipart.init.CBMultipartModContent;
import codechicken.multipart.util.PartRayTraceResult;
import mrtjp.projectred.transmission.part.FramedRedwirePart;
import mrtjp.projectred.transmission.part.IBundledCablePart;
import mrtjp.projectred.transmission.part.RedwirePart;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.fml.ModList;
import org.jetbrains.annotations.Nullable;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.BoxStyle;

/** Jade names, icons and signal levels for the Project Red wire under the crosshair. */
@WailaPlugin
public final class ProjectRedJadePlugin implements IWailaPlugin {
    @Override
    public void register(IWailaCommonRegistration registration) {
        if (wiresLoaded()) registerServer(registration);
    }

    private static void registerServer(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(WireSignalProvider.INSTANCE, TileMultipart.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        if (ModList.get().isLoaded("cb_multipart")) usePartStacks(registration);
        if (wiresLoaded()) registerTooltip(registration);
    }

    // The targeted part's clone stack supplies the name and icon instead of block.cb_multipart.multipart.
    private static void usePartStacks(IWailaClientRegistration registration) {
        registration.usePickedResult(CBMultipartModContent.MULTIPART_BLOCK.get());
    }

    private static void registerTooltip(IWailaClientRegistration registration) {
        registration.registerBlockComponent(WireSignalProvider.INSTANCE, BlockMultipart.class);
    }

    private static boolean wiresLoaded() {
        return ModList.get().isLoaded("cb_multipart") && ModList.get().isLoaded("projectred_transmission");
    }

    enum WireSignalProvider implements IServerDataProvider<BlockAccessor>, IBlockComponentProvider {
        INSTANCE;

        private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("auram", "projectred_wire_signal");
        static final String PART = "auram:pr_part";
        static final String SIGNAL = "auram:pr_wire_signal";
        static final String BUNDLED = "auram:pr_bundled_signal";
        private static final int LABEL = 0xFFFFFFFF;

        @Override
        public ResourceLocation getUid() {
            return ID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            if (accessor.getBlockEntity() instanceof TileMultipart tile) {
                write(data, tile, targetedPart(tile, accessor));
            }
        }

        /** Project Red keeps bundled channels server-side only, so every reading comes from here. */
        static void write(CompoundTag data, TileMultipart tile, @Nullable MultiPart part) {
            if (part instanceof RedwirePart wire) {
                data.putInt(SIGNAL, wire.getSignal() & 255);
            } else if (part instanceof FramedRedwirePart wire) {
                data.putInt(SIGNAL, wire.getSignal() & 255);
            } else if (part instanceof IBundledCablePart cable) {
                byte[] signal = cable.getBundledSignal();
                data.putByteArray(BUNDLED, signal == null ? new byte[16] : signal.clone());
            } else {
                return;
            }
            data.putInt(PART, tile.getPartList().indexOf(part));
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag data = accessor.getServerData();
            if (!data.contains(PART) || !(accessor.getBlockEntity() instanceof TileMultipart tile)) return;
            // Data from before the crosshair moved to another part of this block.
            MultiPart part = targetedPart(tile, accessor);
            if (part == null || tile.getPartList().indexOf(part) != data.getInt(PART)) return;
            var helper = tooltip.getElementHelper();
            if (data.contains(SIGNAL)) {
                int signal = data.getInt(SIGNAL);
                Component label = Component.translatable("auram.jade.redwire_power", redstoneLevel(signal), signal);
                tooltip.add(helper.progress(signal / 255.0F, label, helper.progressStyle().color(0xFFC82828, 0xFF7A1414).textColor(LABEL),
                        BoxStyle.DEFAULT, true));
                return;
            }
            byte[] channels = data.getByteArray(BUNDLED);
            boolean active = false;
            for (int i = 0; i < channels.length && i < 16; i++) {
                int signal = channels[i] & 255;
                if (signal == 0) continue;
                active = true;
                DyeColor dye = DyeColor.byId(i);
                Component label = Component.translatable("auram.jade.bundled_channel",
                        Component.translatable("color.minecraft." + dye.getName()), redstoneLevel(signal), signal);
                tooltip.add(helper.progress(signal / 255.0F, label, helper.progressStyle().color(barColor(dye)).textColor(LABEL),
                        BoxStyle.DEFAULT, true));
            }
            if (!active) tooltip.add(Component.translatable("auram.jade.bundled_idle").withStyle(ChatFormatting.GRAY));
        }

        @Nullable
        private static MultiPart targetedPart(TileMultipart tile, BlockAccessor accessor) {
            PartRayTraceResult hit = MultipartTargeting.fromTarget(tile, accessor.getPosition(), accessor.getHitResult(),
                    accessor.getPlayer());
            if (hit == null) hit = BlockMultipart.retracePart(accessor.getLevel(), accessor.getPosition(), accessor.getPlayer());
            return hit == null ? null : hit.part;
        }

        /** Project Red's conversion from its 0-255 wire signal to vanilla redstone strength. */
        static int redstoneLevel(int signal) {
            return (signal + 16) / 17;
        }

        /**
         * The label is always white so it reads over both the fill and the empty track. Bright dyes are darkened
         * under it, and black is lifted so it doesn't vanish against Jade's dark box.
         */
        private static int barColor(DyeColor dye) {
            int rgb = dye.getTextColor();
            int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
            if (Math.max(r, Math.max(g, b)) < 64) return 0xFF505050;
            if (0.2126 * r + 0.7152 * g + 0.0722 * b > 0.5 * 255) {
                r = r * 3 / 5;
                g = g * 3 / 5;
                b = b * 3 / 5;
            }
            return 0xFF000000 | r << 16 | g << 8 | b;
        }
    }
}
