package com.nethitreg.mod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.util.EnumParticleTypes;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.lwjgl.input.Keyboard;
import java.lang.reflect.Field;
@Mod(modid = "nethitreg", name = "NetHitReg", version = "1.2.0", clientSideOnly = true)
public class NetHitRegMod {
public static final KeyBinding OPEN_MENU_KEY = new KeyBinding("Toggle NetHitReg Menu", Keyboard.KEY_P, "NetHitReg");
private static Field leftClickCounterField;
@Mod.EventHandler
public void init(FMLInitializationEvent event) {
ModConfig.load();
ClientRegistry.registerKeyBinding(OPEN_MENU_KEY);
try {
leftClickCounterField = Minecraft.class.getDeclaredField("field_71429_W");
leftClickCounterField.setAccessible(true);
} catch (NoSuchFieldException e) {
try {
leftClickCounterField = Minecraft.class.getDeclaredField("leftClickCounter");
leftClickCounterField.setAccessible(true);
} catch (Exception ignored) {}
}
MinecraftForge.EVENT_BUS.register(this);
MinecraftForge.EVENT_BUS.register(new RenderOverlay());
}
@SubscribeEvent
public void onClientTick(TickEvent.ClientTickEvent event) {
if (event.phase != TickEvent.Phase.START) return;
Minecraft mc = Minecraft.getMinecraft();
if (mc.thePlayer == null || mc.theWorld == null) return;
if (ModConfig.state.hitDelayFix && leftClickCounterField != null) {
try {
if (leftClickCounterField.getInt(mc) > 0) {
leftClickCounterField.setInt(mc, 0);
}
} catch (IllegalAccessException ignored) {}
}
}
@SubscribeEvent
public void onAttackEntity(AttackEntityEvent event) {
if (!ModConfig.state.critParticles) return;
Minecraft mc = Minecraft.getMinecraft();
if (event.entityPlayer == mc.thePlayer && event.target != null) {
mc.effectRenderer.emitParticleAtEntity(event.target, EnumParticleTypes.CRIT);
}
}
@SubscribeEvent
public void onKeyInput(InputEvent.KeyInputEvent event) {
if (!Keyboard.getEventKeyState()) return;
if (Keyboard.getEventKey() == OPEN_MENU_KEY.getKeyCode()) {
Minecraft mc = Minecraft.getMinecraft();
if (mc.currentScreen == null) {
mc.displayGuiScreen(new GuiUnifiedMenu(null));
}
}
}
@SubscribeEvent
public void onGuiInit(GuiScreenEvent.InitGuiEvent.Post event) {
if (event.gui instanceof GuiMultiplayer) {
event.buttonList.add(new GuiButton(9090, event.gui.width - 88, 6, 82, 20, "§bNetHitReg"));
}
}
@SubscribeEvent
public void onGuiAction(GuiScreenEvent.ActionPerformedEvent.Post event) {
if (event.gui instanceof GuiMultiplayer && event.button.id == 9090) {
Minecraft.getMinecraft().displayGuiScreen(new GuiUnifiedMenu(event.gui));
}
}
}