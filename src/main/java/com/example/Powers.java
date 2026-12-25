package com.example;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class Powers {
	private static final List<BooleanSupplier> ACTIVE = new ArrayList<>();

	public static void tick() { ACTIVE.removeIf(BooleanSupplier::getAsBoolean); }

	public static void stop() { ACTIVE.clear(); }

	public static void use(ServerPlayer player, Power power) {
		ServerLevel level = player.level();
		if (power == Power.STOP) {
			stop();
			level.getEntitiesOfClass(PrimedTnt.class, player.getBoundingBox().inflate(200), e -> true).forEach(Entity::discard);
			player.sendOverlayMessage(Component.literal("All powers stopped"));
			return;
		}
		if (ACTIVE.size() >= 5) {
			player.sendOverlayMessage(Component.literal("Too many powers! Press STOP"));
			return;
		}
		Vec3 aim = player.pick(power == Power.BLACK_HOLE ? 28 : 100, 1.0F, false).getLocation();
		BlockPos target = BlockPos.containing(aim);
		switch (power) {
			case BLACK_HOLE -> blackHole(level, aim.add(0, 6, 0));
			case DESTROY_WORLD -> destroyWorld(level, player.blockPosition());
			case NUKE -> nuke(level, target);
			case METEORS -> meteors(level, target);
			case TORNADO -> tornado(level, aim, player.getLookAngle().multiply(1, 0, 1).normalize());
			case LIGHTNING -> lightning(level, target);
			case TNT_RAIN -> tntRain(player, level, aim);
			case BEDROCK_HOLE -> dig(level, target, 9, target.getY() + 10, level.getMinY());
			case FLATTEN -> {
				BlockPos feet = player.blockPosition();
				dig(level, feet, 32, feet.getY() + 48, feet.getY());
			}
			case KILL_MOBS -> level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(128), m -> true)
					.forEach(m -> m.kill(level));
			default -> { }
		}
		player.sendOverlayMessage(Component.literal(power.label + "!"));
	}

	private static void run(int ticks, IntConsumer action) {
		int[] age = {0};
		ACTIVE.add(() -> {
			action.accept(age[0]);
			return ++age[0] >= ticks;
		});
	}

	// Bedrock and other unbreakable blocks stay
	private static boolean canBreak(ServerLevel level, BlockPos pos) {
		if (!level.isLoaded(pos)) return false;
		BlockState state = level.getBlockState(pos);
		return !state.isAir() && state.getDestroySpeed(level, pos) >= 0;
	}

	private static boolean erase(ServerLevel level, BlockPos pos) {
		if (!canBreak(level, pos)) return false;
		level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		return true;
	}

	private static void disc(ServerLevel level, BlockPos center, int dy, int radius) {
		for (int x = -radius; x <= radius; x++) {
			for (int z = -radius; z <= radius; z++) {
				if (x * x + dy * dy + z * z <= radius * radius) erase(level, center.offset(x, dy, z));
			}
		}
	}

	private static void boom(ServerLevel level, double x, double y, double z, float size) {
		level.explode(null, x, y, z, size, true, Level.ExplosionInteraction.TNT);
	}

	private static int top(ServerLevel level, int x, int z) {
		return level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
	}

	private static void blackHole(ServerLevel level, Vec3 c) {
		RandomSource random = level.getRandom();
		run(240, age -> {
			double radius = Math.min(18, 4 + age * 0.1);
			for (int i = 0; i < 300; i++) {
				BlockPos p = BlockPos.containing(c.x + (random.nextDouble() * 2 - 1) * radius,
						c.y + (random.nextDouble() * 2 - 1) * radius, c.z + (random.nextDouble() * 2 - 1) * radius);
				if (Vec3.atCenterOf(p).distanceToSqr(c) > radius * radius || !canBreak(level, p)) continue;
				if (i % 40 == 0) FallingBlockEntity.fall(level, p, level.getBlockState(p)).setNoGravity(true);
				else erase(level, p);
			}
			for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(c, c).inflate(radius * 1.5), e -> !(e instanceof Player))) {
				Vec3 pull = c.subtract(e.position());
				if (pull.lengthSqr() < 6) e.discard();
				else e.setDeltaMovement(e.getDeltaMovement().scale(0.9).add(pull.normalize().scale(0.25)));
			}
			level.sendParticles(ParticleTypes.SQUID_INK, c.x, c.y, c.z, 60, 0.7, 0.7, 0.7, 0.02);
			level.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 150, 0.2, 0.2, 0.2, 4.0);
		});
	}

	// Eats everything up to 128 blocks away. You stay on a small island.
	private static void destroyWorld(ServerLevel level, BlockPos origin) {
		List<int[]> columns = new ArrayList<>();
		for (int x = -128; x <= 128; x++) {
			for (int z = -128; z <= 128; z++) {
				int d = x * x + z * z;
				if (d > 36 && d <= 128 * 128) columns.add(new int[] {x, z});
			}
		}
		columns.sort(Comparator.comparingInt((int[] c) -> c[0] * c[0] + c[1] * c[1]));
		int[] index = {0};
		ACTIVE.add(() -> {
			int changed = 0;
			for (int n = 0; n < 200 && changed < 4000 && index[0] < columns.size(); n++) {
				int[] c = columns.get(index[0]++);
				int x = origin.getX() + c[0], z = origin.getZ() + c[1];
				if (!level.hasChunk(x >> 4, z >> 4)) continue;
				for (int y = top(level, x, z) - 1; y >= level.getMinY(); y--) {
					if (erase(level, new BlockPos(x, y, z))) changed++;
				}
			}
			return index[0] >= columns.size();
		});
	}

	private static void nuke(ServerLevel level, BlockPos c) {
		boom(level, c.getX(), c.getY(), c.getZ(), 16);
		run(23, age -> {
			disc(level, c, 22 - age * 2, 22);
			disc(level, c, 21 - age * 2, 22);
			level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.getX(), c.getY(), c.getZ(), 3, 10, 5, 10, 0);
		});
	}

	private static void meteors(ServerLevel level, BlockPos target) {
		RandomSource random = level.getRandom();
		List<FallingBlockEntity> flying = new ArrayList<>();
		run(260, age -> {
			if (age < 160 && age % 4 == 0) {
				BlockPos sky = target.offset(random.nextInt(41) - 20, 40, random.nextInt(41) - 20);
				flying.add(FallingBlockEntity.fall(level, sky, Blocks.MAGMA_BLOCK.defaultBlockState()));
			}
			flying.removeIf(m -> {
				level.sendParticles(ParticleTypes.FLAME, m.getX(), m.getY() + 1, m.getZ(), 10, 0.3, 0.6, 0.3, 0.02);
				if (!m.isRemoved()) return false;
				boom(level, m.getX(), m.getY(), m.getZ(), 6);
				return true;
			});
		});
	}

	private static void tornado(ServerLevel level, Vec3 start, Vec3 direction) {
		RandomSource random = level.getRandom();
		run(300, age -> {
			Vec3 c = start.add(direction.scale(age * 0.2));
			for (int i = 0; i < 6; i++) {
				int x = (int) Math.floor(c.x) + random.nextInt(9) - 4;
				int z = (int) Math.floor(c.z) + random.nextInt(9) - 4;
				BlockPos p = new BlockPos(x, top(level, x, z) - 1, z);
				if (canBreak(level, p)) FallingBlockEntity.fall(level, p, level.getBlockState(p));
			}
			for (Entity e : level.getEntitiesOfClass(Entity.class, new AABB(c, c).inflate(8, 30, 8), e -> !(e instanceof Player))) {
				Vec3 in = new Vec3(c.x - e.getX(), 0, c.z - e.getZ());
				Vec3 spin = new Vec3(-in.z, 0, in.x).normalize().scale(0.6);
				e.setDeltaMovement(spin.add(in.scale(0.1)).add(0, 0.25, 0));
			}
			for (int h = 0; h < 24; h += 2) {
				level.sendParticles(ParticleTypes.CLOUD, c.x, c.y + h, c.z, 6, 0.5 + h * 0.15, 0.3, 0.5 + h * 0.15, 0.01);
			}
		});
	}

	private static void lightning(ServerLevel level, BlockPos target) {
		RandomSource random = level.getRandom();
		run(160, age -> {
			if (age % 3 != 0) return;
			int x = target.getX() + random.nextInt(31) - 15;
			int z = target.getZ() + random.nextInt(31) - 15;
			BlockPos p = new BlockPos(x, top(level, x, z), z);
			EntityTypes.LIGHTNING_BOLT.spawn(level, p, EntitySpawnReason.TRIGGERED);
			boom(level, x, p.getY(), z, 3);
		});
	}

	private static void tntRain(ServerPlayer player, ServerLevel level, Vec3 target) {
		RandomSource random = level.getRandom();
		run(80, age -> {
			PrimedTnt tnt = new PrimedTnt(level, target.x + random.nextInt(25) - 12, target.y + 30,
					target.z + random.nextInt(25) - 12, player);
			tnt.setFuse(60 + random.nextInt(20));
			level.addFreshEntity(tnt);
		});
	}

	private static void dig(ServerLevel level, BlockPos center, int radius, int fromY, int toY) {
		int[] y = {fromY};
		ACTIVE.add(() -> {
			for (int i = 0; i < 3 && y[0] >= toY; i++) disc(level, center.atY(y[0]--), 0, radius);
			return y[0] < toY;
		});
	}
}
