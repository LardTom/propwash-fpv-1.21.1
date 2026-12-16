package de.lardtom.propwash.neoforge.bp.content;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.content.line.DroneLine;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import org.jspecify.annotations.Nullable;

public final class CreateDeploying {
    public static final String SEARCH_EVENT = "com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent";
    public static final String DEPLOYER = "com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity";
    public static final int PRIORITY = 150;
    private static @Nullable MethodHandle blockEntity;
    private static @Nullable MethodHandle inventory;
    private static @Nullable MethodHandle addRecipe;
    private static @Nullable MethodHandle player;
    private static volatile boolean hooked;

    private CreateDeploying() {
    }

    public static boolean hooked() {
        return hooked;
    }

    static void hook() {
        try {
            Class<? extends Event> type = Class.forName(SEARCH_EVENT, true, CreateDeploying.class.getClassLoader()).asSubclass(Event.class);
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();
            blockEntity = lookup.unreflect(type.getMethod("getBlockEntity")).asType(MethodType.methodType(BlockEntity.class, Event.class));
            inventory = lookup.unreflect(type.getMethod("getInventory")).asType(MethodType.methodType(RecipeWrapper.class, Event.class));
            addRecipe = lookup.unreflect(type.getMethod("addRecipe", Supplier.class, int.class))
                    .asType(MethodType.methodType(void.class, Event.class, Supplier.class, int.class));
            player = lookup.unreflect(Class.forName(DEPLOYER, true, CreateDeploying.class.getClassLoader()).getMethod("getPlayer"))
                    .asType(MethodType.methodType(Object.class, BlockEntity.class));
            listen(type);
            hooked = true;
            Constants.LOG.info("Create: Drohnen-Linie, Flash-Stick und Farb-Einsetzer angemeldet");
        } catch (ReflectiveOperationException | RuntimeException e) {
            Constants.LOG.error("Create: Einsetzer-Haken {} nicht anmeldbar", SEARCH_EVENT, e);
        }
    }

    static @Nullable Object player(BlockEntity deployer) {
        MethodHandle handle = player;
        if (handle == null) {
            return null;
        }
        try {
            return (Object) handle.invokeExact(deployer);
        } catch (Throwable e) {
            return null;
        }
    }

    private static <T extends Event> void listen(Class<T> type) {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, type, CreateDeploying::onSearch);
    }

    private static void onSearch(Event event) {
        MethodHandle entity = blockEntity;
        MethodHandle wrapper = inventory;
        MethodHandle add = addRecipe;
        if (entity == null || wrapper == null || add == null) {
            return;
        }
        try {
            RecipeWrapper input = (RecipeWrapper) wrapper.invokeExact(event);
            ItemStack stack = input.getItem(0);
            ItemStack held = input.getItem(1);
            if (stack.isEmpty() || held.isEmpty() || !DroneLine.candidate(stack)) {
                return;
            }
            BlockEntity deployer = (BlockEntity) entity.invokeExact(event);
            Supplier<Optional<RecipeHolder<DeployOperation>>> recipe = () -> DeployOperation.find(deployer, stack, held)
                    .map(operation -> new RecipeHolder<>(operation.id(), operation));
            add.invokeExact(event, (Supplier) recipe, PRIORITY);
        } catch (Throwable e) {
            Constants.LOG.error("Create: Einsetzer-Suche für Flash-Stick und Farbe fehlgeschlagen", e);
        }
    }
}
