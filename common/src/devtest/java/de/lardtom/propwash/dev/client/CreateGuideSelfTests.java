package de.lardtom.propwash.dev.client;

import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.gui.scene.SceneBlockExtras;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;
import de.lardtom.propwash.guide.GuideScenes;
import de.lardtom.propwash.guide.client.GuideOpener;
import de.lardtom.propwash.guide.client.render.SceneRenderer;
import de.lardtom.propwash.guide.client.screen.SceneScreen;
import de.lardtom.propwash.guide.scene.Cue;
import de.lardtom.propwash.guide.scene.Scene;
import de.lardtom.propwash.guide.scene.SceneStep;
import de.lardtom.propwash.guide.scene.TimedCue;
import de.lardtom.propwash.platform.Services;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class CreateGuideSelfTests {
    public static final List<String> SCENES = List.of("propwash_create:overview", "propwash_create:parts", "propwash_create:charger",
            "propwash_create:line", "propwash_create:finish", "propwash_create:goggles");
    public static final List<String> MACHINES = List.of("deployer", "mechanical_press", "mechanical_mixer", "belt");
    private static final int OPEN_TICKS = 12;
    private static final int SETTLE_TICKS = 8;
    private static final float BEFORE_END = 14.0F;
    private static final float READ_CHARS_PER_SECOND = 15.0F;

    private CreateGuideSelfTests() {
    }

    private record Shot(String scene, int step, float time) {
    }

    public static void register() {
        SelfTest.step("flugschule-create: Kapitel Create-Fabrik nur mit Create, alle Szenen mit Texten de/en, Lesetempo höchstens 15 Zeichen/s, je Schritt ein Bildschirmfoto",
                20 * 120, CreateGuideSelfTests::chapter);
    }

    @SuppressWarnings("unchecked")
    private static StepResult chapter(SelfTest.StepContext ctx) {
        Minecraft minecraft = Minecraft.getInstance();
        Map<String, Object> state = ctx.state();
        if (ctx.tick() == 0) {
            GuideScenes.bootstrap();
            List<String> visible = GuideScenes.all().stream().map(Scene::id).toList();
            boolean create = ComboGoggles.createLoaded();
            List<String> shown = SCENES.stream().filter(visible::contains).toList();
            if (!create) {
                return shown.isEmpty() ? StepResult.pass() : StepResult.fail("ohne Create sichtbar: " + shown);
            }
            if (shown.size() != SCENES.size()) {
                return StepResult.fail("Szenen fehlen: sichtbar " + shown + " von " + SCENES);
            }
            List<String> missingKeys = new ArrayList<>();
            List<String> slow = new ArrayList<>();
            List<Shot> shots = new ArrayList<>();
            List<ClientLanguage> languages = List.of(ClientLanguage.loadFrom(minecraft.getResourceManager(), List.of("de_de"), false),
                    ClientLanguage.loadFrom(minecraft.getResourceManager(), List.of("en_us"), false));
            for (String id : SCENES) {
                Scene scene = GuideScenes.byId(id);
                for (String key : scene.translationKeys()) {
                    for (ClientLanguage language : languages) {
                        if (!language.has(key)) {
                            missingKeys.add(key);
                        } else if (language.getOrDefault(key).contains("\u2013") || language.getOrDefault(key).contains("\u2014")) {
                            missingKeys.add(key + " mit Gedankenstrich");
                        }
                    }
                }
                for (int i = 0; i < scene.steps().size(); i++) {
                    shots.add(new Shot(id, i, scene.stepStart(i + 1) - BEFORE_END));
                    SceneStep step = scene.steps().get(i);
                    for (ClientLanguage language : languages) {
                        int chars = language.getOrDefault(scene.stepTitleKey(i)).length() + language.getOrDefault(scene.stepTextKey(i)).length();
                        for (TimedCue timed : step.cues()) {
                            if (timed.cue() instanceof Cue.Callout callout) {
                                chars += language.getOrDefault(callout.textKey()).length();
                            } else if (timed.cue() instanceof Cue.Keys keys) {
                                chars += language.getOrDefault(keys.textKey()).length();
                            }
                        }
                        float needed = chars / READ_CHARS_PER_SECOND * 20.0F;
                        if (step.duration() < needed) {
                            slow.add(id + "/" + step.name() + " " + (int) step.duration() + " < " + (int) needed + " Ticks");
                        }
                    }
                }
            }
            if (!missingKeys.isEmpty()) {
                return StepResult.fail("Texte fehlen oder falsch (de_de, en_us): " + missingKeys);
            }
            if (!slow.isEmpty()) {
                return StepResult.fail("Schritte zu kurz zum Lesen (" + READ_CHARS_PER_SECOND + " Zeichen/s): " + slow);
            }
            List<String> plain = new ArrayList<>();
            for (String machine : MACHINES) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("create", machine);
                if (!SceneBlockExtras.has(BuiltInRegistries.BLOCK.get(id).defaultBlockState())) {
                    plain.add(machine);
                }
            }
            if (!plain.isEmpty()) {
                return StepResult.fail("Create-Maschinen ohne bewegte Teile in der Szene: " + plain);
            }
            state.put("shots", shots);
            state.put("frames", SceneRenderer.renderedFrames());
            state.put("failed", SceneRenderer.failedDrawables());
            state.put("index", 0);
            state.put("since", 1);
            ctx.log(SCENES.size() + " Szenen, " + shots.size() + " Schritte, Texte de_de und en_us vollständig ohne Gedankenstriche, Lesetempo ok, "
                    + "Create-Teilmodelle für " + MACHINES);
            return StepResult.pending();
        }
        List<Shot> shots = (List<Shot>) state.get("shots");
        int index = (int) state.get("index");
        if (index >= shots.size()) {
            minecraft.setScreen(null);
            long frames = SceneRenderer.renderedFrames() - (long) state.get("frames");
            long failed = SceneRenderer.failedDrawables() - (long) state.get("failed");
            ctx.log(shots.size() + " Bildschirmfotos, 3D-Bilder " + frames + ", fehlgeschlagene Elemente " + failed);
            if (frames <= 0) {
                return StepResult.fail("keine 3D-Szene gezeichnet");
            }
            return failed == 0 ? StepResult.pass() : StepResult.fail(failed + " Szenen-Elemente nicht gezeichnet");
        }
        Shot shot = shots.get(index);
        int since = ctx.tick() - (int) state.get("since");
        boolean fresh = index == 0 || !shots.get(index - 1).scene().equals(shot.scene());
        if (since == 0 && fresh) {
            GuideOpener.openScene(GuideScenes.byId(shot.scene()), null);
            return StepResult.pending();
        }
        int seekAt = fresh ? OPEN_TICKS : 0;
        if (since == seekAt) {
            if (!(minecraft.screen instanceof SceneScreen screen) || !screen.scene().id().equals(shot.scene())) {
                return StepResult.fail("Szene " + shot.scene() + " nicht offen: " + minecraft.screen);
            }
            screen.playback().seek(shot.time());
            screen.playback().pause();
            return StepResult.pending();
        }
        if (since == seekAt + SETTLE_TICKS) {
            String name = String.format(Locale.ROOT, "s11-%s-%d.png", shot.scene().replace(':', '-'), shot.step() + 1);
            Screenshot.grab(Services.PLATFORM.getGameDir().toFile(), name, minecraft.getMainRenderTarget(), message -> {
            });
            state.put("index", index + 1);
            state.put("since", ctx.tick() + 1);
        }
        return StepResult.pending();
    }
}
