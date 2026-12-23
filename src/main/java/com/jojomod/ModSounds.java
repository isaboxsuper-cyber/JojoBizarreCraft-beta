package com.jojomod;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, JojoMod.MOD_ID);

    private static DeferredHolder<SoundEvent, SoundEvent> reg(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath(JojoMod.MOD_ID, name)));
    }

    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_PLATINUM_SUMMON = reg("star_platinum_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_PLATINUM_BARRAGE = reg("star_platinum_barrage");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_PLATINUM_TIME_STOP = reg("star_platinum_time_stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> THE_WORLD_SUMMON = reg("the_world_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> THE_WORLD_TIME_STOP = reg("the_world_time_stop");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRAZY_DIAMOND_SUMMON = reg("crazy_diamond_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRAZY_DIAMOND_BARRAGE = reg("crazy_diamond_barrage");
    public static final DeferredHolder<SoundEvent, SoundEvent> KILLER_QUEEN_SUMMON = reg("killer_queen_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> KILLER_QUEEN_BARRAGE = reg("killer_queen_barrage");
    public static final DeferredHolder<SoundEvent, SoundEvent> KILLER_QUEEN_DETONATE = reg("killer_queen_detonate");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_EXPERIENCE_SUMMON = reg("gold_experience_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_EXPERIENCE_BARRAGE = reg("gold_experience_barrage");
    public static final DeferredHolder<SoundEvent, SoundEvent> GOLD_EXPERIENCE_ABILITY = reg("gold_experience_ability");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAGICIANS_RED_SUMMON = reg("magicians_red_summon");
    public static final DeferredHolder<SoundEvent, SoundEvent> MAGICIANS_RED_ATTACK = reg("magicians_red_attack");
    public static final DeferredHolder<SoundEvent, SoundEvent> HAMON_ABILITY = reg("hamon_ability");
    public static final DeferredHolder<SoundEvent, SoundEvent> AJA_ACTIVATE = reg("aja_activate");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIME_SKIP = reg("time_skip");
    public static final DeferredHolder<SoundEvent, SoundEvent> THE_WORLD_BARRAGE = reg("the_world_barrage");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAND_PUNCH = reg("stand_punch");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_PLATINUM_PUNCH = reg("star_platinum_punch");
    public static final DeferredHolder<SoundEvent, SoundEvent> THE_WORLD_PUNCH = reg("the_world_punch");
    public static final DeferredHolder<SoundEvent, SoundEvent> STAR_FINGER = reg("star_finger");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIME_STOP_FX = reg("time_stop_fx");
    public static final DeferredHolder<SoundEvent, SoundEvent> TIME_STOP_RESUME = reg("time_stop_resume");
}
