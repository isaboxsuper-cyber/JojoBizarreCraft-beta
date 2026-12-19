package com.jojomod.entity;

import com.jojomod.Quests;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.entity.EntityTypeTest;

/** William A. Zeppeli: mestre do Hamon. Fale com ele para fazer as missoes. */
public class ZeppeliEntity extends PathfinderMob {
    public ZeppeliEntity(EntityType<? extends ZeppeliEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.1D, true));
        goalSelector.addGoal(2, new LookAtPlayerGoal(this, Player.class, 8.0F));
        goalSelector.addGoal(3, new WaterAvoidingRandomStrollGoal(this, 0.6D));
        goalSelector.addGoal(4, new RandomLookAroundGoal(this));
        // Cacador de mortos-vivos: ataca zumbis, esqueletos, ghouls etc. (nunca jogadores)
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, LivingEntity.class, 10, true, false,
                e -> e.getType().is(EntityTypeTags.UNDEAD) || VampireMobs.is(e)));
    }

    private int hamonCooldown = 0;

    private boolean isUndeadTarget(LivingEntity e) {
        return e.getType().is(EntityTypeTags.UNDEAD) || VampireMobs.is(e);
    }

    /** Hamon contra mortos-vivos: o golpe corpo a corpo queima. */
    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        if (hit && target instanceof LivingEntity le && isUndeadTarget(le)) {
            le.setRemainingFireTicks(100);
            le.hurt(damageSources().magic(), 4.0F);
        }
        return hit;
    }

    @Override
    public void customServerAiStep() {
        super.customServerAiStep();
        if (hamonCooldown > 0) hamonCooldown--;
        LivingEntity t = getTarget();
        if (t == null || !t.isAlive() || !isUndeadTarget(t) || hamonCooldown > 0) return;
        double dist = distanceTo(t);
        if (dist > 9.0 || !hasLineOfSight(t)) return;
        ServerLevel lvl = (ServerLevel) level();
        // Zoom Punch: soco Hamon a distancia ao longo da linha ate o alvo
        Vec3 from = getEyePosition();
        Vec3 dir = t.getEyePosition().subtract(from).normalize();
        for (double d = 0.5; d < dist; d += 0.5) {
            Vec3 pt = from.add(dir.scale(d));
            lvl.sendParticles(ParticleTypes.ELECTRIC_SPARK, pt.x, pt.y, pt.z, 2, 0.05, 0.05, 0.05, 0.0);
        }
        t.hurt(damageSources().mobAttack(this), 12.0F);
        t.setRemainingFireTicks(120);
        t.knockback(1.0, getX() - t.getX(), getZ() - t.getZ());
        lvl.playSound(null, blockPosition(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.HOSTILE, 1.0F, 0.7F);
        // Sendo Overdrive: onda de Hamon em area se houver mortos-vivos juntos
        int near = 0;
        for (LivingEntity e : lvl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(3.5), this::isUndeadTarget)) {
            near++;
            e.setRemainingFireTicks(100);
            e.hurt(damageSources().mobAttack(this), 6.0F);
            lvl.sendParticles(ParticleTypes.GLOW, e.getX(), e.getY() + 1, e.getZ(), 6, 0.3, 0.5, 0.3, 0.02);
        }
        hamonCooldown = near >= 2 ? 80 : 50;
    }

    /** Ja existe um Zeppeli carregado neste mundo? (so um por vez, como o vendedor ambulante) */
    public static boolean existsIn(ServerLevel level) {
        return !level.getEntities(EntityTypeTest.forClass(ZeppeliEntity.class), e -> e.isAlive()).isEmpty();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 40.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.25D)
                .add(Attributes.ATTACK_DAMAGE, 6.0D)
                .add(Attributes.FOLLOW_RANGE, 24.0D);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && hand == InteractionHand.MAIN_HAND && player instanceof ServerPlayer sp) {
            Quests.talk(sp, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

}
