package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.line.DroneLine;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * Create-Bridge (Backport-Plan Kapitel 4), nur NeoForge: registriert die Bedingung {@code propwash:standard_recipes}
 * und, nur wenn Create geladen ist, die fünf Transitional Items der Sequenced-Assembly-Linien. Die Rezepte selbst
 * liegen als Daten unter {@code data/propwash/recipe/create} (erzeugt von {@code tools/create-bridge}).
 */
@EventBusSubscriber(modid = Constants.MOD_ID)
public final class CreateBridge {
    public static final String CREATE = "create";

    /** Wie {@code transitional} in {@code tools/create-bridge/tree.json}; {@code create_bridge.py --check} vergleicht. */
    public static final List<String> INCOMPLETE = List.of(
            "incomplete_motor", "incomplete_stack", "incomplete_video", "incomplete_battery", "incomplete_drone");
    public static final String GOGGLES_ITEM = "com.simibubi.create.content.equipment.goggles.GogglesItem";
    private static volatile boolean gogglesHooked;

    private CreateBridge() {
    }

    public static boolean createLoaded() {
        return ModList.get().isLoaded(CREATE);
    }

    public static boolean gogglesHooked() {
        return gogglesHooked;
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        event.register(NeoForgeRegistries.Keys.CONDITION_CODECS,
                helper -> helper.register(Constants.id(StandardRecipesCondition.NAME), StandardRecipesCondition.CODEC));
        event.register(Registries.RECIPE_SERIALIZER, helper -> helper.register(Constants.id(ComboGogglesRecipe.NAME), ComboGogglesRecipe.SERIALIZER));
        // Ohne Create gibt es die Items nicht (kein Kreativ-Tab, kein JEI, kein /give). Create ist auf Server und
        // Client Pflicht, die Registries passen also zusammen (4.4).
        if (createLoaded()) {
            event.register(Registries.ITEM, helper -> {
                INCOMPLETE.forEach(id -> helper.register(Constants.id(id), Constants.id(id).equals(DroneLine.WORKPIECE)
                        ? new DroneWorkpieceItem(new Item.Properties().stacksTo(1)) : new Item(new Item.Properties().stacksTo(1))));
                helper.register(FlashSticks.ID, new FlashStickItem(new Item.Properties().stacksTo(1)));
            });
        }
    }

    @SubscribeEvent
    static void setup(FMLCommonSetupEvent event) {
        if (createLoaded()) {
            event.enqueueWork(CreateBridge::hookGoggles);
            event.enqueueWork(CreateDeploying::hook);
        }
    }

    private static void hookGoggles() {
        try {
            Class<?> goggles = Class.forName(GOGGLES_ITEM, true, CreateBridge.class.getClassLoader());
            MethodHandle add = MethodHandles.publicLookup().findStatic(goggles, "addIsWearingPredicate",
                    MethodType.methodType(void.class, Predicate.class));
            Predicate<Player> wearing = ComboGoggles::wearsLens;
            add.invoke(wearing);
            gogglesHooked = true;
            Constants.LOG.info("Create: Kombibrille als Ingenieursbrille angemeldet");
        } catch (Throwable e) {
            Constants.LOG.error("Create: Kombibrille nicht als Ingenieursbrille anmeldbar ({})", GOGGLES_ITEM, e);
        }
    }
}
