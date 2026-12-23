package com.jojomod;

import java.util.function.Supplier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;

/** Sons dos Stands e habilidades (arquivos enviados pelo usuario). */
public final class StandSounds {
    private StandSounds() {}

    /** Ultimo som de Stand tocado por cada jogador: quando outro comeca, o anterior e cortado. */
    private static final java.util.Map<java.util.UUID, net.minecraft.resources.ResourceLocation> LAST = new java.util.HashMap<>();

    public static void clearState() {
        LAST.clear();
    }

    private static void cutPrevious(ServerPlayer p, SoundEvent next) {
        net.minecraft.resources.ResourceLocation prev = LAST.put(p.getUUID(), next.getLocation());
        if (prev == null) return;
        net.minecraft.network.protocol.game.ClientboundStopSoundPacket pk =
                new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(prev, SoundSource.PLAYERS);
        for (ServerPlayer o : p.server.getPlayerList().getPlayers()) {
            if (o.level() == p.level() && o.distanceToSqr(p) < 96.0 * 96.0) o.connection.send(pk);
        }
    }

    public static void play(ServerPlayer p, Supplier<SoundEvent> s, float vol) {
        cutPrevious(p, s.get());
        p.level().playSound(null, p.blockPosition(), s.get(), SoundSource.PLAYERS, vol, 1.0F);
    }

    /** Toca o som e o corta quando a habilidade acaba (o arquivo costuma ser mais longo que o efeito). */
    public static void playFor(ServerPlayer p, Supplier<SoundEvent> s, float vol, int ticks) {
        play(p, s, vol);
        net.minecraft.server.MinecraftServer server = p.server;
        com.jojomod.util.Scheduler.later(ticks, () -> stopAll(server, s));
    }

    @SafeVarargs
    public static void stopAll(net.minecraft.server.MinecraftServer server, Supplier<SoundEvent>... sounds) {
        for (Supplier<SoundEvent> s : sounds) {
            server.getPlayerList().broadcastAll(new net.minecraft.network.protocol.game.ClientboundStopSoundPacket(
                    s.get().getLocation(), SoundSource.PLAYERS));
        }
    }

    public static void summon(ServerPlayer p, String stand) {
        switch (stand) {
            case "star_platinum" -> play(p, ModSounds.STAR_PLATINUM_SUMMON, 1.0F);
            case "the_world" -> play(p, ModSounds.THE_WORLD_SUMMON, 1.0F);
            case "crazy_diamond" -> play(p, ModSounds.CRAZY_DIAMOND_SUMMON, 1.0F);
            case "killer_queen" -> play(p, ModSounds.KILLER_QUEEN_SUMMON, 1.0F);
            case "gold_experience" -> play(p, ModSounds.GOLD_EXPERIENCE_SUMMON, 1.0F);
            case "magicians_red" -> play(p, ModSounds.MAGICIANS_RED_SUMMON, 1.0F);
            default -> { }
        }
    }

    /** Chamado quando uma habilidade de Stand e ativada com sucesso. */
    public static void onAbility(ServerPlayer p, String key) {
        switch (key) {
            case "star_platinum.c1" -> playFor(p, ModSounds.STAR_PLATINUM_BARRAGE, 1.0F, 3 + 30 * 2);
            case "star_platinum.c2" -> play(p, ModSounds.STAR_PLATINUM_PUNCH, 1.0F);
            case "star_platinum.c3" -> play(p, ModSounds.STAR_FINGER, 1.0F);
            case "the_world.c1" -> playFor(p, ModSounds.THE_WORLD_BARRAGE, 1.0F, 3 + 20 * 2);
            case "the_world.c2" -> play(p, ModSounds.THE_WORLD_PUNCH, 1.0F);
            case "star_platinum.c6" -> play(p, ModSounds.STAR_PLATINUM_TIME_STOP, 1.0F);
            case "the_world.c6" -> play(p, ModSounds.THE_WORLD_TIME_STOP, 1.0F);
            case "the_world.q2" -> play(p, ModSounds.TIME_SKIP, 1.0F);
            case "crazy_diamond.c1" -> playFor(p, ModSounds.CRAZY_DIAMOND_BARRAGE, 1.0F, 3 + 25 * 2);
            case "killer_queen.c2" -> playFor(p, ModSounds.KILLER_QUEEN_BARRAGE, 1.0F, 3 + 12 * 2);
            case "gold_experience.c1" -> playFor(p, ModSounds.GOLD_EXPERIENCE_BARRAGE, 1.0F, 3 + 14 * 2);
            case "magicians_red.c1", "magicians_red.c3", "magicians_red.c4", "magicians_red.c5" ->
                    play(p, ModSounds.MAGICIANS_RED_ATTACK, 1.0F);
            default -> {
                if (key.startsWith("gold_experience.")) play(p, ModSounds.GOLD_EXPERIENCE_ABILITY, 1.0F);
            }
        }
    }

    /** Soco normal do Stand ao acertar/quebrar. */
    public static void punch(ServerPlayer p, String stand) {
        switch (stand) {
            case "star_platinum" -> play(p, ModSounds.STAR_PLATINUM_PUNCH, 0.8F);
            case "the_world" -> play(p, ModSounds.THE_WORLD_PUNCH, 0.8F);
            default -> play(p, ModSounds.STAND_PUNCH, 0.8F);
        }
    }

    public static void hamon(ServerPlayer p) {
        play(p, ModSounds.HAMON_ABILITY, 1.0F);
    }
}
