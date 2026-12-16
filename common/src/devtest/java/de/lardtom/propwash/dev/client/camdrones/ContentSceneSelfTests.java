package de.lardtom.propwash.dev.client.camdrones;

import de.lardtom.camdrones.client.school.CamSchool;
import de.lardtom.mobdefense.client.MobDefenseGuide;
import de.lardtom.propwash.bando.BandoScene;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.guide.GuideScenes;
import de.lardtom.propwash.guide.client.GuideOpener;
import de.lardtom.propwash.guide.client.render.SceneRenderer;
import de.lardtom.propwash.guide.client.screen.SceneScreen;
import de.lardtom.propwash.guide.scene.Scene;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

import java.util.ArrayList;
import java.util.List;

public final class ContentSceneSelfTests {
    private static final int TICKS_PER_SCENE = 90;

    private ContentSceneSelfTests() {
    }

    public static void register() {
        SelfTest.step("flugschule-inhalte: Szenen Camera Drones, Dispenser und Bandos in 3D abspielen, Bildschirmfotos", 20 * 40, ctx -> {
            Minecraft minecraft = Minecraft.getInstance();
            List<String> ids = new ArrayList<>(CamSchool.SCENES);
            ids.addAll(MobDefenseGuide.SCENES);
            ids.add(BandoScene.ID);
            if (ctx.tick() == 0) {
                GuideScenes.bootstrap();
                List<String> missing = ids.stream().filter(id -> GuideScenes.byId(id) == null).toList();
                if (!missing.isEmpty()) {
                    return StepResult.fail("Szenen nicht angemeldet: " + missing);
                }
                ctx.state().put("frames", SceneRenderer.renderedFrames());
                ctx.state().put("failed", SceneRenderer.failedDrawables());
                return StepResult.pending();
            }
            int index = (ctx.tick() - 1) / TICKS_PER_SCENE;
            int at = (ctx.tick() - 1) % TICKS_PER_SCENE;
            if (index >= ids.size()) {
                minecraft.setScreen(null);
                long frames = SceneRenderer.renderedFrames() - (long) ctx.state().get("frames");
                long failed = SceneRenderer.failedDrawables() - (long) ctx.state().get("failed");
                ctx.log(ids.size() + " Szenen, 3D-Bilder " + frames + ", fehlgeschlagene Elemente " + failed);
                if (frames <= 0) {
                    return StepResult.fail("keine 3D-Szene gezeichnet");
                }
                return failed == 0 ? StepResult.pass() : StepResult.fail(failed + " Szenen-Elemente nicht gezeichnet");
            }
            String id = ids.get(index);
            if (at == 0) {
                Scene scene = GuideScenes.byId(id);
                GuideOpener.openScene(scene, null);
                return StepResult.pending();
            }
            if (at == TICKS_PER_SCENE - 1) {
                if (!(minecraft.screen instanceof SceneScreen)) {
                    return StepResult.fail("Szene " + id + " nicht offen: " + minecraft.screen);
                }
                Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), "scene-" + id.replace(':', '-') + ".png", minecraft.getMainRenderTarget(),
                        message -> {
                        });
            }
            return StepResult.pending();
        });
    }
}
