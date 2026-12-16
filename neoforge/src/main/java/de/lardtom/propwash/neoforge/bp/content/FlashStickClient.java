package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.flash.FlashComponents;
import de.lardtom.propwash.bp.content.flash.FlashStickC2S;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.content.WorkbenchLayout;
import de.lardtom.propwash.content.WorkbenchTab;
import de.lardtom.propwash.content.client.DroneWorkbenchScreen;
import de.lardtom.propwash.network.client.ClientNet;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class FlashStickClient {
    public static final int BUTTON_WIDTH = 104;
    public static final int BUTTON_HEIGHT = 16;
    private static final List<Button> BUTTONS = new ArrayList<>();
    private static boolean inside;
    private static final List<FlashStickC2S.Action> ACTIONS = List.of(FlashStickC2S.Action.SAVE, FlashStickC2S.Action.LOAD, FlashStickC2S.Action.PASTE);

    private FlashStickClient() {
    }

    public static List<Button> buttons() {
        return List.copyOf(BUTTONS);
    }

    public static boolean inside() {
        return inside;
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        if (!BuiltInRegistries.ITEM.containsKey(FlashSticks.ID)) {
            return;
        }
        Item stick = BuiltInRegistries.ITEM.get(FlashSticks.ID);
        event.register((stack, layer) -> {
            int tint = FlashSticks.tint(stack, layer);
            return tint == -1 ? -1 : 0xFF000000 | tint;
        }, stick);
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        if (event.getItemStack().has(FlashComponents.ORDER.get())) {
            FlashSticks.droneLines(event.getItemStack(), event.getToolTip()::add);
        }
    }

    @SubscribeEvent
    public static void init(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof DroneWorkbenchScreen screen) || !BuiltInRegistries.ITEM.containsKey(FlashSticks.ID)) {
            return;
        }
        BUTTONS.clear();
        int x = screen.getGuiLeft() + WorkbenchLayout.WIDTH + 4;
        int y = screen.getGuiTop() + WorkbenchLayout.PREVIEW_Y0;
        if (x + BUTTON_WIDTH > screen.width) {
            x = screen.getGuiLeft() - BUTTON_WIDTH - 4;
        }
        inside = x < 0;
        if (inside) {
            x = screen.getGuiLeft() + WorkbenchLayout.PREVIEW_X1 - BUTTON_WIDTH - 2;
            y = screen.getGuiTop() + WorkbenchLayout.PREVIEW_Y1 - ACTIONS.size() * (BUTTON_HEIGHT + 2);
        }
        for (int i = 0; i < ACTIONS.size(); i++) {
            FlashStickC2S.Action action = ACTIONS.get(i);
            String key = FlashSticks.KEY + "button." + action.name().toLowerCase(java.util.Locale.ROOT);
            Button button = Button.builder(Component.translatable(key), pressed -> press(screen, action))
                    .bounds(x, y + i * (BUTTON_HEIGHT + 2), BUTTON_WIDTH, BUTTON_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable(key + ".hint")))
                    .build();
            BUTTONS.add(button);
            event.addListener(button);
        }
        refresh(screen);
    }

    @SubscribeEvent
    public static void render(ScreenEvent.Render.Pre event) {
        if (event.getScreen() instanceof DroneWorkbenchScreen screen) {
            refresh(screen);
        }
    }

    private static void refresh(DroneWorkbenchScreen screen) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack stick = minecraft.player == null ? ItemStack.EMPTY : minecraft.player.getOffhandItem();
        boolean build = screen.getMenu().tab() == WorkbenchTab.BUILD;
        boolean holding = FlashSticks.isStick(stick);
        boolean written = FlashSticks.setup(stick).isPresent();
        boolean drone = !screen.getMenu().resultPreview().isEmpty();
        for (int i = 0; i < BUTTONS.size(); i++) {
            Button button = BUTTONS.get(i);
            button.active = holding && switch (ACTIONS.get(i)) {
                case SAVE -> drone;
                case LOAD -> drone && written;
                case PASTE -> written;
            };
            button.visible = build && (!inside || holding && (drone || button.active));
        }
    }

    private static void press(DroneWorkbenchScreen screen, FlashStickC2S.Action action) {
        Minecraft minecraft = Minecraft.getInstance();
        DronePaint paint = DronePaint.DEFAULT;
        if (action == FlashStickC2S.Action.PASTE) {
            Optional<DronePaint> pasted = DronePaint.fromText(minecraft.keyboardHandler.getClipboard());
            if (pasted.isEmpty()) {
                if (minecraft.player != null) {
                    minecraft.player.displayClientMessage(Component.translatable(FlashSticks.KEY + "bad_code"), true);
                }
                return;
            }
            paint = pasted.get();
        }
        ClientNet.sendToServer(new FlashStickC2S(screen.getMenu().containerId, action, paint));
    }
}
