package com.thaumaturgicbases.block;

import net.minecraft.world.ItemInteractionResult;
import com.leclowndu93150.thaumaturge.api.capability.KnowledgeAccess;
import com.mojang.serialization.MapCodec;
import com.thaumaturgicbases.TBDevices;
import com.thaumaturgicbases.TBRegistry;
import com.thaumaturgicbases.ThaumaturgicBases;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * TB's Entity Deconstructor: a plate that hurts whatever stands on it and teaches the player who last clicked it
 * (TB.EntityDec). With {@code entity_deconstructor_adv} researched, primal crystal blocks can be fed to it; all six
 * make it work faster, reach farther, and also break down dropped items (TB.EntityDecAdv).
 */
public class DeconstructorBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 5, 16);
    /** One property per primal crystal fitted, in the block entity's bit order (TBRegistry.CRYSTALS 0-5); each shows its crystal. */
    public static final BooleanProperty[] CRYSTALS = TBRegistry.CRYSTALS.subList(0, 6).stream()
            .map(BooleanProperty::create).toArray(BooleanProperty[]::new);

    public DeconstructorBlock(Properties props) {
        super(props);
        BlockState state = stateDefinition.any();
        for (BooleanProperty p : CRYSTALS) state = state.setValue(p, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRYSTALS);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new DeconstructorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, TBDevices.DECONSTRUCTOR_BE.get(), DeconstructorBlockEntity::tick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof DeconstructorBlockEntity d)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) {
            if (KnowledgeAccess.of(player).isResearchComplete(ThaumaturgicBases.id("entity_deconstructor_adv")) && d.addCrystal(stack)) {
                stack.consume(1, player);
            }
            d.setOwner(player);
            player.sendSystemMessage(Component.translatable("thaumaturgicbases.deconstructor_linked").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC));
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof DeconstructorBlockEntity d) {
            d.dropCrystals(level, pos);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    // 1.21.1 BaseEntityBlock defaults to INVISIBLE; the block model must draw.
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
