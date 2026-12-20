package com.jojomod.entity;

import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * O corpo do Stand. Segue o dono (posicao real calculada no cliente a cada frame para ficar suave).
 * Guarda tambem o estado de animacao (aparecer / normal / sumir e a acao atual).
 */
public class StandEntity extends Entity {
    public static final EntityDataAccessor<Optional<UUID>> OWNER =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    public static final EntityDataAccessor<String> STAND_ID =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.STRING);
    public static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> ACTION =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> ACTION_TICKS =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.INT);
    public static final EntityDataAccessor<Integer> ACTION_SEQ =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.INT);

    public static final EntityDataAccessor<Boolean> COMBAT =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Boolean> REMOTE =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.BOOLEAN);

    public static final EntityDataAccessor<Boolean> BLOCKING =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.BOOLEAN);
    public static final EntityDataAccessor<Float> REACH =
            SynchedEntityData.defineId(StandEntity.class, EntityDataSerializers.FLOAT);

    public static final int PHASE_APPEAR = 0;
    public static final int PHASE_NORMAL = 1;
    public static final int PHASE_DISAPPEAR = 2;
    public static final int APPEAR_TICKS = 12;

    public static final int ACT_NONE = 0;
    public static final int ACT_BARRAGE = 1;
    public static final int ACT_THRUST = 2;
    public static final int ACT_SPREAD = 3;
    public static final int ACT_POSE = 4;
    public static final int ACT_GRAB = 5;
    public static final int ACT_BLOCK = 6;
    public static final int ACT_HEAVY = 7;
    public static final int ACT_TIMESTOP = 8;
    public static final int ACT_PUNCH = 9;

    // ----- estado de animacao (cliente) -----
    public int phaseAge = 0;
    public int actionAge = 0;
    public float f, fPrev, s, sPrev;            // velocidade do dono: frente / lado (blocos por tick)
    public float walkPhase, walkPhasePrev;
    public float v, vPrev;                      // velocidade vertical suavizada do dono (blocos por tick)
    public int punchCounter = 0;
    public float bk, bkPrev;                    // transicao suave do bloqueio
    public float cb, cbPrev;                    // transicao suave do modo de combate

    public StandEntity(EntityType<? extends StandEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(OWNER, Optional.empty());
        builder.define(STAND_ID, "");
        builder.define(PHASE, PHASE_APPEAR);
        builder.define(ACTION, ACT_NONE);
        builder.define(ACTION_TICKS, 0);
        builder.define(ACTION_SEQ, 0);
        builder.define(COMBAT, false);
        builder.define(REMOTE, false);
        builder.define(BLOCKING, false);
        builder.define(REACH, 2.0F);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (PHASE.equals(key)) phaseAge = 0;
        if (ACTION_SEQ.equals(key)) { actionAge = 0; punchCounter++; }
    }

    // ----- acessores -----
    public UUID ownerUuid() { return entityData.get(OWNER).orElse(null); }
    public String standId() { return entityData.get(STAND_ID); }
    public int phase() { return entityData.get(PHASE); }
    public int action() { return entityData.get(ACTION); }
    public int actionTicks() { return entityData.get(ACTION_TICKS); }

    public boolean combat() { return entityData.get(COMBAT); }
    public boolean remote() { return entityData.get(REMOTE); }
    public boolean blocking() { return entityData.get(BLOCKING); }
    public float reach() { return entityData.get(REACH); }
    public void setBlocking(boolean v) { if (blocking() != v) entityData.set(BLOCKING, v); }
    public void setReach(float r) { entityData.set(REACH, r); }
    public void setCombat(boolean v) { if (combat() != v) entityData.set(COMBAT, v); }
    public void setRemote(boolean v) { if (remote() != v) entityData.set(REMOTE, v); }

    public Player ownerPlayer() {
        UUID id = ownerUuid();
        return id == null ? null : level().getPlayerByUUID(id);
    }

    public void setOwner(UUID id) { entityData.set(OWNER, Optional.ofNullable(id)); }
    public void setStandId(String id) { entityData.set(STAND_ID, id); }

    public void setPhase(int phase) {
        entityData.set(PHASE, phase);
        phaseAge = 0;
    }

    /** Toca uma animacao de acao (soco em rajada, bloqueio, etc.) por N ticks. */
    public void play(int action, int ticks) {
        entityData.set(ACTION_TICKS, ticks);
        entityData.set(ACTION, action);
        entityData.set(ACTION_SEQ, entityData.get(ACTION_SEQ) + 1);
        actionAge = 0;
    }

    // ----- tick -----
    @Override
    public void tick() {
        super.tick();
        phaseAge++;
        actionAge++;
        if (level().isClientSide) clientTick();
        else serverTick();
    }

    private void serverTick() {
        Player owner = ownerPlayer();
        if (owner == null || !owner.isAlive()) {
            discard();
            return;
        }
        if (remote()) remoteTick(owner);
        else setPos(owner.getX(), owner.getY(), owner.getZ());
        int ph = phase();
        if (ph == PHASE_APPEAR && phaseAge >= APPEAR_TICKS) setPhase(PHASE_NORMAL);
        if (ph == PHASE_DISAPPEAR && phaseAge >= APPEAR_TICKS) {
            discard();
            return;
        }
        if (action() != ACT_NONE && actionAge >= actionTicks()) entityData.set(ACTION, ACT_NONE);
        if (blocking()) {
            com.jojomod.data.JojoData od = owner.getData(com.jojomod.ModAttachments.JOJO);
            if (!od.combat || remote() || action() != ACT_NONE && action() != ACT_BLOCK && action() != ACT_PUNCH) setBlocking(false);
        }
    }

    /** Voo livre: o Stand segue a mira do dono (ate o limite de distancia) e queima o que tocar. */
    private void remoteTick(Player owner) {
        double max = 20.0;
        if (owner instanceof net.minecraft.server.level.ServerPlayer sp) max = com.jojomod.Stands.range(sp, 20.0) + 4.0 * sp.getData(com.jojomod.ModAttachments.JOJO).stat(2);
        net.minecraft.world.phys.Vec3 aim = owner.pick(max, 1.0F, false).getLocation();
        net.minecraft.world.phys.Vec3 away = aim.subtract(owner.position());
        if (away.length() > max) aim = owner.position().add(away.normalize().scale(max));
        net.minecraft.world.phys.Vec3 cur = position();
        net.minecraft.world.phys.Vec3 delta = aim.subtract(cur);
        double len = delta.length();
        if (len > 0.3) {
            net.minecraft.world.phys.Vec3 step = delta.scale(Math.min(len, 0.9) / len);
            setPos(cur.x + step.x, cur.y + step.y, cur.z + step.z);
            setYRot((float) (net.minecraft.util.Mth.atan2(-delta.x, delta.z) * 180.0 / Math.PI));
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel lvl) {
            lvl.sendParticles(net.minecraft.core.particles.ParticleTypes.FLAME, getX(), getY() + 1.0, getZ(), 4, 0.3, 0.5, 0.3, 0.02);
            if (tickCount % 10 == 0 && owner instanceof net.minecraft.server.level.ServerPlayer sp) {
                for (net.minecraft.world.entity.LivingEntity e : lvl.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class,
                        getBoundingBox().inflate(2.5), x -> x != owner && x.isAlive())) {
                    e.setRemainingFireTicks(100);
                    com.jojomod.util.Combat.hit(sp, e, 3.0F);
                }
            }
        }
    }

    private void clientTick() {
        Player owner = ownerPlayer();
        if (owner == null) return;
        bkPrev = bk;
        bk += ((blocking() ? 1F : 0F) - bk) * 0.4F;
        cbPrev = cb;
        cb += ((combat() ? 1F : 0F) - cb) * 0.25F;
        fPrev = f;
        sPrev = s;
        walkPhasePrev = walkPhase;
        vPrev = v;
        v += ((float) (owner.getY() - owner.yo) - v) * 0.35F;

        double dx = owner.getX() - owner.xo;
        double dz = owner.getZ() - owner.zo;
        double yaw = Math.toRadians(owner.yBodyRot);
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        float nf = (float) (dx * fx + dz * fz);
        float ns = (float) (dx * rx + dz * rz);
        f += (nf - f) * 0.35F;
        s += (ns - s) * 0.35F;
        walkPhase += (float) Math.sqrt(f * f + s * s) * 4.2F;

    }

    // ----- comportamento fisico: nenhum -----
    @Override
    public net.minecraft.world.phys.AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(6.0);
    }

    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean shouldBeSaved() { return false; }

    @Override protected void readAdditionalSaveData(CompoundTag tag) { }
    @Override protected void addAdditionalSaveData(CompoundTag tag) { }
}
