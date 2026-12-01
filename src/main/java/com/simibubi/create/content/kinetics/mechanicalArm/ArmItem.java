package com.simibubi.create.content.kinetics.mechanicalArm;

import com.simibubi.create.foundation.item.BlockEntityPlacementItem;
import net.createmod.catnip.platform.CatnipServices;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class ArmItem extends BlockItem implements BlockEntityPlacementItem {

	public ArmItem(Block p_i48527_1_, Properties p_i48527_2_) {
		super(p_i48527_1_, p_i48527_2_);
	}

	@Override
	public InteractionResult useOn(UseOnContext ctx) {
		Level world = ctx.getLevel();
		BlockPos pos = ctx.getClickedPos();
		if (ArmInteractionPoint.isInteractable(world, pos, world.getBlockState(pos))) {
			if (world.isClientSide())
				ArmInteractionPointHandler.selectPoint(world, ctx.getPlayer(), pos);
			return InteractionResult.SUCCESS;
		}
		return super.useOn(ctx);
	}

	public boolean updateCustomBlockEntityTag(BlockPos pos, Level world, Player player, ItemStack p_195943_4_,
		BlockState p_195943_5_) {
		if (!world.isClientSide() && player instanceof ServerPlayer sp)
			CatnipServices.NETWORK.sendToClient(sp, new ArmPlacementPacket.ClientBoundRequest(pos));
		return net.minecraft.world.item.BlockItem.updateCustomBlockEntityTag(world, player, pos, p_195943_4_);
	}

	public boolean canAttackBlock(BlockState state, Level world, BlockPos pos, Player p_195938_4_) {
		return !ArmInteractionPoint.isInteractable(world, pos, state);
	}

}
