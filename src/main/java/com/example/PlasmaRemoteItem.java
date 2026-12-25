package com.example;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

// Right-click to fire a plasma strike at the first solid block in front of you (up to 150 blocks).
public class PlasmaRemoteItem extends Item {

	private static final double RANGE = 150.0;
	private static final double STEP = 0.5;

	public PlasmaRemoteItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
			return InteractionResult.SUCCESS;
		}

		if (PlasmaStrike.cooldown(sp) > 0) {
			sp.displayClientMessage(Component.literal("Plasma is recharging..."), true);
			return InteractionResult.SUCCESS;
		}

		BlockPos hitBlock = findTarget(sp, sl);
		if (hitBlock == null) {
			sp.displayClientMessage(Component.literal("No target - aim at a block"), true);
			sl.playSound(null, sp.blockPosition(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 1.0f, 1.0f);
			return InteractionResult.SUCCESS;
		}

		// The strike lands on top of the block that was hit
		Vec3 spot = new Vec3(hitBlock.getX() + 0.5, hitBlock.getY() + 1.0, hitBlock.getZ() + 0.5);

		// Survival players cannot fire too close to themselves
		if (!sp.isCreative() && sp.position().distanceTo(spot) <= 16.0) {
			sp.displayClientMessage(Component.literal("Too close! Aim farther away"), true);
			return InteractionResult.SUCCESS;
		}

		PlasmaStrike.start(sl, spot, sp);
		sp.displayClientMessage(Component.literal("Plasma strike incoming!"), true);
		sl.playSound(null, sp.blockPosition(), SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS, 1.0f, 2.0f);
		return InteractionResult.SUCCESS;
	}

	// Walks along the look direction; passable blocks (air, grass, flowers, snow...) are ignored
	private static BlockPos findTarget(ServerPlayer player, ServerLevel level) {
		Vec3 eye = player.getEyePosition();
		Vec3 look = player.getLookAngle();
		for (double d = STEP; d <= RANGE; d += STEP) {
			Vec3 p = eye.add(look.scale(d));
			BlockPos bp = BlockPos.containing(p);
			BlockState state = level.getBlockState(bp);
			if (!isPassable(state)) {
				return bp;
			}
		}
		return null;
	}

	private static boolean isPassable(BlockState s) {
		return s.isAir()
				|| s.is(Blocks.SHORT_GRASS) || s.is(Blocks.TALL_GRASS) || s.is(Blocks.FERN)
				|| s.is(Blocks.LARGE_FERN) || s.is(Blocks.SNOW) || s.is(Blocks.DEAD_BUSH)
				|| s.is(BlockTags.SMALL_FLOWERS);
	}
}
