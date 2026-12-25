package com.example;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

// The strike timeline (ticks, 20 per second), same as the datapack:
//  0-39   charge: rings shrink above the target, sounds
//  40     impact: explosions (one big one and four smaller ones around)
//  40-70  beam: a vertical plasma column rises from the ground
//  41-55  eight shockwave rings expand outward
//  45,55,65 burn: living things within 8 blocks take 8 magic damage
//  71-110 aftermath: sparks, reverse portal particles and light smoke
//  111    done
public final class PlasmaStrike {

	private static final int COOLDOWN_TICKS = 120;
	private static final Map<UUID, Integer> COOLDOWN = new HashMap<>();

	private static class Strike {
		final ServerLevel level;
		final Vec3 spot;
		final ServerPlayer owner;
		int age = 0;

		Strike(ServerLevel level, Vec3 spot, ServerPlayer owner) {
			this.level = level;
			this.spot = spot;
			this.owner = owner;
		}
	}

	private static final List<Strike> ACTIVE = new ArrayList<>();

	private PlasmaStrike() {}

	public static int cooldown(ServerPlayer p) {
		return COOLDOWN.getOrDefault(p.getUUID(), 0);
	}

	public static void start(ServerLevel level, Vec3 spot, ServerPlayer owner) {
		COOLDOWN.put(owner.getUUID(), COOLDOWN_TICKS);
		ACTIVE.add(new Strike(level, spot, owner));
	}

	public static void tick(MinecraftServer server) {
		// cooldowns count down every tick
		Iterator<Map.Entry<UUID, Integer>> cd = COOLDOWN.entrySet().iterator();
		while (cd.hasNext()) {
			Map.Entry<UUID, Integer> e = cd.next();
			int left = e.getValue() - 1;
			if (left <= 0) cd.remove(); else e.setValue(left);
		}

		Iterator<Strike> it = ACTIVE.iterator();
		while (it.hasNext()) {
			Strike s = it.next();
			s.age++;
			run(s);
			if (s.age >= 111) it.remove();
		}
	}

	private static void run(Strike s) {
		int age = s.age;
		if (age <= 39) charge(s);
		if (age == 40) impact(s);
		if (age >= 40 && age <= 70) beam(s);
		if (age >= 41 && age <= 55 && (age - 41) % 2 == 0) {
			wave(s, 3.0 + (age - 41));              // rings grow outward: radius 3, 5, 7 ... 17
		}
		if (age == 45 || age == 55 || age == 65) burn(s);
		if (age >= 71 && age <= 110) aftermath(s);
	}

	private static void charge(Strike s) {
		// the ring shrinks as the charge builds
		double r = s.age <= 13 ? 8.0 : (s.age <= 26 ? 5.0 : 3.0);
		ring(s, r, 0x33E6FF, 2.0f, 12);
		for (int i = 1; i <= 8; i++) {
			s.level.sendParticles(ParticleTypes.END_ROD, s.spot.x, s.spot.y + i * 4.0, s.spot.z, 2, 0.1, 0.1, 0.1, 0.0);
		}
		if (s.age == 1) s.level.playSound(null, s.spot.x, s.spot.y, s.spot.z, SoundEvents.BEACON_ACTIVATE, SoundSource.MASTER, 8.0f, 1.5f);
		if (s.age == 6) s.level.playSound(null, s.spot.x, s.spot.y, s.spot.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.MASTER, 8.0f, 1.0f);
		if (s.age == 14 || s.age == 27) s.level.playSound(null, s.spot.x, s.spot.y, s.spot.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 8.0f, s.age == 14 ? 1.0f : 1.6f);
	}

	private static void impact(Strike s) {
		Vec3 p = s.spot;
		// one big blast at the ground, four smaller ones around it
		s.level.explode(null, p.x, p.y - 1, p.z, 7.0f, Level.ExplosionInteraction.TNT);
		s.level.explode(null, p.x + 4, p.y, p.z, 4.0f, Level.ExplosionInteraction.TNT);
		s.level.explode(null, p.x - 4, p.y, p.z, 4.0f, Level.ExplosionInteraction.TNT);
		s.level.explode(null, p.x, p.y, p.z + 4, 4.0f, Level.ExplosionInteraction.TNT);
		s.level.explode(null, p.x, p.y, p.z - 4, 4.0f, Level.ExplosionInteraction.TNT);

		s.level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1, p.z, 8, 3.0, 1.0, 3.0, 0.0);
		s.level.sendParticles(ParticleTypes.SONIC_BOOM, p.x, p.y + 2, p.z, 1, 0, 0, 0, 0);
		s.level.sendParticles(ParticleTypes.END_ROD, p.x, p.y + 1, p.z, 200, 0, 0, 0, 1.2);
		s.level.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.MASTER, 10.0f, 0.6f);
		s.level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.MASTER, 10.0f, 1.2f);
		s.level.playSound(null, p.x, p.y, p.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.MASTER, 10.0f, 0.8f);
	}

	private static void beam(Strike s) {
		Vec3 p = s.spot;
		DustParticleOptions cyan = new DustParticleOptions(0xCCFFFF, 4.0f);
		DustParticleOptions purple = new DustParticleOptions(0xA033FF, 4.0f);
		for (int h = 0; h <= 63; h += 3) {
			double y = p.y - 1 + h;
			s.level.sendParticles(cyan, p.x, y, p.z, 5, 0.35, 1.0, 0.35, 0.0);
			s.level.sendParticles(purple, p.x, y, p.z, 4, 1.2, 1.0, 1.2, 0.0);
		}
		if (s.age == 40) {
			s.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y + 1, p.z, 40, 1.5, 1.5, 1.5, 0.6);
		}
		s.level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.x, p.y + 0.5, p.z, 15, 2.0, 0.3, 2.0, 0.1);
		if (s.age == 48) s.level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.MASTER, 8.0f, 1.4f);
		if (s.age == 58) s.level.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.MASTER, 8.0f, 1.8f);
	}

	// One shockwave ring on the ground
	private static void wave(Strike s, double radius) {
		int index = (int) Math.round((radius - 3.0) / 2.0);       // 0..7
		int color = index < 4 ? 0x33E6FF : 0xA033FF;
		ring(s, radius, color, 2.5f, 24);
	}

	private static void ring(Strike s, double radius, int color, float scale, int points) {
		DustParticleOptions dust = new DustParticleOptions(color, scale);
		for (int i = 0; i < points; i++) {
			double a = i * 2 * Math.PI / points;
			double x = s.spot.x + Math.cos(a) * radius;
			double z = s.spot.z + Math.sin(a) * radius;
			s.level.sendParticles(dust, x, s.spot.y + 0.3, z, 1, 0, 0, 0, 0);
		}
	}

	// Damages living things within 8 blocks of the strike
	private static void burn(Strike s) {
		AABB box = new AABB(s.spot.x - 8, s.spot.y - 8, s.spot.z - 8, s.spot.x + 8, s.spot.y + 8, s.spot.z + 8);
		for (LivingEntity e : s.level.getEntitiesOfClass(LivingEntity.class, box)) {
			if (e.distanceToSqr(s.spot) <= 64.0) {
				e.hurt(s.level.damageSources().magic(), 8.0f);
			}
		}
	}

	private static void aftermath(Strike s) {
		Vec3 p = s.spot;
		s.level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y - 1, p.z, 12, 4.0, 1.5, 4.0, 0.1);
		s.level.sendParticles(ParticleTypes.REVERSE_PORTAL, p.x, p.y - 1, p.z, 20, 3.0, 1.0, 3.0, 0.05);
		s.level.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y - 2, p.z, 4, 3.0, 1.0, 3.0, 0.01);
		if (s.age == 71) s.level.playSound(null, p.x, p.y, p.z, SoundEvents.BEACON_DEACTIVATE, SoundSource.MASTER, 8.0f, 0.7f);
	}
}
