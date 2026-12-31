package peak.reallypeak.Utils;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import yesman.epicfight.main.EpicFightSharedConstants;

public class MiscUtils {

    //dev env
    public static void LogDebugChat(String words, boolean actionBar) {
       if(!EpicFightSharedConstants.isPhysicalClient()) return;

       Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) return;
        player.displayClientMessage(Component.literal(words), actionBar);
    }


}
