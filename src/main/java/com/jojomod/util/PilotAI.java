package com.jojomod.util;

import com.jojomod.ModAttachments;
import com.jojomod.Stands;
import com.jojomod.data.JojoData;
import com.jojomod.entity.StandEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Modo piloto do Magician's Red: o Stand e uma entidade independente. Segue o dono de perto (escolta),
 * ataca hostis proximos ou o alvo marcado (botao direito no modo de combate) e usa sozinho as habilidades
 * de ataque desbloqueadas, saindo dele (nao do jogador). A distancia maxima ao dono depende do alcance.
 */
public final class PilotAI {
    private PilotAI() {}

    private static boolean valid(LivingEntity e, ServerPlayer p, LivingEntity marked) {
        if (e == p || !e.isAlive() || e.isSpectator() || e instanceof Player) return false;
        if (e instanceof TamableAnimal t && t.isTame()) return false;
        return e == marked || e instanceof Enemy;
    }

    private static LivingEntity marked(StandEntity st, ServerLevel lvl, ServerPlayer p, double leash) {
        if (st.markUuid == null) return null;
        Entity m = lvl.getEntity(st.markUuid);
        if (m instanceof LivingEntity le && le.isAlive() && le.distanceTo(p) <= leash + 12.0) return le;
        st.markUuid = null;
        return null;
    }

    public static void tick(StandEntity st, ServerPlayer p) {
        ServerLevel lvl = (ServerLevel) st.level();
        JojoData d = p.getData(ModAttachments.JOJO);
        double leash = Stands.range(p, 20.0) + 4.0 * d.stat(2);
        Vec3 op = p.position();
        if (st.aiCd > 0) st.aiCd--;

        // alvo: o marcado, senao o hostil mais perto do Stand
        LivingEntity marked = marked(st, lvl, p, leash);
        LivingEntity tg = marked;
        if (tg == null) {
            double best = 16.0 * 16.0;
            for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, st.getBoundingBox().inflate(16.0),
                    x -> valid(x, p, null) && x.distanceTo(p) <= leash + 8.0)) {
                double dd = e.distanceToSqr(st);
                if (dd < best) { best = dd; tg = e; }
            }
        }
        if (marked != null && st.tickCount % 20 == 0) marked.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));

        // destino
        Vec3 goal;
        Vec3 tc = null;
        if (tg != null) {
            tc = tg.getBoundingBox().getCenter();
            Vec3 away = st.position().subtract(tc);
            double hd = Math.sqrt(away.x * away.x + away.z * away.z);
            Vec3 dir = hd < 0.01 ? new Vec3(1, 0, 0) : new Vec3(away.x / hd, 0, away.z / hd);
            goal = tc.add(dir.scale(5.0)).add(0, 0.6, 0);
        } else {
            double yr = Math.toRadians(p.getYRot());
            Vec3 fwd = new Vec3(-Math.sin(yr), 0, Math.cos(yr));
            Vec3 right = new Vec3(-Math.cos(yr), 0, -Math.sin(yr));
            goal = st.sentinel != null ? st.sentinel : op.add(right.scale(1.6)).add(fwd.scale(-0.6)).add(0, 2.0, 0);
        }
        Vec3 off = goal.subtract(op);
        if (off.length() > leash) goal = op.add(off.normalize().scale(leash));

        Vec3 cur = st.position();
        if (cur.distanceTo(op) > leash + 16.0) {
            st.setPos(op.x, op.y + 1.5, op.z);
            cur = st.position();
        }
        Vec3 delta = goal.subtract(cur);
        double len = delta.length();
        if (len > 0.15) {
            double sp = Math.min(len * 0.2, tg != null ? 0.8 : 1.1);
            Vec3 step = delta.scale(sp / len);
            st.setPos(cur.x + step.x, cur.y + step.y, cur.z + step.z);
        }
        Vec3 face = tc != null ? tc.subtract(st.position()) : p.getLookAngle();
        st.setYRot((float) (Mth.atan2(-face.x, face.z) * 180.0 / Math.PI));

        lvl.sendParticles(ParticleTypes.FLAME, st.getX(), st.getY() + 1.0, st.getZ(), 2, 0.25, 0.4, 0.25, 0.01);

        if (tg != null && st.aiCd <= 0 && st.tickCount % 2 == 0) attack(st, p, d, lvl, tg, marked);
        if (st.tickCount % 20 == 0) {
            if (st.sentinel != null) sentinelWatch(st, p, lvl);
            if (tg == null) cookNearby(st, lvl);
        }
    }

    /** Sentinela: avisa o dono (e destaca o mob) quando um hostil novo entra perto do ponto de vigia. */
    private static void sentinelWatch(StandEntity st, ServerPlayer p, ServerLevel lvl) {
        java.util.Set<java.util.UUID> now = new java.util.HashSet<>();
        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, st.getBoundingBox().inflate(24.0),
                x -> x.isAlive() && x instanceof Enemy)) {
            now.add(e.getUUID());
            if (st.warned.add(e.getUUID())) {
                e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120, 0, false, false));
                Combat.msg(p, "pilot_warn", e.getDisplayName());
                p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.PLAYERS, 0.8F, 1.4F);
            }
        }
        st.warned.retainAll(now);
    }

    /** Cozinha itens no chao perto do Stand quando ele esta ocioso. */
    private static void cookNearby(StandEntity st, ServerLevel lvl) {
        for (net.minecraft.world.entity.item.ItemEntity ie : lvl.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                st.getBoundingBox().inflate(6.0))) {
            net.minecraft.world.item.Item c = com.jojomod.StandAbilities.cookedOf(ie.getItem().getItem());
            if (c == null) continue;
            ie.setItem(new net.minecraft.world.item.ItemStack(c, ie.getItem().getCount()));
            lvl.sendParticles(ParticleTypes.FLAME, ie.getX(), ie.getY() + 0.2, ie.getZ(), 8, 0.2, 0.2, 0.2, 0.02);
            lvl.playSound(null, ie.blockPosition(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.6F, 1.2F);
        }
    }

    /** Acende o bloco mirado: TNT, fogueira, vela ou fogo na face. O Stand precisa estar perto do bloco. */
    public static void ignite(StandEntity st, ServerPlayer p, net.minecraft.world.phys.BlockHitResult hr) {
        ServerLevel lvl = (ServerLevel) st.level();
        net.minecraft.core.BlockPos pos = hr.getBlockPos();
        if (st.position().distanceTo(Vec3.atCenterOf(pos)) > 24.0) {
            Combat.msg(p, "pilot_far");
            return;
        }
        net.minecraft.world.level.block.state.BlockState bs = lvl.getBlockState(pos);
        boolean ok = false;
        if (bs.getBlock() instanceof net.minecraft.world.level.block.TntBlock) {
            bs.getBlock().onCaughtFire(bs, lvl, pos, hr.getDirection(), p);
            if (lvl.getBlockState(pos).is(bs.getBlock())) lvl.removeBlock(pos, false);
            ok = true;
        } else if (bs.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && !bs.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT)
                && !(bs.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED)
                && bs.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED))) {
            lvl.setBlock(pos, bs.setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT, true), 11);
            ok = true;
        } else {
            net.minecraft.core.BlockPos fp = pos.relative(hr.getDirection());
            if (lvl.getBlockState(fp).isAir()
                    && net.minecraft.world.level.block.BaseFireBlock.canBePlacedAt(lvl, fp, hr.getDirection())) {
                lvl.setBlock(fp, net.minecraft.world.level.block.BaseFireBlock.getState(lvl, fp), 11);
                ok = true;
            }
        }
        if (ok) {
            Vec3 c = Vec3.atCenterOf(pos);
            lvl.sendParticles(ParticleTypes.FLAME, c.x, c.y + 0.6, c.z, 12, 0.2, 0.3, 0.2, 0.02);
            lvl.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
    }

    private static boolean unlocked(JojoData d, String slot) {
        return Stands.unlocked(d.stand, slot, d.standUnlocks);
    }

    private static boolean use(ServerPlayer p, String slot, int cd) {
        return Cooldowns.readyQuiet(p, "pilot.magicians_red." + slot, Stands.cd(p, cd));
    }

    private static void attack(StandEntity st, ServerPlayer p, JojoData d, ServerLevel lvl, LivingEntity tg, LivingEntity marked) {
        Vec3 origin = st.position().add(0, 1.2, 0);
        Vec3 dir = tg.getBoundingBox().getCenter().subtract(origin);
        double dist = dir.length();
        if (dist < 0.01) return;
        dir = dir.scale(1.0 / dist);

        int near = lvl.getEntitiesOfClass(LivingEntity.class, st.getBoundingBox().inflate(8.0), x -> valid(x, p, marked)).size();
        boolean did = false;
        if (near >= 3 && unlocked(d, "c5") && use(p, "c5", 1100)) {
            for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, st.getBoundingBox().inflate(9.0), x -> valid(x, p, marked))) {
                e.setRemainingFireTicks(240);
                Combat.hit(p, e, 12.0F);
                lvl.sendParticles(ParticleTypes.FLAME, e.getX(), e.getY(), e.getZ(), 30, 0.3, 1.5, 0.3, 0.05);
            }
            lvl.sendParticles(ParticleTypes.LAVA, st.getX(), st.getY() + 1, st.getZ(), 40, 4, 1, 4, 0.1);
            did = true;
        } else if (dist <= 16 && unlocked(d, "c4") && use(p, "c4", 500)) {
            cone(lvl, p, origin, dir, 16.0, 0.8, 200, 10.0F, marked);
            did = true;
        } else if (dist <= Stands.range(p, 14.0) && unlocked(d, "c3") && use(p, "c3", 200)) {
            double r = Stands.range(p, 14.0);
            for (double t = 1; t <= r; t += 0.6) {
                Vec3 pt = origin.add(dir.scale(t));
                lvl.sendParticles(ParticleTypes.FLAME, pt.x, pt.y, pt.z, 2, 0.05, 0.05, 0.05, 0.01);
            }
            for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, st.getBoundingBox().inflate(r), x -> valid(x, p, marked))) {
                Vec3 to = e.getBoundingBox().getCenter().subtract(origin);
                double along = to.dot(dir);
                if (along < 0 || along > r) continue;
                if (to.subtract(dir.scale(along)).length() <= 1.0) {
                    e.setRemainingFireTicks(120);
                    Combat.hit(p, e, 7.0F);
                }
            }
            did = true;
        } else if (dist <= 10 && unlocked(d, "c1") && use(p, "c1", 140)) {
            cone(lvl, p, origin, dir, 10.0, 0.88, 160, 4.0F, marked);
            did = true;
        }
        if (did) {
            st.aiCd = 10;
            st.play(StandEntity.ACT_THRUST, 14);
            Stands.addXp(p, 1);
            lvl.playSound(null, st.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 0.8F, 0.9F);
        }
    }

    private static void cone(ServerLevel lvl, ServerPlayer p, Vec3 origin, Vec3 dir, double range, double minDot,
                             int fire, float dmg, LivingEntity marked) {
        for (double d = 1; d <= range; d += 0.7) {
            Vec3 pt = origin.add(dir.scale(d));
            lvl.sendParticles(ParticleTypes.FLAME, pt.x, pt.y, pt.z, 6, d * 0.06, d * 0.06, d * 0.06, 0.02);
        }
        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(origin, origin).inflate(range), x -> valid(x, p, marked))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(origin);
            double l = to.length();
            if (l > 0.01 && l <= range && to.scale(1.0 / l).dot(dir) >= minDot) {
                e.setRemainingFireTicks(fire);
                Combat.hit(p, e, dmg);
            }
        }
    }
}
