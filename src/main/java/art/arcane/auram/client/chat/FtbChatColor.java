package art.arcane.auram.client.chat;

import dev.ftb.mods.ftbteams.api.FTBTeamsAPI;
import net.minecraft.network.chat.Component;

public final class FtbChatColor {
    private FtbChatColor() {}

    public static Component teamName(Component name) {
        var api = FTBTeamsAPI.api();
        if (api.isClientManagerLoaded()) {
            for (var team : api.getClientManager().getTeams()) {
                if (team.getName().equals(name)) {
                    return name.copy().withStyle(style -> style.withColor(team.getColoredName().getStyle().getColor()));
                }
            }
        }
        return name;
    }
}
