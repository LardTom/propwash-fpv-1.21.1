package de.lardtom.propwash.dev;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.PropwashApi;
import de.lardtom.propwash.api.drone.AutonomyOptions;
import de.lardtom.propwash.api.drone.AutonomyResult;
import de.lardtom.propwash.api.drone.DroneView;
import de.lardtom.propwash.api.flight.AssistOutput;
import de.lardtom.propwash.api.flight.FlightAssist;
import de.lardtom.propwash.api.flight.FlightState;
import de.lardtom.propwash.content.DroneAssembly;
import de.lardtom.propwash.core.CoreConfig;
import de.lardtom.propwash.platform.Services;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

final class ServerCreateCheck {
    static final String CREATE = "create";
    static final int BRIDGE_RECIPES = 71;
    static final int START_TICK = 92;
    static final int LIMIT_TICKS = 400;
    private static final List<String> INCOMPLETE = List.of("incomplete_motor", "incomplete_stack", "incomplete_video", "incomplete_battery",
            "incomplete_drone");
    private static final ResourceLocation PENDING_RECIPE = Constants.id("create/device/camdrones/flight_planner");
    private static final ResourceLocation PENDING_ITEM = ResourceLocation.fromNamespaceAndPath("camdrones", "flight_planner");
    private static final ResourceLocation STANDARD_RECIPE = Constants.id("m2004_3000");
    private static final ResourceLocation STANDARD_ADVANCEMENT = Constants.id("recipes/building_blocks/gate_small");
    private static final ResourceLocation SPECIAL_RECIPE = Constants.id("special/prop_repair");
    private static final ResourceLocation NUGGET_RECIPE = Constants.id("copper_nugget");
    private static final String LINE_CHECK = "de.lardtom.propwash.dev.loader.CreateLineCheck";
    private static final String FLASH_CHECK = "de.lardtom.propwash.dev.loader.CreateFlashLineCheck";
    private static final String DRONE_LINE_CHECK = "de.lardtom.propwash.dev.loader.CreateDroneLineCheck";
    private static @Nullable String result;
    private static @Nullable String summary;
    private static @Nullable Entity drone;
    private static @Nullable ServerPlayer pilot;
    private static double startY;
    private static double maxY;
    private static Stage stage = Stage.LINE;
    private static int stageStart = -1;
    private static String what = "";

    private ServerCreateCheck() {
    }

    static void applyConfig() {
        if (Boolean.getBoolean("propwash.createOnly")) {
            CoreConfig.get().createOnlyRecipes = true;
        }
    }

    static @Nullable String check(MinecraftServer server) {
        boolean create = Services.PLATFORM.isModLoaded(CREATE);
        if (create != Boolean.getBoolean("propwash.create")) {
            return "Create geladen " + create + ", erwartet " + Boolean.getBoolean("propwash.create");
        }
        boolean only = CoreConfig.get().createOnlyRecipes;
        int bridge = 0;
        for (RecipeHolder<?> holder : server.getRecipeManager().getRecipes()) {
            if (Constants.MOD_ID.equals(holder.id().getNamespace()) && holder.id().getPath().startsWith("create/")) {
                bridge++;
            }
        }
        int incomplete = (int) INCOMPLETE.stream().filter(name -> BuiltInRegistries.ITEM.containsKey(Constants.id(name))).count();
        boolean standard = server.getRecipeManager().byKey(STANDARD_RECIPE).isPresent();
        boolean standardAdvancement = server.getAdvancements().get(STANDARD_ADVANCEMENT) != null;
        boolean special = server.getRecipeManager().byKey(SPECIAL_RECIPE).isPresent();
        boolean nugget = server.getRecipeManager().byKey(NUGGET_RECIPE).isPresent();
        boolean pending = !BuiltInRegistries.ITEM.containsKey(PENDING_ITEM);
        List<String> wrong = new ArrayList<>();
        expect(wrong, "Create-Rezepte", bridge, create ? BRIDGE_RECIPES - (pending ? 1 : 0) : 0);
        if (create && pending) {
            Constants.LOG.info("[Server-Rauchtest] Create-Bridge: {} wartet auf 6c ({} nicht registriert)", PENDING_RECIPE, PENDING_ITEM);
        }
        expect(wrong, "Zwischen-Items", incomplete, create ? INCOMPLETE.size() : 0);
        expect(wrong, "normales Rezept " + STANDARD_RECIPE, standard, !(create && only));
        expect(wrong, "Fortschritt " + STANDARD_ADVANCEMENT, standardAdvancement, !(create && only));
        expect(wrong, "Spezialrezept " + SPECIAL_RECIPE, special, true);
        expect(wrong, "Kupfernugget-Rezept", nugget, !create);
        summary = String.format(Locale.ROOT, "Create %s, nur Create-Rezepte %s: %d Bridge-Rezepte, %d Zwischen-Items, normales Rezept %s, Fortschritt %s, "
                + "Spezialrezept %s, Kupfernugget %s", create ? "da" : "fehlt", only, bridge, incomplete, standard, standardAdvancement, special, nugget);
        Constants.LOG.info("[Server-Rauchtest] Create-Bridge: {}", summary);
        String combo = ComboGogglesCheck.check(server);
        if (combo != null) {
            wrong.add("Kombibrille: " + combo);
        } else {
            Constants.LOG.info("[Server-Rauchtest] Kombibrille: {}", ComboGogglesCheck.summary());
        }
        if (!wrong.isEmpty()) {
            return String.join("; ", wrong);
        }
        if (!create) {
            result = "";
        }
        return null;
    }

    private static void expect(List<String> wrong, String what, Object actual, Object expected) {
        if (!actual.equals(expected)) {
            wrong.add(what + " " + actual + " statt " + expected);
        }
    }

    static @Nullable String result() {
        return result;
    }

    static void tick(MinecraftServer server, int ticks, @Nullable BlockPos platform) {
        if (result != null || platform == null || ticks < START_TICK) {
            return;
        }
        try {
            if (stage == Stage.LINE) {
                String line = line(server, platform);
                if (line != null) {
                    if (!line.isEmpty()) {
                        result = "Create-Linie: " + line;
                        return;
                    }
                    String stick = FlashStickCheck.run(server, platform.offset(20, 6, 30));
                    if (stick != null) {
                        result = "Flash-Stick in der Werkbank: " + stick;
                        return;
                    }
                    Constants.LOG.info("[Server-Rauchtest] Flash-Stick: {}", FlashStickCheck.summary());
                    stage = Stage.FLASH;
                }
                return;
            }
            if (stage == Stage.FLASH) {
                String flash = flashLine(server, platform);
                if (flash != null) {
                    if (!flash.isEmpty()) {
                        result = "Flash-Linie: " + flash;
                        return;
                    }
                    ItemStack made = flashDrone();
                    stage = Stage.FLASH_FLIGHT;
                    String failed = launch(server, platform, made, "Drohne aus der Flash-Linie (eingestellt und lackiert)");
                    if (failed != null) {
                        finish(failed);
                    }
                    stageStart = ticks;
                }
                return;
            }
            if (stage == Stage.DRONE_LINE) {
                String built = droneLine(server, platform);
                if (built != null) {
                    if (!built.isEmpty()) {
                        result = "Drohnen-Linie: " + built;
                        return;
                    }
                    ItemStack made = droneLineDrone();
                    stage = Stage.DRONE_FLIGHT;
                    String failed = launch(server, platform, made, "Drohne aus der Drohnen-Linie (eigener Bau mit Zubehör, eingestellt und lackiert)");
                    if (failed != null) {
                        finish(failed);
                    }
                    stageStart = ticks;
                }
                return;
            }
            Entity flying = drone;
            if (flying == null) {
                finish("keine Drohne vom Band");
                return;
            }
            maxY = Math.max(maxY, flying.getY());
            if (maxY - startY >= 2.5) {
                Constants.LOG.info("[Server-Rauchtest] Create-Bridge: {} steigt {} m nach {} Ticks", what,
                        String.format(Locale.ROOT, "%.2f", maxY - startY), ticks - stageStart);
                finish("");
            } else if (ticks - stageStart >= LIMIT_TICKS) {
                finish(String.format(Locale.ROOT, "%s steigt nur %.2f m", what, maxY - startY));
            }
        } catch (RuntimeException | ReflectiveOperationException e) {
            Constants.LOG.error("[Server-Rauchtest] Create-Bridge", e);
            finish(e.toString());
        }
    }

    private static @Nullable String line(MinecraftServer server, BlockPos platform) throws ReflectiveOperationException {
        Class<?> check = Class.forName(LINE_CHECK);
        String outcome = (String) check.getMethod("tick", MinecraftServer.class, BlockPos.class).invoke(null, server, platform);
        if (outcome != null) {
            Constants.LOG.info("[Server-Rauchtest] Create-Linie: {}", check.getMethod("summary").invoke(null));
        }
        return outcome;
    }

    private static @Nullable String flashLine(MinecraftServer server, BlockPos platform) throws ReflectiveOperationException {
        Class<?> check = Class.forName(FLASH_CHECK);
        String outcome = (String) check.getMethod("tick", MinecraftServer.class, BlockPos.class, ItemStack.class, ItemStack.class, ItemStack.class, boolean.class)
                .invoke(null, server, platform.offset(24, 6, 16), lineDrone(), FlashStickCheck.template(), FlashStickCheck.stick(), true);
        if (outcome != null) {
            Constants.LOG.info("[Server-Rauchtest] Flash-Linie: {}", check.getMethod("summary").invoke(null));
        }
        return outcome;
    }

    private static @Nullable String droneLine(MinecraftServer server, BlockPos platform) throws ReflectiveOperationException {
        Class<?> check = Class.forName(DRONE_LINE_CHECK);
        String outcome = (String) check.getMethod("tick", MinecraftServer.class, BlockPos.class, boolean.class)
                .invoke(null, server, platform.offset(24, 6, 40), true);
        if (outcome != null) {
            Constants.LOG.info("[Server-Rauchtest] Drohnen-Linie: {}", check.getMethod("summary").invoke(null));
        }
        return outcome;
    }

    private static ItemStack droneLineDrone() throws ReflectiveOperationException {
        return ((ItemStack) Class.forName(DRONE_LINE_CHECK).getMethod("drone").invoke(null)).copy();
    }

    private static ItemStack flashDrone() throws ReflectiveOperationException {
        return ((ItemStack) Class.forName(FLASH_CHECK).getMethod("drone").invoke(null)).copy();
    }

    private static ItemStack lineDrone() throws ReflectiveOperationException {
        return ((ItemStack) Class.forName(LINE_CHECK).getMethod("drone").invoke(null)).copy();
    }

    private static void finish(String outcome) {
        Entity flying = drone;
        if (flying != null) {
            PropwashApi.drones().autonomy().stop(flying);
            flying.discard();
        }
        drone = null;
        ServerPlayer player = pilot;
        if (player != null) {
            TestPilots.leave(player);
        }
        pilot = null;
        if (outcome.isEmpty() && stage == Stage.FLASH_FLIGHT) {
            stage = Stage.DRONE_LINE;
            return;
        }
        result = outcome;
    }

    private static @Nullable String launch(MinecraftServer server, BlockPos platform, ItemStack stack, String label) {
        what = label;
        if (!DroneAssembly.isDrone(stack)) {
            return label + " ist keine Drohne: " + stack;
        }
        ServerLevel level = server.overworld();
        BlockPos ground = platform.offset(0, -1, 2);
        Vec3 click = new Vec3(ground.getX() + 0.5, ground.getY() + 1.0, ground.getZ() + 0.5);
        ServerPlayer player = TestPilots.join(server, level, "PropwashCreate", click.add(0.0, 0.0, 2.0));
        pilot = player;
        Set<UUID> before = new HashSet<>();
        for (DroneView view : PropwashApi.drones().dronesNear(level, click, 2.0, false)) {
            before.add(view.entity().getUUID());
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, new BlockHitResult(click, Direction.UP, ground, false)));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        for (DroneView view : PropwashApi.drones().dronesNear(level, click, 2.0, false)) {
            if (!before.contains(view.entity().getUUID())) {
                drone = view.entity();
            }
        }
        Entity placed = drone;
        if (placed == null) {
            return label + " lässt sich nicht abstellen";
        }
        startY = placed.getY();
        maxY = startY;
        AutonomyResult started = PropwashApi.drones().autonomy().start(placed, player, new Hold(startY + 5.0),
                AutonomyOptions.of(ResourceLocation.fromNamespaceAndPath("propwash_devtest", "create_belt")).maxDuration(Duration.ofSeconds(60)).takeoff(5.0));
        return started == AutonomyResult.STARTED ? null : label + " startet nicht: " + started;
    }

    private enum Stage {
        LINE, FLASH, FLASH_FLIGHT, DRONE_LINE, DRONE_FLIGHT
    }

    private record Hold(double targetY) implements FlightAssist {
        @Override
        public void update(FlightState state, AssistOutput output) {
            output.holdAltitude(this.targetY);
        }
    }
}
