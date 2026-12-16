package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.client.PropwashClientApi;
import de.lardtom.propwash.api.part.PartKind;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.build.AccessoryType;
import de.lardtom.propwash.build.DroneBuild;
import de.lardtom.propwash.guide.GuideScenes;
import de.lardtom.propwash.guide.scene.ActorSpec;
import de.lardtom.propwash.guide.scene.Anchor;
import de.lardtom.propwash.guide.scene.BlockSpec;
import de.lardtom.propwash.guide.scene.Cue;
import de.lardtom.propwash.guide.scene.DronePart;
import de.lardtom.propwash.guide.scene.Ease;
import de.lardtom.propwash.guide.scene.KeyToken;
import de.lardtom.propwash.guide.scene.Scene;
import de.lardtom.propwash.guide.scene.SceneBuilder;
import de.lardtom.propwash.guide.scene.ScenePos;
import de.lardtom.propwash.guide.scenes.SceneKit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Supplier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

@EventBusSubscriber(modid = Constants.MOD_ID, value = Dist.CLIENT)
public final class CreateFactoryGuide {
    public static final String NAMESPACE = "propwash_create:";
    public static final String OVERVIEW = NAMESPACE + "overview";
    public static final String PARTS = NAMESPACE + "parts";
    public static final String CHARGER = NAMESPACE + "charger";
    public static final String LINE = NAMESPACE + "line";
    public static final String FINISH = NAMESPACE + "finish";
    public static final String GOGGLES = NAMESPACE + "goggles";
    public static final List<String> SCENES = List.of(OVERVIEW, PARTS, CHARGER, LINE, FINISH, GOGGLES);
    public static final String SPRAY = "propwash:waterproof_spray";
    public static final String STICK = "propwash:flash_stick";
    public static final String WORKPIECE = "propwash:incomplete_drone";
    public static final DroneBuild BUILD = DroneBuild.FREESTYLE;
    public static final float BELT_Y = 1.84F;
    public static final float HAND_Y = 2.2F;
    public static final float DRONE_SCALE = 4.2F;
    public static final String KEY_SWAP_OFFHAND = "key.swapOffhand";
    private static final BlockSpec FLOOR = SceneKit.SMOOTH_STONE;
    private static final BlockSpec RIM = SceneKit.POLISHED_DEEPSLATE;
    private static final String DRONE = "drone";
    private static final List<String> REGISTERED = new ArrayList<>();
    private static boolean registered;

    private CreateFactoryGuide() {
    }

    @SubscribeEvent
    static void setup(FMLClientSetupEvent event) {
        if (CreateBridge.createLoaded()) {
            event.enqueueWork(CreateFactoryGuide::register);
        }
    }

    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        add(OVERVIEW, CreateFactoryGuide::overview);
        add(PARTS, CreateFactoryGuide::parts, "propwash:incomplete_motor", "propwash:incomplete_stack", "propwash:incomplete_video",
                "propwash:incomplete_battery");
        add(CHARGER, CreateFactoryGuide::charger, SceneKit.CHARGER);
        add(LINE, CreateFactoryGuide::line, WORKPIECE, SPRAY);
        add(FINISH, CreateFactoryGuide::finish, STICK);
        add(GOGGLES, CreateFactoryGuide::goggles);
        link(() -> GuideScenes.linkParts(LINE, null, EnumSet.of(PartKind.FRAME)));
        link(() -> GuideScenes.linkStacks(GOGGLES, ComboGoggles::hasLens));
    }

    public static synchronized List<String> registered() {
        return List.copyOf(REGISTERED);
    }

    private static void add(String id, Supplier<Scene> scene, String... items) {
        try {
            PropwashClientApi.registerFlightSchoolScene(scene, CreateBridge::createLoaded);
            if (items.length > 0) {
                PropwashClientApi.linkFlightSchoolItems(id, items);
            }
            REGISTERED.add(id);
        } catch (RuntimeException e) {
            Constants.LOG.error("Create: Flugschul-Szene {} nicht angemeldet", id, e);
        }
    }

    private static void link(Runnable link) {
        try {
            link.run();
        } catch (RuntimeException e) {
            Constants.LOG.error("Create: Flugschul-Verknüpfung nicht angemeldet", e);
        }
    }

    private static BlockSpec create(String id) {
        return BlockSpec.of("create:" + id);
    }

    private static BlockSpec belt(String part) {
        return create("belt").with("facing", "east").with("part", part).with("slope", "horizontal").with("casing", "false");
    }

    private static BlockSpec deployer() {
        return create("deployer").with("facing", "down").with("axis_along_first", "true");
    }

    private static BlockSpec press() {
        return create("mechanical_press").with("facing", "south");
    }

    private static BlockSpec hopper(String facing) {
        return BlockSpec.of("minecraft:hopper").with("facing", facing);
    }

    private static BlockSpec chute() {
        return create("chute").with("facing", "down").with("shape", "normal");
    }

    private static BlockSpec funnel(String facing) {
        return create("andesite_funnel").with("facing", facing).with("extracting", "false").with("powered", "false");
    }

    private static BlockSpec vault() {
        return create("item_vault").with("axis", "x").with("large", "false");
    }

    private static void belt(SceneBuilder.StepBuilder s, int x0, int x1, int z, float stagger) {
        float base = s.now();
        for (int x = x0; x <= x1; x++) {
            s.at(base + (x - x0) * stagger).pop(x, 1, z, belt(x == x0 ? "start" : x == x1 ? "end" : "middle"), 8.0F);
        }
        s.at(base);
    }

    private static ActorSpec.Item item(String id, float scale) {
        return new ActorSpec.Item(id, scale, false);
    }

    private static ScenePos onBelt(float x, int z) {
        return new ScenePos(x + 0.5F, BELT_Y, z + 0.5F);
    }

    private static ScenePos hand(int x, int z) {
        return new ScenePos(x + 0.5F, HAND_Y, z + 0.5F);
    }

    private static Anchor at(float x, float y, float z) {
        return Anchor.at(x, y, z);
    }

    private static Anchor onDrone(float up) {
        return Anchor.on(DRONE, 0.0F, up, 0.0F);
    }

    private static String battery() {
        return SceneKit.part(BUILD.battery());
    }

    private static void deployerWith(SceneBuilder.StepBuilder s, float t, int x, int z, String actor, String held, float scale) {
        s.at(t).drop(x, 3, z, deployer(), 10.0F);
        s.at(t + 12.0F).spawn(actor, item(held, scale), hand(x, z), 0.0F, Cue.Appear.POP, 8.0F);
    }

    public static Scene overview() {
        List<DronePart> order = List.of(DronePart.STACK, DronePart.MOTORS, DronePart.PROPS, DronePart.VIDEO);
        List<String> held = List.of(SceneKit.part(BUILD.stack()), SceneKit.part(BUILD.motor()), SceneKit.part(BUILD.prop()),
                SceneKit.part(BUILD.video()));
        ScenePos made = new ScenePos(-8.5F, 2.12F, 0.5F);
        return SceneBuilder.scene(OVERVIEW)
                .icon("create:belt_connector")
                .view(9.0F)
                .camera(new ScenePos(-1.5F, 2.4F, 0.5F), 20.0F, 26.0F, 1.0F)
                .step("parts", 330.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -11, -2, 7, 2, FLOOR, RIM, 0.2F, 8.0F);
                    s.at(4.0F).camera(new ScenePos(-9.0F, 2.4F, 0.5F), 20.0F, 24.0F, 2.6F, 24.0F);
                    s.at(14.0F).drop(-9, 1, 0, create("basin"), 10.0F);
                    s.at(18.0F).drop(-9, 3, 0, press(), 10.0F);
                    s.at(22.0F).drop(-10, 1, 0, create("basin"), 10.0F);
                    s.at(26.0F).drop(-10, 3, 0, create("mechanical_mixer"), 10.0F);
                    s.at(36.0F).spawn("made", item(SceneKit.part(BUILD.frame()), 2.0F), made, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(44.0F).spawn("motor", item(SceneKit.part(BUILD.motor()), 1.6F), made.add(0.0F, 0.0F, 1.2F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(40.0F).callout("parts", at(-9.0F, 3.0F, 0.5F), Cue.Side.LEFT, 0.0F);
                })
                .step("charge", 360.0F, s -> {
                    s.at(0.0F).despawn("motor", 6.0F);
                    s.at(0.0F).camera(new ScenePos(-5.5F, 4.4F, 0.5F), 20.0F, 22.0F, 2.2F, 26.0F);
                    belt(s.at(6.0F), -6, 4, 0, 0.6F);
                    s.at(10.0F).drop(-6, 3, 0, deployer(), 10.0F);
                    s.at(14.0F).drop(-6, 4, 0, hopper("down"), 10.0F);
                    s.at(18.0F).drop(-6, 5, 0, SceneKit.charger("south", "idle"), 10.0F);
                    s.at(22.0F).drop(-6, 6, 0, hopper("down"), 10.0F);
                    s.at(40.0F).spawn("pack", item(battery(), 1.4F), new ScenePos(-5.5F, 7.4F, 0.5F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(56.0F).move("pack", 24.0F, Ease.IN, new ScenePos(-5.5F, 5.5F, 0.5F));
                    s.at(80.0F).despawn("pack", 2.0F);
                    s.at(82.0F).block(-6, 5, 0, SceneKit.charger("south", "charging"));
                    s.at(120.0F).block(-6, 5, 0, SceneKit.charger("south", "done"));
                    s.at(140.0F).block(-6, 5, 0, SceneKit.charger("south", "idle"));
                    s.at(140.0F).spawn("full", item(battery(), 1.4F), new ScenePos(-5.5F, 4.5F, 0.5F), 0.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(142.0F).move("full", 30.0F, Ease.IN_OUT, hand(-6, 0));
                    s.at(44.0F).callout("charge", at(-5.5F, 5.6F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("frame", 270.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(-6.0F, 2.6F, 0.5F), 20.0F, 24.0F, 2.6F, 24.0F);
                    s.at(10.0F).despawn("made", 4.0F);
                    s.at(12.0F).spawn(DRONE, new ActorSpec.Drone(BUILD, false, DRONE_SCALE), onBelt(-6.0F, 0), -90.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(12.0F).attach(DRONE, DronePart.FRAME, made, 20.0F, 0.0F);
                    s.at(70.0F).despawn("full", 4.0F);
                    s.at(70.0F).attach(DRONE, DronePart.BATTERY, hand(-6, 0), 18.0F, 0.0F);
                    s.at(36.0F).callout("frame", onDrone(0.1F), Cue.Side.LEFT, 0.0F);
                })
                .step("build", 360.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(-3.5F, 2.4F, 0.5F), 18.0F, 24.0F, 2.0F, 30.0F);
                    for (int i = 0; i < order.size(); i++) {
                        int x = -5 + i;
                        deployerWith(s, 4.0F + 3.0F * i, x, 0, "held" + i, held.get(i), 1.5F);
                        float start = 40.0F + 48.0F * i;
                        s.at(start).move(DRONE, 20.0F, Ease.IN_OUT, onBelt(x, 0));
                        s.at(start + 22.0F).attach(DRONE, order.get(i), hand(x, 0), 16.0F, order.get(i).perSlot() ? 3.0F : 0.0F);
                    }
                    s.at(30.0F).callout("build", at(-3.5F, 3.9F, 0.5F), Cue.Side.LEFT, 0.0F);
                    s.at(130.0F).callout("refill", at(-2.5F, 3.9F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("extras", 390.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(-0.5F, 2.4F, 0.5F), 20.0F, 24.0F, 2.6F, 26.0F);
                    deployerWith(s, 4.0F, -1, 0, "gripper", SceneKit.part(AccessoryType.GRIPPER), 1.4F);
                    deployerWith(s, 8.0F, 0, 0, "spray", SPRAY, 1.0F);
                    s.at(30.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(-1.0F, 0));
                    s.at(54.0F).despawn("gripper", 8.0F);
                    s.at(100.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(0.0F, 0));
                    s.at(40.0F).callout("accessory", at(-0.5F, 3.9F, 0.5F), Cue.Side.LEFT, 0.0F);
                    s.at(110.0F).callout("spray", onDrone(0.15F), Cue.Side.RIGHT, 0.0F);
                })
                .step("flash", 310.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(1.5F, 2.4F, 0.5F), 20.0F, 24.0F, 2.6F, 24.0F);
                    deployerWith(s, 4.0F, 1, 0, "stick", STICK, 1.2F);
                    s.at(30.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(1.0F, 0));
                    s.at(56.0F).callout("flash", onDrone(0.15F), Cue.Side.RIGHT, 0.0F);
                })
                .step("paint", 290.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(3.0F, 2.4F, 0.5F), 20.0F, 24.0F, 2.6F, 24.0F);
                    deployerWith(s, 4.0F, 2, 0, "dye0", "minecraft:red_dye", 0.9F);
                    deployerWith(s, 7.0F, 3, 0, "dye1", "minecraft:white_dye", 0.9F);
                    s.at(30.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(2.0F, 0));
                    s.at(90.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(3.0F, 0));
                    s.at(40.0F).callout("paint", at(3.0F, 3.9F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("output", 370.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(5.0F, 2.2F, 0.5F), 24.0F, 24.0F, 2.6F, 24.0F);
                    s.at(4.0F).drop(6, 1, 0, vault(), 10.0F);
                    s.at(10.0F).drop(5, 1, 0, funnel("west"), 10.0F);
                    s.at(24.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(4.0F, 0));
                    s.at(48.0F).move(DRONE, 14.0F, Ease.IN, new ScenePos(5.6F, 1.5F, 0.5F));
                    s.at(62.0F).despawn(DRONE, 4.0F);
                    s.at(30.0F).callout("output", at(5.5F, 1.8F, 0.5F), Cue.Side.RIGHT, 110.0F);
                    s.at(150.0F).camera(new ScenePos(-2.0F, 2.6F, 0.5F), 20.0F, 26.0F, 0.7F, 40.0F);
                    s.at(190.0F).callout("whole", at(-2.0F, 4.2F, 0.5F), Cue.Side.LEFT, 0.0F);
                })
                .build();
    }

    public static Scene parts() {
        ScenePos compactTop = new ScenePos(-1.5F, 2.12F, 0.5F);
        ScenePos mixTop = new ScenePos(1.5F, 2.12F, 0.5F);
        return SceneBuilder.scene(PARTS)
                .icon("propwash:incomplete_motor")
                .view(3.2F)
                .camera(new ScenePos(0.0F, 1.8F, 0.5F), 20.0F, 26.0F, 1.1F)
                .step("compact", 370.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -3, -2, 3, 4, FLOOR, RIM, 0.6F, 8.0F);
                    s.at(14.0F).drop(-2, 1, 0, create("basin"), 10.0F);
                    s.at(18.0F).drop(-2, 3, 0, press(), 10.0F);
                    s.at(20.0F).camera(new ScenePos(-1.5F, 2.3F, 0.5F), 20.0F, 24.0F, 2.0F, 24.0F);
                    s.at(30.0F).spawn("kelp", item("minecraft:dried_kelp", 0.9F), compactTop.add(-0.3F, 0.6F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(34.0F).spawn("nugget", item("minecraft:iron_nugget", 0.8F), compactTop.add(0.3F, 0.6F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(46.0F).move("kelp", 18.0F, Ease.IN, compactTop.add(-0.1F, -0.15F, 0.0F));
                    s.at(50.0F).move("nugget", 18.0F, Ease.IN, compactTop.add(0.1F, -0.15F, 0.0F));
                    s.at(70.0F).despawn("kelp", 4.0F);
                    s.at(70.0F).despawn("nugget", 4.0F);
                    s.at(74.0F).spawn("frame", item(SceneKit.part(DroneBuild.WHOOP.frame()), 2.2F), compactTop, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(80.0F).callout("compact", at(-1.5F, 2.4F, 0.5F), Cue.Side.LEFT, 0.0F);
                })
                .step("mix", 370.0F, s -> {
                    s.at(0.0F).despawn("frame", 6.0F);
                    s.at(0.0F).drop(1, 1, 0, create("basin"), 10.0F);
                    s.at(4.0F).drop(1, 3, 0, create("mechanical_mixer"), 10.0F);
                    s.at(6.0F).camera(new ScenePos(1.5F, 2.3F, 0.5F), 20.0F, 24.0F, 2.0F, 24.0F);
                    String[] inputs = {"minecraft:dried_kelp", "minecraft:redstone", "minecraft:lapis_lazuli", "create:copper_nugget"};
                    for (int i = 0; i < inputs.length; i++) {
                        String name = "mix" + i;
                        float dx = -0.36F + 0.24F * i;
                        s.at(20.0F + 4.0F * i).spawn(name, item(inputs[i], 0.8F), mixTop.add(dx, 0.6F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                        s.at(40.0F + 3.0F * i).move(name, 16.0F, Ease.IN, mixTop.add(dx * 0.4F, -0.15F, 0.0F));
                        s.at(62.0F).despawn(name, 4.0F);
                    }
                    s.at(66.0F).spawn("cell", item("propwash:lipo_cell", 1.8F), mixTop, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(72.0F).callout("mix", at(1.5F, 2.4F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("sequence", 460.0F, s -> {
                    s.at(0.0F).despawn("cell", 6.0F);
                    s.at(0.0F).camera(new ScenePos(0.0F, 2.2F, 3.5F), 18.0F, 24.0F, 1.6F, 30.0F);
                    belt(s.at(4.0F), -2, 2, 3, 2.0F);
                    s.at(16.0F).drop(-1, 3, 3, deployer(), 10.0F);
                    s.at(20.0F).drop(1, 3, 3, press(), 10.0F);
                    s.at(26.0F).spawn("plate", item("create:iron_sheet", 0.9F), hand(-1, 3), 0.0F, Cue.Appear.POP, 6.0F);
                    s.at(34.0F).spawn("work", item("propwash:incomplete_motor", 1.5F), onBelt(-2.0F, 3), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(44.0F).move("work", 30.0F, Ease.IN_OUT, onBelt(-1.0F, 3));
                    s.at(90.0F).move("work", 30.0F, Ease.IN_OUT, onBelt(1.0F, 3));
                    s.at(132.0F).move("work", 24.0F, Ease.IN_OUT, onBelt(2.0F, 3));
                    s.at(156.0F).despawn("work", 4.0F);
                    s.at(156.0F).spawn("motor", item(SceneKit.part(DroneBuild.FREESTYLE.motor()), 2.4F), onBelt(2.0F, 3), 0.0F, Cue.Appear.POP, 6.0F);
                    s.at(60.0F).callout("sequence", at(-0.5F, 3.2F, 3.5F), Cue.Side.LEFT, 96.0F);
                    s.at(162.0F).callout("jei", at(2.5F, 2.1F, 3.5F), Cue.Side.RIGHT, 0.0F);
                })
                .build();
    }

    public static Scene charger() {
        ScenePos top = new ScenePos(0.5F, 7.4F, 0.5F);
        ScenePos inside = new ScenePos(0.5F, 5.5F, 0.5F);
        ScenePos below = new ScenePos(0.5F, 4.5F, 0.5F);
        String pack = battery();
        return SceneBuilder.scene(CHARGER)
                .icon(SceneKit.CHARGER)
                .view(3.6F)
                .camera(new ScenePos(0.5F, 4.4F, 0.5F), 30.0F, 18.0F, 1.2F)
                .step("in", 260.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -2, -2, 2, 2, FLOOR, RIM, 0.6F, 8.0F);
                    s.at(8.0F).drop(0, 1, 0, create("depot"), 10.0F);
                    s.at(10.0F).drop(0, 3, 0, deployer(), 10.0F);
                    s.at(12.0F).drop(0, 4, 0, hopper("down"), 10.0F);
                    s.at(16.0F).drop(0, 5, 0, SceneKit.charger("south", "idle"), 10.0F);
                    s.at(20.0F).drop(0, 6, 0, hopper("down"), 10.0F);
                    s.at(20.0F).camera(new ScenePos(0.5F, 3.6F, 0.5F), 30.0F, 18.0F, 0.9F, 24.0F);
                    s.at(36.0F).spawn("pack", item(pack, 1.6F), top, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(50.0F).callout("top", at(0.5F, 6.8F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(70.0F).move("pack", 36.0F, Ease.IN, inside);
                    s.at(106.0F).despawn("pack", 4.0F);
                    s.at(108.0F).block(0, 5, 0, SceneKit.charger("south", "charging"));
                })
                .step("out", 240.0F, s -> {
                    s.at(30.0F).block(0, 5, 0, SceneKit.charger("south", "done"));
                    s.at(10.0F).callout("bottom", at(0.5F, 4.5F, 0.5F), Cue.Side.LEFT, 0.0F);
                    s.at(70.0F).spawn("pack", item(pack, 1.6F), inside, 0.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(72.0F).block(0, 5, 0, SceneKit.charger("south", "idle"));
                    s.at(74.0F).move("pack", 30.0F, Ease.OUT, below);
                    s.at(104.0F).callout("full", at(0.5F, 4.4F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("deployer", 360.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(0.5F, 3.6F, 0.5F), 30.0F, 18.0F, 1.4F, 30.0F);
                    s.at(20.0F).spawn(DRONE, new ActorSpec.Drone(BUILD, false, DRONE_SCALE), onBelt(0.0F, 0), -90.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(20.0F).attach(DRONE, DronePart.FRAME, onBelt(0.0F, 0).add(0.0F, 0.6F, 0.0F), 10.0F, 0.0F);
                    s.at(24.0F).attach(DRONE, DronePart.STACK, onBelt(0.0F, 0).add(0.0F, 0.6F, 0.0F), 10.0F, 0.0F);
                    s.at(28.0F).attach(DRONE, DronePart.MOTORS, onBelt(0.0F, 0).add(0.0F, 0.6F, 0.0F), 10.0F, 0.0F);
                    s.at(32.0F).attach(DRONE, DronePart.PROPS, onBelt(0.0F, 0).add(0.0F, 0.6F, 0.0F), 10.0F, 0.0F);
                    s.at(36.0F).attach(DRONE, DronePart.VIDEO, onBelt(0.0F, 0).add(0.0F, 0.6F, 0.0F), 10.0F, 0.0F);
                    s.at(40.0F).move("pack", 30.0F, Ease.IN_OUT, hand(0, 0));
                    s.at(60.0F).callout("deployer", at(0.5F, 3.5F, 0.5F), Cue.Side.LEFT, 0.0F);
                    s.at(110.0F).despawn("pack", 4.0F);
                    s.at(110.0F).attach(DRONE, DronePart.BATTERY, hand(0, 0), 18.0F, 0.0F);
                    s.at(140.0F).callout("ready", onDrone(0.1F), Cue.Side.RIGHT, 0.0F);
                })
                .build();
    }

    public static Scene line() {
        List<DronePart> order = List.of(DronePart.STACK, DronePart.MOTORS, DronePart.PROPS, DronePart.VIDEO, DronePart.BATTERY);
        List<String> held = List.of(SceneKit.part(BUILD.stack()), SceneKit.part(BUILD.motor()), SceneKit.part(BUILD.prop()),
                SceneKit.part(BUILD.video()), battery());
        List<String> notes = List.of("order", "four", "rules", "grow", "state");
        return SceneBuilder.scene(LINE)
                .icon("create:deployer")
                .view(4.2F)
                .camera(new ScenePos(0.5F, 2.3F, 0.5F), 18.0F, 22.0F, 1.2F)
                .step("frame", 260.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -5, -2, 6, 2, FLOOR, RIM, 0.4F, 8.0F);
                    belt(s.at(12.0F), -4, 5, 0, 1.2F);
                    for (int i = 0; i < order.size(); i++) {
                        deployerWith(s, 24.0F + 3.0F * i, i - 3, 0, "held" + i, held.get(i), 1.5F);
                    }
                    s.at(52.0F).camera(new ScenePos(-3.0F, 2.2F, 0.5F), 16.0F, 24.0F, 2.0F, 24.0F);
                    s.at(56.0F).spawn(DRONE, new ActorSpec.Drone(BUILD, false, DRONE_SCALE), onBelt(-4.0F, 0), -90.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(56.0F).attach(DRONE, DronePart.FRAME, onBelt(-4.0F, 0).add(0.0F, 0.8F, 0.0F), 14.0F, 0.0F);
                    s.at(74.0F).callout("frame", onDrone(0.1F), Cue.Side.LEFT, 0.0F);
                })
                .step("build", 690.0F, s -> {
                    for (int i = 0; i < order.size(); i++) {
                        float start = 4.0F + 120.0F * i;
                        s.at(start).camera(new ScenePos(i - 2.5F, 2.2F, 0.5F), 16.0F + 4.0F * i, 24.0F, 2.0F, 22.0F);
                        s.at(start).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(i - 3, 0));
                        s.at(start + 24.0F).attach(DRONE, order.get(i), hand(i - 3, 0), 18.0F, order.get(i).perSlot() ? 3.0F : 0.0F);
                        s.at(start + 20.0F).callout(notes.get(i), onDrone(0.15F), i % 2 == 0 ? Cue.Side.LEFT : Cue.Side.RIGHT, 110.0F);
                    }
                })
                .step("done", 310.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(1.5F, 2.1F, 0.5F), 20.0F, 24.0F, 2.0F, 26.0F);
                    s.at(4.0F).move(DRONE, 26.0F, Ease.IN_OUT, onBelt(2.0F, 0));
                    s.at(34.0F).callout("done", onDrone(0.15F), Cue.Side.RIGHT, 0.0F);
                })
                .step("extras", 440.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(3.0F, 2.2F, 0.5F), 22.0F, 24.0F, 2.2F, 24.0F);
                    deployerWith(s, 4.0F, 2, 0, "gripper", SceneKit.part(AccessoryType.GRIPPER), 1.4F);
                    deployerWith(s, 8.0F, 3, 0, "spray", SPRAY, 1.0F);
                    s.at(36.0F).despawn("gripper", 8.0F);
                    s.at(30.0F).callout("accessory", at(2.5F, 3.9F, 0.5F), Cue.Side.LEFT, 110.0F);
                    s.at(146.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(3.0F, 0));
                    s.at(160.0F).callout("spray", onDrone(0.15F), Cue.Side.RIGHT, 0.0F);
                    s.at(380.0F).move(DRONE, 26.0F, Ease.IN_OUT, onBelt(5.0F, 0));
                })
                .step("refill", 530.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(-1.5F, 3.2F, 0.5F), 18.0F, 22.0F, 2.0F, 26.0F);
                    s.at(6.0F).drop(-2, 4, 0, chute(), 10.0F);
                    for (int i = 0; i < 4; i++) {
                        String name = "more" + i;
                        s.at(24.0F + 6.0F * i).spawn(name, item(SceneKit.part(BUILD.motor()), 1.2F), new ScenePos(-1.5F, 5.6F, 0.5F), 0.0F,
                                Cue.Appear.POP, 6.0F);
                        s.at(30.0F + 6.0F * i).move(name, 16.0F, Ease.IN, new ScenePos(-1.5F, 4.4F, 0.5F));
                        s.at(46.0F + 6.0F * i).despawn(name, 4.0F);
                    }
                    s.at(24.0F).callout("refill", at(-1.5F, 4.6F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(110.0F).callout("missing", at(-3.5F, 2.0F, 0.5F), Cue.Side.LEFT, 0.0F);
                })
                .build();
    }

    public static Scene finish() {
        String[] dyes = {"minecraft:red_dye", "minecraft:white_dye", "minecraft:black_dye"};
        ScenePos bench = new ScenePos(2.5F, 2.1F, 0.5F);
        ScenePos pilot = new ScenePos(0.0F, 1.0F, 0.5F);
        ScenePos table = new ScenePos(-2.5F, 2.0F, 0.5F);
        Anchor keyAnchor = Anchor.on("pilot", 0.0F, 0.1F, 0.9F);
        return SceneBuilder.scene(FINISH)
                .icon(STICK)
                .view(2.6F)
                .camera(new ScenePos(0.0F, 1.9F, 0.5F), 24.0F, 24.0F, 1.4F)
                .step("craft", 320.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -4, -2, 4, 4, FLOOR, RIM, 0.5F, 8.0F);
                    s.at(10.0F).drop(-3, 1, 0, SceneKit.CRAFTING_TABLE, 10.0F);
                    s.at(16.0F).camera(new ScenePos(-2.5F, 2.4F, 0.5F), 24.0F, 22.0F, 2.4F, 24.0F);
                    s.at(26.0F).spawn("nugget", item("minecraft:iron_nugget", 2.6F), table.add(0.0F, 1.7F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(32.0F).spawn("tube", item("create:electron_tube", 2.6F), table.add(0.0F, 1.05F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(38.0F).spawn("sheet", item("create:brass_sheet", 2.6F), table.add(0.0F, 0.4F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(46.0F).callout("recipe", at(-2.5F, 3.1F, 0.5F), Cue.Side.LEFT, 0.0F);
                    s.at(110.0F).spawn("stick", item(STICK, 2.6F), table.add(1.6F, 0.8F, 0.0F), 0.0F, Cue.Appear.POP, 8.0F);
                })
                .step("tune", 450.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(0.0F, 2.2F, 0.5F), 30.0F, 16.0F, 2.0F, 24.0F);
                    s.at(0.0F).despawn("nugget", 6.0F);
                    s.at(0.0F).despawn("tube", 6.0F);
                    s.at(0.0F).despawn("sheet", 6.0F);
                    s.at(4.0F).move("stick", 20.0F, Ease.IN_OUT, table.add(0.0F, 0.2F, 0.0F));
                    s.at(8.0F).spawn("pilot", new ActorSpec.Pilot("", SceneKit.DRONE_ITEM), pilot, -90.0F, Cue.Appear.POP, 10.0F);
                    s.at(30.0F).keysAt("configurator", keyAnchor, 0.0F, KeyToken.mapping(SceneKit.KEY_CONFIGURATOR));
                    s.at(40.0F).callout("tune", Anchor.on("pilot", 0.0F, 1.2F, 0.0F), Cue.Side.RIGHT, 0.0F);
                    s.at(110.0F).callout("template", Anchor.on("pilot", 0.0F, 0.6F, 0.0F), Cue.Side.LEFT, 0.0F);
                })
                .step("bench", 360.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(1.3F, 2.2F, 0.5F), 24.0F, 22.0F, 2.0F, 24.0F);
                    s.at(4.0F).drop(2, 1, 0, SceneKit.WORKBENCH_BLOCK, 10.0F);
                    s.at(24.0F).equip("pilot", Cue.Slot.HAND, "");
                    s.at(24.0F).spawn("bench_drone", new ActorSpec.Drone(BUILD, true, 3.0F), pilot.add(0.4F, 1.2F, 0.0F), -90.0F, Cue.Appear.INSTANT, 0.0F);
                    s.at(26.0F).move("bench_drone", 24.0F, Ease.IN_OUT, bench);
                    s.at(56.0F).callout("salvage", at(2.5F, 2.2F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(56.0F).keysAt("open", at(2.5F, 1.0F, 1.6F), 0.0F, KeyToken.use());
                })
                .step("paint", 250.0F, s -> {
                    for (int i = 0; i < dyes.length; i++) {
                        s.at(10.0F + 4.0F * i).spawn("bench_dye" + i, item(dyes[i], 0.7F), bench.add(-0.4F + 0.4F * i, 0.6F, -0.5F), 0.0F,
                                Cue.Appear.POP, 6.0F);
                        s.at(70.0F).move("bench_dye" + i, 14.0F, Ease.IN, bench.add(0.0F, 0.1F, 0.0F));
                        s.at(84.0F).despawn("bench_dye" + i, 3.0F);
                    }
                    s.at(20.0F).callout("paint", at(2.5F, 2.7F, 0.5F), Cue.Side.RIGHT, 0.0F);
                })
                .step("offhand", 370.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(0.6F, 2.2F, 0.5F), 30.0F, 18.0F, 2.0F, 24.0F);
                    s.at(10.0F).move("stick", 30.0F, Ease.IN_OUT, pilot.add(0.0F, 1.1F, -0.45F));
                    s.at(44.0F).keysAt("offhand", keyAnchor, 0.0F, KeyToken.mapping(KEY_SWAP_OFFHAND));
                    s.at(50.0F).callout("offhand", Anchor.on("stick", 0.0F, 0.0F, 0.0F), Cue.Side.LEFT, 0.0F);
                })
                .step("save", 450.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(1.3F, 2.2F, 0.5F), 24.0F, 22.0F, 2.0F, 24.0F);
                    s.at(16.0F).callout("buttons", at(2.5F, 2.6F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(70.0F).callout("save", Anchor.on("stick", 0.0F, 0.0F, 0.0F), Cue.Side.LEFT, 0.0F);
                    s.at(150.0F).move("bench_drone", 24.0F, Ease.IN_OUT, pilot.add(0.4F, 1.2F, 0.0F));
                })
                .step("load", 550.0F, s -> {
                    s.at(0.0F).move("bench_drone", 24.0F, Ease.IN_OUT, bench);
                    s.at(16.0F).callout("load", at(2.5F, 2.6F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(96.0F).callout("paste", Anchor.on("stick", 0.0F, 0.0F, 0.0F), Cue.Side.LEFT, 0.0F);
                })
                .step("flash", 350.0F, s -> {
                    s.at(0.0F).despawn("bench_drone", 6.0F);
                    s.at(0.0F).despawn("pilot", 6.0F);
                    s.at(4.0F).remove(2, 1, 0, 8.0F);
                    s.at(4.0F).remove(-3, 1, 0, 8.0F);
                    s.at(0.0F).camera(new ScenePos(-0.5F, 2.3F, 3.5F), 18.0F, 22.0F, 1.8F, 30.0F);
                    belt(s.at(6.0F), -2, 3, 3, 1.5F);
                    s.at(18.0F).drop(-1, 3, 3, deployer(), 10.0F);
                    s.at(24.0F).move("stick", 20.0F, Ease.IN_OUT, hand(-1, 3));
                    s.at(46.0F).spawn(DRONE, new ActorSpec.Drone(BUILD, true, DRONE_SCALE), onBelt(-2.0F, 3), -90.0F, Cue.Appear.POP, 8.0F);
                    s.at(60.0F).move(DRONE, 24.0F, Ease.IN_OUT, onBelt(-1.0F, 3));
                    s.at(70.0F).callout("flash", onDrone(0.15F), Cue.Side.LEFT, 0.0F);
                })
                .step("dyes", 420.0F, s -> {
                    s.at(0.0F).camera(new ScenePos(1.0F, 2.2F, 3.5F), 22.0F, 24.0F, 1.9F, 30.0F);
                    for (int i = 0; i < dyes.length; i++) {
                        deployerWith(s, 4.0F + 3.0F * i, i, 3, "dye" + i, dyes[i], 0.9F);
                        s.at(40.0F + 40.0F * i).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(i, 3));
                    }
                    s.at(46.0F).callout("dye_paint", onDrone(0.15F), Cue.Side.RIGHT, 0.0F);
                    s.at(130.0F).callout("dye_source", at(-1.5F, 1.9F, 3.5F), Cue.Side.LEFT, 0.0F);
                    s.at(170.0F).move(DRONE, 22.0F, Ease.IN_OUT, onBelt(3.0F, 3));
                })
                .build();
    }

    public static Scene goggles() {
        ScenePos pilot = new ScenePos(-0.6F, 1.0F, 0.5F);
        ScenePos left = new ScenePos(0.8F, 2.0F, 0.0F);
        ScenePos right = new ScenePos(0.8F, 2.0F, 1.0F);
        ScenePos merged = new ScenePos(0.8F, 2.0F, 0.5F);
        return SceneBuilder.scene(GOGGLES)
                .icon("create:goggles")
                .view(2.4F)
                .camera(new ScenePos(0.1F, 1.9F, 0.5F), 60.0F, 14.0F, 1.2F)
                .step("combine", 300.0F, s -> {
                    SceneKit.ground(s.at(0.0F), -2, -1, 2, 2, FLOOR, RIM, 0.6F, 8.0F);
                    s.at(10.0F).spawn("pilot", new ActorSpec.Pilot("", ""), pilot, -90.0F, Cue.Appear.POP, 10.0F);
                    s.at(24.0F).spawn("fpv", item(SceneKit.GOGGLES_ANALOG, 1.3F), left, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(28.0F).spawn("lens", item("create:goggles", 1.3F), right, 0.0F, Cue.Appear.POP, 8.0F);
                    s.at(40.0F).callout("combine", at(0.8F, 2.5F, 0.5F), Cue.Side.RIGHT, 0.0F);
                    s.at(90.0F).move("fpv", 20.0F, Ease.IN_OUT, merged);
                    s.at(90.0F).move("lens", 20.0F, Ease.IN_OUT, merged);
                    s.at(110.0F).despawn("lens", 4.0F);
                })
                .step("wear", 280.0F, s -> {
                    s.at(0.0F).move("fpv", 24.0F, Ease.IN_OUT, pilot.add(0.0F, 1.75F, 0.0F));
                    s.at(24.0F).despawn("fpv", 2.0F);
                    s.at(24.0F).equip("pilot", Cue.Slot.HEAD, SceneKit.GOGGLES_ANALOG);
                    s.at(10.0F).camera(new ScenePos(-0.6F, 2.3F, 0.5F), 70.0F, 10.0F, 1.8F, 24.0F);
                    s.at(30.0F).callout("info", Anchor.on("pilot", 0.0F, 1.8F, 0.0F), Cue.Side.RIGHT, 0.0F);
                    s.at(90.0F).callout("split", Anchor.on("pilot", 0.0F, 1.2F, 0.0F), Cue.Side.LEFT, 0.0F);
                })
                .build();
    }
}
