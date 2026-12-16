package de.lardtom.propwash.content;

import java.util.List;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.build.VideoSystem;
import de.lardtom.propwash.build.VideoType;
import de.lardtom.propwash.core.CoreComponents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import de.lardtom.propwash.bp.shim.data.TooltipDisplay;

import java.util.Locale;
import java.util.function.Consumer;

public class FpvGogglesItem extends Item implements Equipable {
    private final VideoSystem system;

    public FpvGogglesItem(VideoSystem system, Item.Properties properties) {
        super(properties);
        this.system = system;
        DispenserBlock.registerBehavior(this, ArmorItem.DISPENSE_ITEM_BEHAVIOR);
    }

    @Override
    public EquipmentSlot getEquipmentSlot() {
        return EquipmentSlot.HEAD;
    }

    @Override
    public Holder<SoundEvent> getEquipSound() {
        return SoundEvents.ARMOR_EQUIP_LEATHER;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return this.swapWithEquipmentSlot(this, level, player, hand);
    }

    public VideoSystem system() {
        return this.system;
    }

    public String helpId() {
        return "goggles_" + this.system.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public Component getName(ItemStack stack) {
        return stack.has(ComboGoggles.CREATE_LENS.get()) ? Component.translatable(this.getDescriptionId() + ".combo") : super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack itemStack, Item.TooltipContext context, List<Component> builderLines, TooltipFlag tooltipFlag) {
        TooltipDisplay display = TooltipDisplay.DEFAULT;
        Consumer<Component> builder = builderLines::add;
        String key = "propwash.content.goggles." + this.system.name().toLowerCase(Locale.ROOT);
        ItemHelp.Builder help = ItemHelp.summary(ItemHelp.PREFIX + this.helpId() + ".summary");
        if (itemStack.has(ComboGoggles.CREATE_LENS.get())) {
            help.status(Component.translatable("propwash.content.goggles.create_lens").withStyle(ChatFormatting.GOLD));
            if (ComboGoggles.createLoaded()) {
                help.useLine(ItemHelp.line("propwash.content.goggles.create_lens.split"));
            }
        } else if (ComboGoggles.createLoaded()) {
            help.useLine(ItemHelp.line("propwash.content.goggles.create_lens.hint"));
        }
        help.what(ItemHelp.PREFIX + "goggles")
                .whatLine(Component.translatable(key + ".description").withStyle(ChatFormatting.DARK_GRAY))
                .use(ItemHelp.PREFIX + "goggles")
                .fits(this::fits)
                .specs(out -> out.accept(Component.translatable("propwash.content.goggles.receives", this.receivedSystems())
                        .withStyle(ChatFormatting.GRAY)))
                .appendTo(builder);
    }

    @Override
    public void inventoryTick(ItemStack itemStack, Level level, Entity owner, int slot, boolean selected) {
        if (level instanceof ServerLevel && itemStack.has(CoreComponents.BOUND_DRONE.get())) {
            itemStack.remove(CoreComponents.BOUND_DRONE.get());
        }
    }

    private void fits(Consumer<Component> out) {
        if (this.system == VideoSystem.CREATIVE) {
            out.accept(ItemHelp.line(ItemHelp.PREFIX + "goggles_creative.fits"));
            out.accept(Component.translatable("propwash.content.goggles.creative_only").withStyle(ChatFormatting.LIGHT_PURPLE));
            return;
        }
        for (VideoType video : VideoType.values()) {
            if (this.system.receives(video.system)) {
                out.accept(Component.translatable("propwash.content.goggles.compatible",
                        Component.translatable(video.translationKey()).withStyle(ChatFormatting.WHITE)).withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private Component receivedSystems() {
        if (this.system == VideoSystem.CREATIVE) {
            return Component.translatable("propwash.content.video_system.all").withStyle(ChatFormatting.WHITE);
        }
        return PartTooltips.videoSystemName(this.system).copy().withStyle(ChatFormatting.WHITE);
    }
}
