package com.jojomod;

import com.jojomod.data.JojoData;
import com.jojomod.entity.StandEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Cria, mantem e remove o corpo visivel do Stand de cada jogador. */
public final class StandManager {
    private static final Map<UUID, StandEntity> ACTIVE = new HashMap<>();
    /** Stands que ja possuem modelo 3D (os outros continuam so com particulas). */
    public static final Set<String> HAS_MODEL = Set.of("star_platinum", "the_world", "crazy_diamond", "killer_queen", "gold_experience", "magicians_red");

    private StandManager() {}

    public static void tick(ServerPlayer p, JojoData d) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e != null && (e.isRemoved() || e.level() != p.level())) {
            if (!e.isRemoved()) e.discard();
            ACTIVE.remove(p.getUUID());
            e = null;
        }

        boolean want0 = d.standActive && Stands.exists(d.stand) && HAS_MODEL.contains(d.stand)
                && p.isAlive() && !p.isSpectator();
        boolean want = want0;
        if (!want) StandAbilities.releaseHeld(p);
        // seguranca: acao que nao terminou (ex.: Stand parado pelo tempo congelado) e encerrada pelo tempo do dono
        if (e != null && e.action() != StandEntity.ACT_NONE && p.tickCount - e.actionStartTick > e.actionTicks() + 2) e.clearAction();

        if (want) {
            if (e != null && !e.standId().equals(d.stand)) {
                e.discard();
                ACTIVE.remove(p.getUUID());
                e = null;
            }
            if (e == null) {
                StandEntity ne = ModEntities.STAND.get().create((ServerLevel) p.level());
                if (ne == null) return;
                ne.setOwner(p.getUUID());
                ne.setStandId(d.stand);
                ne.setPos(p.getX(), p.getY(), p.getZ());
                ne.setPhase(StandEntity.PHASE_APPEAR);
                p.level().addFreshEntity(ne);
                ACTIVE.put(p.getUUID(), ne);
            } else if (e.phase() == StandEntity.PHASE_DISAPPEAR) {
                e.setPhase(StandEntity.PHASE_APPEAR);
            }
            if (e != null) { e.setCombat(d.combat); e.setHeld(StandAbilities.heldOf(p)); }
        } else if (e != null && e.phase() != StandEntity.PHASE_DISAPPEAR) {
            e.setRemote(false);
            e.setPhase(StandEntity.PHASE_DISAPPEAR);
        }
    }

    public static StandEntity of(ServerPlayer p) {
        return ACTIVE.get(p.getUUID());
    }

    public static void play(ServerPlayer p, int action, int ticks) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e != null && !e.isRemoved() && e.phase() != StandEntity.PHASE_DISAPPEAR) {
            e.actionStartTick = p.tickCount;
            e.play(action, ticks);
        }
    }

    /** Soco do Stand ate a distancia alvo (limitada pelo alcance). So toca ao bater/quebrar. */
    public static void punch(ServerPlayer p, double dist) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e == null || e.isRemoved() || e.phase() == StandEntity.PHASE_DISAPPEAR || e.remote() || e.blocking()) return;
        int a = e.action();
        if (a != StandEntity.ACT_NONE && !(a == StandEntity.ACT_PUNCH && e.actionAge >= 4)) return;
        e.setReach((float) Math.max(1.0, Math.min(dist, Stands.range(p, 4.0))));
        e.play(StandEntity.ACT_PUNCH, 7);
        StandSounds.punch(p, e.standId());
    }

    /**
     * Botao direito em modo piloto: entidade mirada = marca alvo; bloco mirado = acende (TNT, fogueira, vela, fogo);
     * ar = limpa a marca. Com Shift: bloco = ponto de vigia (sentinela); ar = limpa a sentinela.
     */
    public static void mark(ServerPlayer p, boolean shift) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e == null || e.isRemoved() || !e.remote()) return;
        net.minecraft.world.phys.HitResult hr = p.pick(48.0, 0.0F, false);
        boolean block = hr.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK;
        if (shift) {
            if (block) {
                e.sentinel = hr.getLocation().add(0, 1.8, 0);
                e.warned.clear();
                com.jojomod.util.Combat.msg(p, "pilot_sentinel_on");
            } else if (e.sentinel != null) {
                e.sentinel = null;
                com.jojomod.util.Combat.msg(p, "pilot_sentinel_off");
            }
            return;
        }
        net.minecraft.world.entity.LivingEntity t = com.jojomod.util.Combat.target(p, 48.0);
        if (t != null) {
            e.markUuid = t.getUUID();
            com.jojomod.util.Combat.msg(p, "pilot_mark", t.getDisplayName());
        } else if (block) {
            com.jojomod.util.PilotAI.ignite(e, p, (net.minecraft.world.phys.BlockHitResult) hr);
        } else if (e.markUuid != null) {
            e.markUuid = null;
            com.jojomod.util.Combat.msg(p, "pilot_clear");
        }
    }

    public static void setBlock(ServerPlayer p, boolean on) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e == null || e.isRemoved()) return;
        JojoData d = p.getData(ModAttachments.JOJO);
        e.setBlocking(on && d.standActive && d.combat && !e.remote());
    }

    public static boolean isAttacking(ServerPlayer p) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e == null || e.isRemoved()) return false;
        int a = e.action();
        return a == StandEntity.ACT_BARRAGE || a == StandEntity.ACT_HEAVY || a == StandEntity.ACT_THRUST;
    }

    public static boolean toggleRemote(ServerPlayer p) {
        StandEntity e = ACTIVE.get(p.getUUID());
        if (e == null || e.isRemoved()) return false;
        boolean now = !e.remote();
        e.setRemote(now);
        e.markUuid = null;
        e.sentinel = null;
        e.warned.clear();
        e.aiCd = 0;
        if (now) e.setBlocking(false);
        if (!now) {
            e.setPos(p.getX(), p.getY(), p.getZ());
            e.setPhase(StandEntity.PHASE_APPEAR);
        }
        return now;
    }

    private static final Map<String, int[]> ANIM = new HashMap<>();
    private static void a(String key, int action, int ticks) { ANIM.put(key, new int[]{action, ticks}); }
    static {
        a("star_platinum.c1", StandEntity.ACT_BARRAGE, 66);  a("star_platinum.c2", StandEntity.ACT_HEAVY, 14);
        a("star_platinum.c3", StandEntity.ACT_THRUST, 14);   a("star_platinum.c4", StandEntity.ACT_GRAB, 16);
        a("star_platinum.c5", StandEntity.ACT_SPREAD, 20);   a("star_platinum.c6", StandEntity.ACT_TIMESTOP, 100);
        a("star_platinum.q2", StandEntity.ACT_GRAB, 14);
        a("the_world.c1", StandEntity.ACT_BARRAGE, 46);      a("the_world.c2", StandEntity.ACT_HEAVY, 14);
        a("the_world.c3", StandEntity.ACT_THRUST, 14);       a("the_world.c4", StandEntity.ACT_GRAB, 16);
        a("the_world.c5", StandEntity.ACT_POSE, 22);         a("the_world.c6", StandEntity.ACT_TIMESTOP, 160);
        a("crazy_diamond.c1", StandEntity.ACT_BARRAGE, 56);  a("crazy_diamond.c2", StandEntity.ACT_HEAVY, 14);
        a("crazy_diamond.c3", StandEntity.ACT_SPREAD, 20);   a("crazy_diamond.q1", StandEntity.ACT_GRAB, 14);
        a("killer_queen.c1", StandEntity.ACT_THRUST, 10);    a("killer_queen.c2", StandEntity.ACT_BARRAGE, 30);
        a("killer_queen.c5", StandEntity.ACT_SPREAD, 30);    a("killer_queen.c6", StandEntity.ACT_POSE, 40);
        a("gold_experience.c1", StandEntity.ACT_BARRAGE, 34); a("gold_experience.c2", StandEntity.ACT_HEAVY, 14);
        a("gold_experience.c5", StandEntity.ACT_SPREAD, 20); a("gold_experience.c6", StandEntity.ACT_HEAVY, 16);
        a("gold_experience.q2", StandEntity.ACT_GRAB, 14);
        a("magicians_red.c2", StandEntity.ACT_SPREAD, 20);   a("magicians_red.c5", StandEntity.ACT_SPREAD, 26);
        a("magicians_red.c6", StandEntity.ACT_POSE, 14);
    }

    /** Escolhe a animacao conforme a habilidade usada. */
    public static void playForAbility(ServerPlayer p, String abilityKey) {
        int[] an = ANIM.get(abilityKey);
        if (an != null) {
            play(p, an[0], an[1]);
            return;
        }
        String slot = abilityKey.substring(abilityKey.indexOf('.') + 1);
        if (slot.startsWith("c")) play(p, StandEntity.ACT_THRUST, 14);
        else play(p, StandEntity.ACT_POSE, 14);
    }

    public static void remove(ServerPlayer p) {
        StandEntity e = ACTIVE.remove(p.getUUID());
        if (e != null && !e.isRemoved()) e.discard();
        StandAbilities.releaseHeld(p);
    }

    public static void clear() {
        for (StandEntity e : ACTIVE.values()) if (!e.isRemoved()) e.discard();
        ACTIVE.clear();
    }
}
