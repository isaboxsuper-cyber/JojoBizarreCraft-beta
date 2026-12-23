package com.jojomod.util;

import com.jojomod.network.TimeStopPayload;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Za Warudo: congela o mundo com o mesmo mecanismo do /tick freeze e trava totalmente os outros jogadores. */
public final class TimeStop {
    private record Frozen(double x, double y, double z, float yRot, float xRot) {}

    private static UUID owner = null;
    private static final Map<UUID, Frozen> FROZEN = new HashMap<>();
    private static final UUID NONE = new UUID(0L, 0L);

    private TimeStop() {}

    public static boolean active() {
        return owner != null;
    }

    public static boolean isFrozen(Player p) {
        return FROZEN.containsKey(p.getUUID());
    }

    public static void start(ServerPlayer p, int ticks) {
        MinecraftServer server = p.server;
        owner = p.getUUID();
        server.tickRateManager().setFrozen(true);

        PacketDistributor.sendToPlayer(p, new TimeStopPayload(true, owner, false));
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            if (o == p) continue;
            FROZEN.put(o.getUUID(), new Frozen(o.getX(), o.getY(), o.getZ(), o.getYRot(), o.getXRot()));
            Combat.chat(o, "time_stopped");
            PacketDistributor.sendToPlayer(o, new TimeStopPayload(true, owner, true));
        }

        ServerLevel lvl = (ServerLevel) p.level();
        lvl.playSound(null, p.blockPosition(), SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 2.0F, 0.5F);
        lvl.playSound(null, p.blockPosition(), com.jojomod.ModSounds.TIME_STOP_FX.get(), SoundSource.PLAYERS, 0.8F, 1.0F);
        lvl.sendParticles(ParticleTypes.END_ROD, p.getX(), p.getY() + 1, p.getZ(), 60, 3, 1.5, 3, 0.05);

        Scheduler.later(ticks, () -> end(server));
    }

    /** Todo tick do servidor: mantem os jogadores congelados no lugar e com a camera travada. */
    public static void tick(MinecraftServer server) {
        // O Stand do dono do tempo continua se mexendo e animando (o mundo congelado nao o ticka sozinho)
        if (owner != null) {
            ServerPlayer op = server.getPlayerList().getPlayer(owner);
            if (op != null) {
                com.jojomod.entity.StandEntity st = com.jojomod.StandManager.of(op);
                if (st != null && !st.isRemoved() && st.level() instanceof ServerLevel sl) sl.tickNonPassenger(st);
            }
        }
        if (FROZEN.isEmpty()) return;
        Iterator<Map.Entry<UUID, Frozen>> it = FROZEN.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, Frozen> en = it.next();
            ServerPlayer o = server.getPlayerList().getPlayer(en.getKey());
            if (o == null) {
                it.remove();
                continue;
            }
            Frozen f = en.getValue();
            boolean moved = o.distanceToSqr(f.x(), f.y(), f.z()) > 0.0004;
            boolean turned = Math.abs(Mth.wrapDegrees(o.getYRot() - f.yRot())) > 0.5F
                    || Math.abs(o.getXRot() - f.xRot()) > 0.5F;
            o.setDeltaMovement(Vec3.ZERO);
            if (moved || turned) {
                o.connection.teleport(f.x(), f.y(), f.z(), f.yRot(), f.xRot());
            }
        }
    }

    public static void end(MinecraftServer server) {
        if (owner == null) return;
        ServerPlayer ow = owner == null ? null : server.getPlayerList().getPlayer(owner);
        if (ow != null) {
            ow.level().playSound(null, ow.blockPosition(), com.jojomod.ModSounds.TIME_STOP_RESUME.get(), SoundSource.PLAYERS, 0.9F, 1.0F);
            com.jojomod.entity.StandEntity st = com.jojomod.StandManager.of(ow);
            if (st != null && !st.isRemoved() && st.action() == com.jojomod.entity.StandEntity.ACT_TIMESTOP) st.clearAction();
        }
        owner = null;
        FROZEN.clear();
        server.tickRateManager().setFrozen(false);
        PacketDistributor.sendToAllPlayers(new TimeStopPayload(false, NONE, false));
        // corta o "ZA WARUDO" se o som for maior que o tempo parado
        com.jojomod.StandSounds.stopAll(server, com.jojomod.ModSounds.STAR_PLATINUM_TIME_STOP,
                com.jojomod.ModSounds.THE_WORLD_TIME_STOP, com.jojomod.ModSounds.TIME_SKIP,
                com.jojomod.ModSounds.TIME_STOP_FX);
    }
}
