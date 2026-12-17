package com.nethitreg.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

public class RenderOverlay {
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.TEXT || !ModConfig.state.debugHud) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.theWorld == null) return;

        FontRenderer fr = mc.fontRendererObj;
        int ping = -1;
if (mc.getNetHandler() != null) {
NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(mc.thePlayer.getUniqueID());
if (info != null) ping = info.getResponseTime();
}
fr.drawStringWithShadow("Ping: " + (ping >= 0 ? ping + "ms" : "N/A"), 5, 5, 0xFFFFFF);
fr.drawStringWithShadow("Route: §b" + ModConfig.getActiveNode().name, 5, 16, 0xAAAAAA);
fr.drawStringWithShadow("HitDelayFix: " + (ModConfig.state.hitDelayFix ? "§aON" : "§cOFF"), 5, 27, 0xAAAAAA);
}
}