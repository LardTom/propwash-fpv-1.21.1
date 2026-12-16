package de.lardtom.propwash.bp.client;

import de.lardtom.propwash.accessory.client.AddonCamera;
import de.lardtom.propwash.accessory.client.ClientInputImpl;
import de.lardtom.propwash.api.client.ClientInput;
import de.lardtom.propwash.api.client.camera.GimbalProvider;
import de.lardtom.propwash.api.client.hud.HudElement;
import de.lardtom.propwash.bp.gui.Gfx;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.build.DronePaint;
import de.lardtom.propwash.build.PartWear;
import de.lardtom.propwash.guide.scene.Scene;
import de.lardtom.propwash.osd.OsdConfig;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ClientApiHooks {
    private static volatile ClientApiHooks current = new ClientApiHooks();
    private static final Map<String, HudElement> HUD_ELEMENTS = Collections.synchronizedMap(new LinkedHashMap<>());
    private static final Map<String, GimbalProvider> GIMBALS = Collections.synchronizedMap(new LinkedHashMap<>());
    private OsdConfig osd = OsdConfig.defaults();

    public static ClientApiHooks get() {
        return current;
    }

    public static void install(ClientApiHooks hooks) {
        current = Objects.requireNonNull(hooks);
    }

    public static Map<String, HudElement> pendingHudElements() {
        return Map.copyOf(HUD_ELEMENTS);
    }

    public static Map<String, GimbalProvider> pendingGimbals() {
        return Map.copyOf(GIMBALS);
    }

    public void registerHudElement(String id, HudElement element) {
        HUD_ELEMENTS.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(element, "element"));
    }

    public void registerGimbal(String id, GimbalProvider provider) {
        GIMBALS.put(Objects.requireNonNull(id, "id"), Objects.requireNonNull(provider, "provider"));
        AddonCamera.register(id, provider);
    }

    public ClientInput input() {
        return ClientInputImpl.INSTANCE;
    }

    public boolean openConfigTab(String tabId, @Nullable Screen parent) {
        return false;
    }

    public List<Scene> flightSchoolScenes(ItemStack stack) {
        return List.of();
    }

    public void openFlightSchoolScene(Scene scene, @Nullable Screen parent) {
    }

    public void openFlightSchool(ItemStack stack, @Nullable Screen parent) {
    }

    public boolean simulateFlightSchoolHold(int slot) {
        return false;
    }

    public void stopSimulatedFlightSchoolHold() {
    }

    public OsdConfig osdConfig() {
        return this.osd;
    }

    public void osdConfig(OsdConfig config) {
        this.osd = Objects.requireNonNull(config, "config");
    }

    public void renderPreview(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, int x0, int y0, int x1, int y1, float yawDegrees) {
    }

    public void renderPreviewAtScale(Gfx graphics, DroneBuild build, PartWear wear, DronePaint paint, int x0, int y0, int x1, int y1, float yawDegrees,
                                     float pixelsPerMillimetre) {
    }
}
