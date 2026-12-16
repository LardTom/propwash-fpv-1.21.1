package de.lardtom.propwash.neoforge.bp.content;

import com.mojang.serialization.MapCodec;
import de.lardtom.propwash.Constants;
import de.lardtom.propwash.audio.AudioSounds;
import de.lardtom.propwash.bp.content.flash.FlashSticks;
import de.lardtom.propwash.bp.content.line.DroneLine;
import de.lardtom.propwash.mixin.create.DeployerFakePlayerAccessor;
import de.lardtom.propwash.server.WorldRules;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Optional;

public final class DeployOperation implements Recipe<RecipeInput> {
    public static final ResourceLocation FLASH_ID = Constants.id("deploying/flash_stick");
    public static final ResourceLocation COAT_ID = Constants.id("deploying/paint_order");
    public static final ResourceLocation LINE_ID = Constants.id("deploying/drone_line");
    public static final ResourceLocation SPRAY_ID = Constants.id("deploying/waterproof_spray");
    public static final int PART_COLOR = 0xB4BEC8;
    public static final int SPRAY_COLOR = 0x4FA8E8;
    public static final RecipeType<DeployOperation> TYPE = new RecipeType<>() {
        @Override
        public String toString() {
            return Constants.id("deploy_operation").toString();
        }
    };
    public static final RecipeSerializer<DeployOperation> SERIALIZER = new RecipeSerializer<>() {
        @Override
        public MapCodec<DeployOperation> codec() {
            return MapCodec.unit(() -> {
                throw new UnsupportedOperationException("Einsetzer-Vorgänge werden nicht gespeichert");
            });
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, DeployOperation> streamCodec() {
            return StreamCodec.of((buffer, value) -> {
                throw new UnsupportedOperationException("Einsetzer-Vorgänge werden nicht gesendet");
            }, (RegistryFriendlyByteBuf buffer) -> {
                throw new UnsupportedOperationException("Einsetzer-Vorgänge werden nicht gesendet");
            });
        }
    };

    public enum Kind {
        FLASH,
        COAT,
        PART,
        DRONE,
        ACCESSORY,
        SPRAY
    }

    private final Kind kind;
    private final ItemStack result;
    private final int used;
    private final int color;
    private final BlockEntity deployer;

    private DeployOperation(Kind kind, ItemStack result, int used, int color, BlockEntity deployer) {
        this.kind = kind;
        this.result = result;
        this.used = used;
        this.color = color;
        this.deployer = deployer;
    }

    public static Optional<DeployOperation> find(BlockEntity deployer, ItemStack stack, ItemStack held) {
        if (stack.isEmpty() || held.isEmpty()) {
            return Optional.empty();
        }
        if (FlashSticks.isStick(held)) {
            return FlashSticks.setup(held).flatMap(setup -> FlashSticks.flash(stack, setup))
                    .map(result -> new DeployOperation(Kind.FLASH, result, 0, FlashSticks.LED_FULL, deployer));
        }
        if (held.getItem() instanceof DyeItem dye) {
            int color = dye.getDyeColor().getTextureDiffuseColor();
            return FlashSticks.coat(stack, held).map(coated -> new DeployOperation(Kind.COAT, coated.drone(), coated.used(), color, deployer));
        }
        if (deployer.getLevel() == null) {
            return Optional.empty();
        }
        return DroneLine.deploy(stack, held, WorldRules.partCompatibility(deployer.getLevel())).map(step -> new DeployOperation(
                switch (step.kind()) {
                    case PART -> Kind.PART;
                    case DRONE -> Kind.DRONE;
                    case ACCESSORY -> Kind.ACCESSORY;
                    case SPRAY -> Kind.SPRAY;
                }, step.result(), step.used(), color(step.kind()), deployer));
    }

    private static int color(DroneLine.Kind kind) {
        return switch (kind) {
            case PART -> PART_COLOR;
            case SPRAY -> SPRAY_COLOR;
            case DRONE, ACCESSORY -> FlashSticks.LED_FULL;
        };
    }

    public ResourceLocation id() {
        return switch (this.kind) {
            case FLASH -> FLASH_ID;
            case COAT -> COAT_ID;
            case PART, DRONE, ACCESSORY -> LINE_ID;
            case SPRAY -> SPRAY_ID;
        };
    }

    public Kind kind() {
        return this.kind;
    }

    public boolean flash() {
        return this.kind == Kind.FLASH;
    }

    public int used() {
        return this.used;
    }

    public static boolean keepHeld(boolean keepHeld, Recipe<?> recipe, ItemStack held) {
        if (!(recipe instanceof DeployOperation operation)) {
            return keepHeld;
        }
        operation.finish(held);
        return true;
    }

    private void finish(ItemStack held) {
        if (this.kind == Kind.SPRAY) {
            DroneLine.useSpray(held);
        } else {
            held.shrink(this.used);
        }
        if (CreateDeploying.player(this.deployer) instanceof DeployerFakePlayerAccessor player) {
            player.propwash$setSpawnedItemEffects(null);
        }
        if (!(this.deployer.getLevel() instanceof ServerLevel level)) {
            return;
        }
        Direction facing = this.deployer.getBlockState().getOptionalValue(BlockStateProperties.FACING).orElse(Direction.DOWN);
        BlockPos target = this.deployer.getBlockPos().relative(facing, 2);
        Vec3 at = Vec3.atBottomCenterOf(target).add(0.0, 0.85, 0.0);
        Vector3f rgb = new Vector3f((this.color >> 16 & 0xFF) / 255.0F, (this.color >> 8 & 0xFF) / 255.0F, (this.color & 0xFF) / 255.0F);
        int count = switch (this.kind) {
            case FLASH -> 10;
            case COAT -> 6 + 4 * this.used;
            case PART, ACCESSORY -> 4 + 2 * this.used;
            case DRONE, SPRAY -> 16;
        };
        level.sendParticles(new DustParticleOptions(rgb, this.kind == Kind.COAT ? 0.8F : 0.6F), at.x, at.y, at.z, count, 0.18, 0.06, 0.18, 0.0);
        switch (this.kind) {
            case FLASH -> level.playSound(null, target, AudioSounds.BEEP_ARM.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
            case COAT -> level.playSound(null, target, SoundEvents.DYE_USE, SoundSource.BLOCKS, 0.6F, 1.1F);
            case PART, ACCESSORY -> level.playSound(null, target, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 0.6F, 1.2F);
            case DRONE -> level.playSound(null, target, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.8F, 1.1F);
            case SPRAY -> level.playSound(null, target, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.5F, 1.6F);
        }
    }

    @Override
    public boolean matches(RecipeInput input, Level level) {
        return true;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return this.result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return this.result;
    }

    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public RecipeType<?> getType() {
        return TYPE;
    }
}
