package art.arcane.auram.compat.thaumcraft;

import art.arcane.auram.compat.quests.PersonalQuestReward;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.research.pool.AspectPoolAccess;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftblibrary.icon.ItemIcon;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import dev.ftb.mods.ftbquests.quest.reward.RewardTypes;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

public final class ThaumcraftAspectReward extends Reward implements PersonalQuestReward {
    private static final String CLAIMS = "auram.thaumcraft.aspect_rewards";
    private static RewardType type;
    private String aspect = "thaumaturge:ordo";
    private int amount = 1;

    private ThaumcraftAspectReward(long id, Quest quest) {
        super(id, quest);
    }

    public static void register() {
        type = RewardTypes.register(ResourceLocation.fromNamespaceAndPath("auram", "thaumcraft_aspect"),
                ThaumcraftAspectReward::new, () -> ItemIcon.getItemIcon(Items.AMETHYST_SHARD));
    }

    @Override
    public RewardType getType() {
        return type;
    }

    @Override
    public void writeData(CompoundTag tag) {
        super.writeData(tag);
        tag.putString("aspect", aspect);
        tag.putInt("amount", amount);
    }

    @Override
    public void readData(CompoundTag tag) {
        super.readData(tag);
        aspect = tag.getString("aspect");
        amount = tag.getInt("amount");
    }

    @Override
    public void writeNetData(FriendlyByteBuf buf) {
        super.writeNetData(buf);
        buf.writeUtf(aspect);
        buf.writeVarInt(amount);
    }

    @Override
    public void readNetData(FriendlyByteBuf buf) {
        super.readNetData(buf);
        aspect = buf.readUtf();
        amount = buf.readVarInt();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.getValues().removeIf(value -> "team".equals(value.id));
        config.addString("aspect", aspect, value -> aspect = value, "thaumaturge:ordo")
                .setNameKey("auram.quest.thaumcraft.aspect");
        config.addInt("amount", amount, value -> amount = value, 1, 1, Integer.MAX_VALUE)
                .setNameKey("auram.quest.adapt.amount");
    }

    @Override
    public Component getAltTitle() {
        ResourceLocation id = ResourceLocation.tryParse(aspect);
        var name = id == null ? Component.literal(aspect)
                : Component.translatable("aspect." + id.getNamespace() + "." + id.getPath());
        return Component.translatable("auram.quest.thaumcraft.aspect_points", amount, name);
    }

    @Override
    public boolean canClaim(ServerPlayer player, boolean notify) {
        if (player instanceof FakePlayer) return false;
        if (claimed(player)) return true;
        return eligibleAspect(player, notify) != null;
    }

    @Override
    public void claim(ServerPlayer player, boolean notify) {
        if (player instanceof FakePlayer || claimed(player)) return;
        var resolved = eligibleAspect(player, notify);
        if (resolved == null) return;

        AspectPoolAccess.refund(player, resolved, amount);
        var persistentData = player.getPersistentData();
        var saved = persistentData.getCompound(Player.PERSISTED_NBT_TAG);
        var claims = saved.getCompound(CLAIMS);
        claims.putBoolean(getCodeString(), true);
        saved.put(CLAIMS, claims);
        persistentData.put(Player.PERSISTED_NBT_TAG, saved);
        if (notify) player.sendSystemMessage(getAltTitle());
    }

    @Override
    public boolean automatedClaimPre(BlockEntity block, List<ItemStack> items, RandomSource random,
                                     UUID owner, ServerPlayer player) {
        return false;
    }

    private boolean claimed(ServerPlayer player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG)
                .getCompound(CLAIMS).getBoolean(getCodeString());
    }

    private Holder<IAspect> eligibleAspect(ServerPlayer player, boolean notify) {
        var id = ResourceLocation.tryParse(aspect);
        var registry = player.level().registryAccess().registryOrThrow(IAspect.REGISTRY_KEY);
        var resolved = id == null ? null : registry.getHolder(ResourceKey.create(IAspect.REGISTRY_KEY, id)).orElse(null);
        if (resolved == null || amount <= 0 || AspectPoolAccess.amount(player, resolved) > Integer.MAX_VALUE - amount) {
            if (notify) player.displayClientMessage(Component.translatable("auram.quest.thaumcraft.invalid_aspect"), true);
            return null;
        }
        if (!AspectPoolAccess.isDiscovered(player, resolved)) {
            if (notify) player.displayClientMessage(Component.translatable("auram.quest.thaumcraft.aspect_undiscovered"), true);
            return null;
        }
        return resolved;
    }
}
