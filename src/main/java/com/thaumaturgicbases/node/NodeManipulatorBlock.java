package com.thaumaturgicbases.node;

import net.minecraft.world.ItemInteractionResult;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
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
 * TB BlockNodeManipulator: sits on top of an aura node. Right-click with a node focus to put it in (TB stored the focus
 * as block metadata), with an empty hand to take it out; the focus drops when the block breaks.
 */
public class NodeManipulatorBlock extends BaseEntityBlock {
    public static final BooleanProperty HAS_FOCUS = BooleanProperty.create("has_focus");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public NodeManipulatorBlock(Properties props) {
        super(props);
        registerDefaultState(defaultBlockState().setValue(HAS_FOCUS, false));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof NodeManipulatorBlockEntity be) be.dropFocus(pos);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return MapCodec.unit(this);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HAS_FOCUS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NodeManipulatorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, TBNodes.NODE_MANIPULATOR_BE.get(), NodeManipulatorBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof NodeFocusItem) || !(level.getBlockEntity(pos) instanceof NodeManipulatorBlockEntity be)
                || state.getValue(HAS_FOCUS)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide()) be.setFocus(stack.split(1));
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NodeManipulatorBlockEntity be) || !state.getValue(HAS_FOCUS)) return InteractionResult.PASS;
        if (!level.isClientSide()) player.getInventory().placeItemBackInInventory(be.takeFocus());
        return InteractionResult.SUCCESS;
    }

    // 1.21.1 BaseEntityBlock defaults to INVISIBLE; the block model must draw.
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }
}
