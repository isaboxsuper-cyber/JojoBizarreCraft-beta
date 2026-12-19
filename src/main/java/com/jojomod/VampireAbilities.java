package com.jojomod;

import com.jojomod.data.JojoData;
import com.jojomod.entity.VampireMobs;
import com.jojomod.util.Combat;
import com.jojomod.util.Cooldowns;
import com.jojomod.util.Scheduler;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class VampireAbilities {
    private VampireAbilities() {}

    private static boolean hasBlood(ServerPlayer p, JojoData d, int cost) {
        if (p.isCreative() || d.blood >= cost) return true;
        Combat.msg(p, "not_enough_blood");
        return false;
    }

    private static void spend(ServerPlayer p, JojoData d, int cost) {
        if (!p.isCreative()) d.blood -= cost;
    }

    public static void run(ServerPlayer p, String key) {
        JojoData d = p.getData(ModAttachments.JOJO);
        ServerLevel lvl = (ServerLevel) p.level();

        switch (key) {
            case "drain" -> {
                LivingEntity t = Combat.target(p, 4);
                if (t == null) { Combat.msg(p, "no_victim"); return; }
                if (!Combat.hasBlood(t)) { Combat.msg(p, "no_blood"); return; }
                if (!Cooldowns.ready(p, "vampire.drain", 40)) return;
                Combat.shout(p, "vampire.drain");
                Combat.hit(p, t, 6.0F);
                int gain = t instanceof ServerPlayer ? 8 : t instanceof AbstractVillager ? 6 : 4;
                if (com.jojomod.item.BloodItems.fillVial(p)) {
                    // com a garrafa vazia na mao esquerda o sangue vai para o frasco
                    lvl.playSound(null, p.blockPosition(), SoundEvents.BOTTLE_FILL, SoundSource.PLAYERS, 1.0F, 0.8F);
                    Combat.msg(p, "vial_filled");
                } else {
                    Combat.addBlood(p, gain);
                    p.heal(4.0F);
                    Combat.msg(p, "blood_gain", gain);
                }
                lvl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, t.getX(), t.getY() + 1.2, t.getZ(), 12, 0.3, 0.4, 0.3, 0.1);
                lvl.playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
            case "eyes" -> {
                if (!hasBlood(p, d, 2) || !Cooldowns.ready(p, "vampire.eyes", 200)) return;
                spend(p, d, 2);
                Combat.shout(p, "vampire.eyes");
                LivingEntity first = Combat.target(p, 24);
                lvl.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.5F, 1.8F);
                if (first == null) {
                    Combat.line(p, ParticleTypes.SOUL_FIRE_FLAME, 24);
                    return;
                }
                Vec3 from = p.getEyePosition();
                Vec3 hitPos = first.getBoundingBox().getCenter();
                Combat.lineBetween(lvl, from, hitPos, ParticleTypes.SOUL_FIRE_FLAME);
                Combat.hit(p, first, 14.0F);

                // Ricochete: ate 2 saltos para o alvo mais proximo
                LivingEntity current = first;
                float dmg = 9.0F;
                java.util.Set<LivingEntity> already = new java.util.HashSet<>();
                already.add(first);
                for (int i = 0; i < 2; i++) {
                    LivingEntity cur = current;
                    List<LivingEntity> near = lvl.getEntitiesOfClass(LivingEntity.class,
                            cur.getBoundingBox().inflate(8),
                            e -> e != p && e.isAlive() && !already.contains(e));
                    LivingEntity next = null;
                    double best = Double.MAX_VALUE;
                    for (LivingEntity e : near) {
                        double dist = e.distanceToSqr(cur);
                        if (dist < best) { best = dist; next = e; }
                    }
                    if (next == null) break;
                    Combat.lineBetween(lvl, cur.getBoundingBox().getCenter(), next.getBoundingBox().getCenter(),
                            ParticleTypes.SOUL_FIRE_FLAME);
                    Combat.hit(p, next, dmg);
                    dmg -= 3.0F;
                    already.add(next);
                    current = next;
                }
            }
            case "freeze" -> {
                LivingEntity t = Combat.target(p, 8);
                if (t == null) { Combat.msg(p, "no_target"); return; }
                if (!hasBlood(p, d, 3) || !Cooldowns.ready(p, "vampire.freeze", 240)) return;
                spend(p, d, 3);
                Combat.shout(p, "vampire.freeze");
                Combat.hit(p, t, 5.0F);
                t.setTicksFrozen(Math.max(t.getTicksFrozen(), t.getTicksRequiredToFreeze() + 160));
                if (t instanceof Mob m && !m.isNoAi()) {
                    m.setNoAi(true);
                    Scheduler.later(80, () -> { if (m.isAlive()) m.setNoAi(false); });
                } else {
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 9, false, true));
                }
                lvl.sendParticles(ParticleTypes.SNOWFLAKE, t.getX(), t.getY() + 1, t.getZ(), 40, 0.5, 0.8, 0.5, 0.05);
                lvl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_HURT_FREEZE, SoundSource.PLAYERS, 1.0F, 0.8F);
            }
            case "flesh_bud" -> {
                LivingEntity t = Combat.target(p, 6);
                if (!(t instanceof Zombie z)) { Combat.msg(p, "need_zombie"); return; }
                if (VampireMobs.is(z)) { Combat.msg(p, "already_ghoul"); return; }
                if (!hasBlood(p, d, 4) || !Cooldowns.ready(p, "vampire.flesh_bud", 300)) return;
                spend(p, d, 4);
                Combat.shout(p, "vampire.flesh_bud");
                VampireMobs.convert((PathfinderMob) z, true);
                lvl.sendParticles(ParticleTypes.SOUL, z.getX(), z.getY() + 1, z.getZ(), 25, 0.4, 0.8, 0.4, 0.05);
                Combat.msg(p, "ghoul_created");
            }
            case "spray" -> {
                // Dio esguicha sangue da propria ferida nos olhos do inimigo
                if (!hasBlood(p, d, 1) || !Cooldowns.ready(p, "vampire.spray", 100)) return;
                spend(p, d, 1);
                Combat.shout(p, "vampire.spray");
                if (!p.isCreative() && p.getHealth() > 2.0F) p.hurt(p.damageSources().generic(), 1.0F);
                Vec3 from = p.getEyePosition().add(p.getLookAngle().scale(0.6));
                Vec3 look = p.getLookAngle();
                for (int i = 1; i <= 6; i++) {
                    Vec3 pt = from.add(look.scale(i * 0.9));
                    lvl.sendParticles(BLOOD, pt.x, pt.y - 0.1, pt.z, 6, 0.12, 0.12, 0.12, 0.02);
                }
                LivingEntity t = Combat.target(p, 6);
                lvl.playSound(null, p.blockPosition(), SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.PLAYERS, 1.0F, 0.5F);
                if (t != null) {
                    t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0));
                    t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1));
                    lvl.sendParticles(BLOOD, t.getX(), t.getEyeY(), t.getZ(), 25, 0.25, 0.25, 0.25, 0.05);
                } else {
                    Combat.msg(p, "no_target");
                }
            }
            case "regen" -> {
                if (!hasBlood(p, d, 3) || !Cooldowns.ready(p, "vampire.regen", 400)) return;
                spend(p, d, 3);
                Combat.shout(p, "vampire.regen");
                p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 3, false, true));
                p.clearFire();
                lvl.sendParticles(ParticleTypes.DAMAGE_INDICATOR, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.4, 0.6, 0.4, 0.05);
                lvl.playSound(null, p.blockPosition(), SoundEvents.ZOMBIE_VILLAGER_CURE, SoundSource.PLAYERS, 0.8F, 1.4F);
            }
            case "fingers" -> {
                // Os dedos do vampiro perfuram e sugam: golpe em linha que ignora armadura
                if (!hasBlood(p, d, 3) || !Cooldowns.ready(p, "vampire.fingers", 160)) return;
                spend(p, d, 3);
                Combat.shout(p, "vampire.fingers");
                Combat.line(p, BLOOD, 3.5);
                lvl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 0.6F);
                int hits = 0;
                for (LivingEntity t : Combat.ray(p, 3.5)) {
                    boolean bloody = Combat.hasBlood(t);
                    if (t instanceof ServerPlayer tp && clashBlocked(p, tp)) continue;
                    Combat.abilityHit = true;
                    try {
                        t.hurt(p.damageSources().indirectMagic(p, p), 8.0F);
                    } finally {
                        Combat.abilityHit = false;
                    }
                    if (bloody) hits++;
                }
                if (hits > 0) {
                    p.heal(2.0F * hits);
                    Combat.addBlood(p, hits);
                } else {
                    Combat.msg(p, "no_victim");
                }
            }
            case "mind" -> {
                // Broto de Carne temporario: o mob hostil luta por voce e o broto o consome depois
                LivingEntity t = Combat.target(p, 8);
                if (!(t instanceof PathfinderMob m) || !(t instanceof Enemy) || t.getMaxHealth() >= 100.0F) {
                    Combat.msg(p, "need_hostile");
                    return;
                }
                if (VampireMobs.is(m)) { Combat.msg(p, "already_ghoul"); return; }
                if (!hasBlood(p, d, 4) || !Cooldowns.ready(p, "vampire.mind", 600)) return;
                spend(p, d, 4);
                Combat.shout(p, "vampire.mind");
                VampireMobs.convert(m, false);
                lvl.sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 25, 0.4, 0.8, 0.4, 0.05);
                Combat.msg(p, "mind_control");
                Scheduler.later(400, () -> {
                    if (!m.isAlive()) return;
                    ((ServerLevel) m.level()).sendParticles(ParticleTypes.SOUL, m.getX(), m.getY() + 1, m.getZ(), 20, 0.4, 0.8, 0.4, 0.05);
                    m.kill();
                });
            }
            case "mist" -> {
                if (!hasBlood(p, d, 3) || !Cooldowns.ready(p, "vampire.mist", 500)) return;
                spend(p, d, 3);
                Combat.shout(p, "vampire.mist");
                lvl.playSound(null, p.blockPosition(), SoundEvents.BREWING_STAND_BREW, SoundSource.PLAYERS, 1.0F, 0.5F);
                mistTick(p, 10);
            }
            case "blade" -> {
                if (!hasBlood(p, d, 4) || !Cooldowns.ready(p, "vampire.blade", 300)) return;
                spend(p, d, 4);
                Combat.shout(p, "vampire.blade");
                if (!p.isCreative() && p.getHealth() > 2.0F) p.hurt(p.damageSources().generic(), 1.0F);
                Vec3 eye = p.getEyePosition();
                Vec3 look = p.getLookAngle();
                Vec3 side = new Vec3(-look.z, 0, look.x).normalize();
                for (int i = -4; i <= 4; i++) {
                    Vec3 pt = eye.add(look.scale(3.0)).add(side.scale(i * 0.55)).add(0, -0.4 + 0.1 * (4 - Math.abs(i)), 0);
                    lvl.sendParticles(BLOOD, pt.x, pt.y, pt.z, 4, 0.05, 0.05, 0.05, 0.0);
                }
                lvl.sendParticles(ParticleTypes.SWEEP_ATTACK, eye.x + look.x * 2.5, eye.y - 0.3 + look.y * 2.5, eye.z + look.z * 2.5, 1, 0, 0, 0, 0);
                lvl.playSound(null, p.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0F, 0.6F);
                boolean any = false;
                for (LivingEntity t : Combat.cone(p, 5.0, 0.3)) {
                    Combat.hit(p, t, 12.0F);
                    any = true;
                }
                if (!any) Combat.msg(p, "no_target");
            }
            case "zombify" -> {
                // Usar depois de Drenar: a vitima enfraquecida morre e se levanta como ghoul
                LivingEntity t = Combat.target(p, 5);
                if (t == null || t instanceof Player || t.getMaxHealth() >= 100.0F
                        || !(t instanceof Enemy || t instanceof AbstractVillager)) {
                    Combat.msg(p, "need_victim_mob");
                    return;
                }
                if (t.getHealth() > t.getMaxHealth() * 0.4F) { Combat.msg(p, "need_weak"); return; }
                if (VampireMobs.is(t)) { Combat.msg(p, "already_ghoul"); return; }
                if (!hasBlood(p, d, 6) || !Cooldowns.ready(p, "vampire.zombify", 600)) return;
                spend(p, d, 6);
                Combat.shout(p, "vampire.zombify");
                Zombie z;
                if (t instanceof Zombie existing) {
                    z = existing;
                } else {
                    z = EntityType.ZOMBIE.create(lvl);
                    if (z == null) return;
                    z.moveTo(t.getX(), t.getY(), t.getZ(), t.getYRot(), 0.0F);
                    t.discard();
                    lvl.addFreshEntity(z);
                }
                z.setHealth(z.getMaxHealth());
                VampireMobs.convert(z, true);
                lvl.sendParticles(ParticleTypes.SOUL, z.getX(), z.getY() + 1, z.getZ(), 30, 0.4, 0.8, 0.4, 0.05);
                Combat.msg(p, "ghoul_created");
            }
            default -> { }
        }
    }

    private static final DustParticleOptions BLOOD = new DustParticleOptions(new Vector3f(0.65F, 0.02F, 0.02F), 1.3F);

    /** Dedos Perfurantes nao devem atravessar o escudo de Stand de outro jogador (mesmo filtro do Combat.hit). */
    private static boolean clashBlocked(ServerPlayer p, ServerPlayer t) {
        return com.jojomod.util.StandClash.filter(p, t, 8.0F) <= 0.0F;
    }

    /** Nevoa de Sangue: 5 blocos em volta do jogador por ~5 s (10 pulsos de 10 ticks). */
    private static void mistTick(ServerPlayer p, int left) {
        if (left <= 0 || !p.isAlive() || p.isRemoved()) return;
        ServerLevel lvl = (ServerLevel) p.level();
        lvl.sendParticles(BLOOD, p.getX(), p.getY() + 1.0, p.getZ(), 60, 2.5, 0.9, 2.5, 0.0);
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 30, 1, false, false));
        for (LivingEntity e : Combat.around(p, 5.0)) {
            if (VampireMobs.is(e)) continue;
            e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, true));
            e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, true));
        }
        Scheduler.later(10, () -> mistTick(p, left - 1));
    }
}
