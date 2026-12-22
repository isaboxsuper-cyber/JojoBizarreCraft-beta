package com.jojomod.event;

import com.jojomod.Config;
import com.jojomod.HamonAbilities;
import com.jojomod.JojoMod;
import com.jojomod.ModAttachments;
import com.jojomod.ModEffects;
import com.jojomod.ModItems;
import com.jojomod.VampireTree;
import com.jojomod.Quests;
import com.jojomod.StandAbilities;
import com.jojomod.StandManager;
import com.jojomod.StandPassives;
import com.jojomod.Stands;
import com.jojomod.data.JojoData;
import com.jojomod.entity.VampireMobs;
import com.jojomod.network.Sync;
import com.jojomod.util.Combat;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = JojoMod.MOD_ID)
public class PlayerEvents {

    // ============ TICK ============
    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        JojoData d = p.getData(ModAttachments.JOJO);
        ServerLevel lvl = (ServerLevel) p.level();
        int t = p.tickCount;

        // O efeito "Protecao contra o Sol" e a fonte da verdade (leite/comandos o removem); d.sunscreen so espelha a duracao.
        // Imunidade de Aja: permanente depois de ativada (V), ate deixar de ser vampiro
        ItemStack headItem = p.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD);
        if (!d.vampire) d.aja = false; // o poder de Aja e permanente enquanto for vampiro
        MobEffectInstance sunFx = p.getEffect(ModEffects.SUN_PROTECTION);
        d.sunscreen = sunFx == null ? 0 : sunFx.getDuration();

        // ---- Stand ----
        boolean out = d.standActive && Stands.exists(d.stand);
        if (d.standActive && !out) d.standActive = false;
        if (out) {
            if (t % 20 == 0) StandPassives.tick(p, d);
            if (t % 4 == 0 && !StandManager.HAS_MODEL.contains(d.stand)) {
                Vec3 back = p.getLookAngle().multiply(1, 0, 1).normalize().scale(-0.9);
                ParticleOptions part = switch (d.stand) {
                    case "magicians_red" -> ParticleTypes.FLAME;
                    case "gold_experience" -> ParticleTypes.HAPPY_VILLAGER;
                    case "killer_queen" -> ParticleTypes.ELECTRIC_SPARK;
                    case "crazy_diamond" -> ParticleTypes.CHERRY_LEAVES;
                    default -> ParticleTypes.END_ROD;
                };
                lvl.sendParticles(part, p.getX() + back.x, p.getY() + 1.2, p.getZ() + back.z, 3, 0.25, 0.5, 0.25, 0.01);
            }
        }

        StandManager.tick(p, d);
        if (t % 10 == 0) {
            int maxB = Stands.maxBreath(d);
            if (d.breath > maxB) d.breath = maxB;
            else if (d.breath < maxB && !com.jojomod.util.TimeStop.active()) d.breath++;
        }
        if (d.combat && !(d.standActive || d.vampire || d.hamon)) d.combat = false;

        // ---- Hamon (somente na forma humana) ----
        if (d.hamon && !d.vampire) {
            int en = d.hamonEnergy;
            if (p.isShiftKeyDown()) {
                if (t % 5 == 0 && en < 100) {
                    d.hamonEnergy = Math.min(100, en + 2);
                    lvl.sendParticles(ParticleTypes.GLOW, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.4, 0.6, 0.4, 0.02);
                }
                if (t % 5 == 0) p.displayClientMessage(net.minecraft.network.chat.Component.literal(HamonAbilities.bar(d.hamonEnergy)), true);
            } else if (t % 40 == 0 && en < 100) {
                d.hamonEnergy = en + 1;
            }
        }

        // ---- Vampiro ----
        if (d.vampire) vampireTick(p, d, lvl, t);

        // ---- Missoes do Zeppeli ----
        Quests.tick(p, d);

        // ---- Bites the Dust ----
        StandAbilities.historyTick(p, t);

        if (t % 5 == 0) Sync.tick(p);
    }

    private static void vampireTick(ServerPlayer p, JojoData d, ServerLevel lvl, int t) {
        if (t % 20 == 0) {
            // Sol: queima mesmo de capacete; so a Pedra de Aja ou o protetor solar protegem
            boolean burning = Config.VAMPIRES_BURN.get() && !d.aja && !p.hasEffect(ModEffects.SUN_PROTECTION) && Combat.exposedToSun(p);

            // Sem fome: o sangue substitui a comida.
            // Ao sol a fome cai para 17 para a regeneracao natural nao anular o dano do fogo.
            if (burning) {
                p.getFoodData().setFoodLevel(17);
                p.getFoodData().setSaturation(0.0F);
            } else {
                p.getFoodData().setFoodLevel(20);
                p.getFoodData().setSaturation(5.0F);
            }

            if (d.blood >= 6) {
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, 1, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 60, 0, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.JUMP, 60, 1, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, 0, true, false));
            } else {
                // Sangue baixo: perde os bonus e fica lento (sem Fraqueza, que zerava o dano dos punhos)
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 0, true, false));
                if (d.blood == 0) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, true, false));
            }
            p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false));
            // Pedra de Aja: Forca I + Resistencia I (sangue baixo) ou somados aos bonus do vampiro
            if (d.aja) {
                boolean full = d.blood >= 6; // soma por cima dos bonus de vampiro: Forca III / Resistencia II
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 60, full ? 2 : 0, true, false));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 60, full ? 1 : 0, true, false));
            }

            if (burning) {
                p.setRemainingFireTicks(Math.max(p.getRemainingFireTicks(), 100));
                float sun = Config.SUN_DAMAGE.get().floatValue();
                if (sun > 0.0F && !p.isCreative()) {
                    p.invulnerableTime = 0;
                    p.hurt(p.damageSources().onFire(), sun);
                }
                Combat.msg(p, "sun_burn");
            }
        }
        if (t % 1200 == 0 && d.blood > 0) d.blood--;
        if (d.blood == 0 && t % 80 == 0 && p.getHealth() > 2.0F && !p.isCreative()) {
            p.hurt(p.damageSources().starve(), 1.0F);
        }
    }

    // ============ DANO ============
    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity victim = event.getEntity();
        DamageSource src = event.getSource();

        if (victim instanceof ServerPlayer vp) {
            JojoData vd = vp.getData(ModAttachments.JOJO);
            if (vd.standActive && Stands.exists(vd.stand)) {
                StandPassives.onIncoming(event, vp, vd);
                if (event.isCanceled()) return;
            }
            // Cabeca Sobrevivente (passiva do vampiro): um golpe fatal deixa meio coracao
            if (vd.vampire && VampireTree.unlocked(vd.vampUnlocks, "survive") && vd.blood >= 6
                    && !src.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && event.getAmount() >= vp.getHealth()
                    && com.jojomod.util.Cooldowns.ready(vp, "vampire.survive", 6000)) {
                event.setCanceled(true);
                vd.blood -= 6;
                vp.setHealth(1.0F);
                vp.invulnerableTime = 60;
                vp.clearFire();
                ServerLevel sl = (ServerLevel) vp.level();
                sl.sendParticles(ParticleTypes.SOUL, vp.getX(), vp.getY() + 1.0, vp.getZ(), 40, 0.4, 0.8, 0.4, 0.08);
                sl.playSound(null, vp.blockPosition(), SoundEvents.WITHER_BREAK_BLOCK, SoundSource.PLAYERS, 0.8F, 1.5F);
                vp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 2, false, true));
                Combat.msg(vp, "survive_used");
                com.jojomod.util.Awards.grant(vp, "severed_head");
                return;
            }
        }

        if (Combat.abilityHit) return;
        if (!(src.getEntity() instanceof ServerPlayer att)) return;
        if (src.getDirectEntity() != att || !src.is(DamageTypes.PLAYER_ATTACK)) return; // so corpo a corpo

        JojoData ad = att.getData(ModAttachments.JOJO);

        // Hamon: dano extra contra mortos-vivos e vampiros
        if (ad.hamon && !ad.vampire && Combat.isEvil(victim) && ad.hamonEnergy >= 4) {
            ad.hamonEnergy -= 4;
            event.setAmount(event.getAmount() * 1.5F);
            victim.setRemainingFireTicks(60);
            ((ServerLevel) victim.level()).sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    victim.getX(), victim.getY() + 1, victim.getZ(), 10, 0.3, 0.5, 0.3, 0.2);
        }

        // Vampiro: rouba vida
        if (ad.vampire) att.heal(event.getAmount() * 0.25F);

        // Passivos de Stand ao bater
        if (ad.standActive && Stands.exists(ad.stand)) StandPassives.onMelee(att, victim, ad);
    }

    // ============ MORTE ============
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();

        // Bites the Dust: reviver se morrer por explosao
        if (victim instanceof ServerPlayer vp && event.getSource().is(DamageTypeTags.IS_EXPLOSION)
                && StandAbilities.isArmed(vp)) {
            event.setCanceled(true);
            StandAbilities.rewind(vp);
            return;
        }

        if (event.getSource().getEntity() instanceof ServerPlayer killer) {
            JojoData kd = killer.getData(ModAttachments.JOJO);
            if (kd.standActive && Stands.exists(kd.stand)) {
                Stands.addXp(killer, 4 + (int) (victim.getMaxHealth() / 5.0F));
            }
            net.minecraft.world.item.ItemStack held = killer.getMainHandItem();
            if (held.is(ModItems.VAMPIRE_KNIFE.get()) && event.getSource().getDirectEntity() == killer
                    && !(victim instanceof net.minecraft.world.entity.decoration.ArmorStand)
                    && com.jojomod.item.BloodItems.state(held) == com.jojomod.item.BloodItems.NORMAL) {
                com.jojomod.item.BloodItems.setState(held, com.jojomod.item.BloodItems.BLOOD);
                Combat.msg(killer, "knife_bloodied");
            }
            if (kd.vampire) VampireTree.addXp(killer, VampireTree.xpFor(victim));
            if (victim.getType().is(EntityTypeTags.UNDEAD) || Combat.isEvil(victim)) Quests.onKill(killer);
        }
    }

    /** Bites the Dust: uma explosao de mob perto de quem esta armado = rebobinar o tempo. */
    @SubscribeEvent
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getExplosion().getDirectSourceEntity() instanceof net.minecraft.world.entity.Mob)) return;
        for (Object o : new java.util.ArrayList<>(event.getAffectedEntities())) {
            if (o instanceof ServerPlayer sp && StandAbilities.isArmed(sp)) {
                event.getAffectedEntities().remove(sp);
                StandAbilities.rewind(sp);
            }
        }
    }

    // ============ SANGUE: vampiros nao comem ============
    @SubscribeEvent
    public static void onUseItemStart(LivingEntityUseItemEvent.Start event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = event.getItem();
        if (!p.getData(ModAttachments.JOJO).vampire) return;
        if (stack.has(DataComponents.FOOD) && !stack.is(ModItems.ROKAKAKA.get()) && !vampireCanEat(stack)) {
            event.setCanceled(true);
            Combat.msg(p, "vampire_no_food");
        }
    }

    /** Carne crua, peixe cru (menos baiacu) e carne podre o vampiro come sem problemas. */
    private static boolean vampireCanEat(ItemStack s) {
        return s.is(net.minecraft.world.item.Items.BEEF) || s.is(net.minecraft.world.item.Items.PORKCHOP)
                || s.is(net.minecraft.world.item.Items.CHICKEN) || s.is(net.minecraft.world.item.Items.MUTTON)
                || s.is(net.minecraft.world.item.Items.RABBIT) || s.is(net.minecraft.world.item.Items.ROTTEN_FLESH)
                || s.is(net.minecraft.world.item.Items.COD) || s.is(net.minecraft.world.item.Items.SALMON)
                || s.is(net.minecraft.world.item.Items.TROPICAL_FISH);
    }

    @SubscribeEvent
    public static void onUseItemFinish(LivingEntityUseItemEvent.Finish event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!p.getData(ModAttachments.JOJO).vampire || !vampireCanEat(event.getItem())) return;
        // sem Fome/Veneno da carne crua ou podre
        p.removeEffect(MobEffects.HUNGER);
        p.removeEffect(MobEffects.POISON);
        // carne crua / podre regenera um pouco de sangue
        ItemStack eaten = event.getItem();
        int blood = eaten.is(net.minecraft.world.item.Items.ROTTEN_FLESH) ? 1
                : (eaten.is(net.minecraft.world.item.Items.COD) || eaten.is(net.minecraft.world.item.Items.SALMON)
                || eaten.is(net.minecraft.world.item.Items.TROPICAL_FISH)) ? 2 : 3;
        Combat.addBlood(p, blood);
    }

    // ============ MORTE DO JOGADOR / LOGIN ============
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        if (event.isWasDeath()) {
            JojoData old = event.getOriginal().getData(ModAttachments.JOJO);
            JojoData copy = old.copy();
            copy.standActive = false;
            copy.blood = Math.max(copy.blood, 10);
            event.getEntity().setData(ModAttachments.JOJO, copy);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Sync.forget(sp);
            StandManager.remove(sp);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Sync.forget(sp);
            Sync.tick(sp);
        }
    }
}
