package com.jojomod;

import com.jojomod.data.JojoData;
import com.jojomod.util.Awards;
import com.jojomod.util.Combat;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

/** Dados dos Stands: cada Stand tem a sua propria lista de habilidades (quantidade livre). */
public final class Stands {
    public static final List<String> IDS = List.of(
            "star_platinum", "the_world", "crazy_diamond", "killer_queen", "gold_experience", "magicians_red");
    private static final int[] WEIGHTS = {10, 5, 10, 8, 8, 10};

    /** c = combate, q = utilidade, p = passiva. c1 e p1 sao gratuitas. */
    private static final Map<String, List<String>> LAYOUT = Map.of(
            "star_platinum", List.of("c1", "c2", "c3", "c4", "c5", "c6", "q1", "q2", "p1", "p2"),
            "the_world", List.of("c1", "c2", "c3", "c4", "c5", "c6", "q1", "q2", "p1", "p2"),
            "crazy_diamond", List.of("c1", "c2", "c3", "c4", "q1", "q2", "p1", "p2"),
            "killer_queen", List.of("c1", "c2", "c3", "c4", "c5", "c6", "q1", "q2", "p1", "p2"),
            "gold_experience", List.of("c1", "c2", "c3", "c4", "c5", "c6", "q1", "q2", "p1", "p2"),
            "magicians_red", List.of("c1", "c2", "c3", "c4", "c5", "c6", "q1", "q2", "p1", "p2"));

    public static final String[] STAT_KEYS = {"power", "speed", "range", "durability", "precision", "potential"};
    public static final int MAX_STAT = 5;
    /** Notas canonicas (anime) de cada Stand: poder, velocidade, alcance, durabilidade, precisao, potencial. A=5 ... E=1. */
    private static final Map<String, int[]> CAPS = Map.of(
            "star_platinum", new int[] {5, 5, 3, 5, 5, 5},
            "the_world", new int[] {5, 5, 3, 5, 4, 4},
            "crazy_diamond", new int[] {5, 5, 2, 4, 3, 4},
            "killer_queen", new int[] {5, 4, 3, 4, 4, 3},
            "gold_experience", new int[] {3, 5, 3, 3, 3, 5},
            "magicians_red", new int[] {4, 4, 4, 4, 2, 3});

    /** Nivel maximo de um atributo para o Stand (a nota canonica dele). */
    public static int cap(String stand, int idx) {
        int[] c = CAPS.get(stand);
        return c == null || idx < 0 || idx >= c.length ? MAX_STAT : c[idx];
    }

    public static String grade(int level) {
        return switch (Math.min(MAX_STAT, level)) {
            case 5 -> "A";
            case 4 -> "B";
            case 3 -> "C";
            case 2 -> "D";
            case 1 -> "E";
            default -> "-";
        };
    }

    private static final int[] COMBAT_COSTS = {0, 100, 250, 500, 1000, 1500};

    private Stands() {}

    public static boolean exists(String id) {
        return IDS.contains(id);
    }

    public static String random(RandomSource r) {
        int total = 0;
        for (int w : WEIGHTS) total += w;
        int roll = r.nextInt(total);
        for (int i = 0; i < IDS.size(); i++) {
            roll -= WEIGHTS[i];
            if (roll < 0) return IDS.get(i);
        }
        return IDS.get(0);
    }

    // ---------- layout ----------
    public static List<String> slots(String stand) {
        return LAYOUT.getOrDefault(stand, List.of());
    }

    public static boolean isPassive(String slot) {
        return slot.startsWith("p");
    }

    /** Habilidades que vao para a hotbar (combate + utilidade). */
    public static List<String> activeSlots(String stand) {
        List<String> out = new ArrayList<>();
        for (String s : slots(stand)) if (!isPassive(s)) out.add(s);
        return out;
    }

    /** Tudo que se compra na arvore (exceto c1 e p1). */
    public static List<String> unlockables(String stand) {
        List<String> out = new ArrayList<>();
        for (String s : slots(stand)) if (!s.equals("c1") && !s.equals("p1")) out.add(s);
        return out;
    }

    public static int bit(String stand, String slot) {
        return unlockables(stand).indexOf(slot);
    }

    public static boolean unlocked(String stand, String slot, int unlocks) {
        int b = bit(stand, slot);
        return b < 0 || (unlocks & (1 << b)) != 0;
    }

    public static int unlockCost(String stand, String slot) {
        if (slot.startsWith("c")) {
            int n = Integer.parseInt(slot.substring(1)) - 1;
            int cost = COMBAT_COSTS[Math.max(0, Math.min(n, COMBAT_COSTS.length - 1))];
            if (stand.equals("killer_queen") && slot.equals("c6")) cost = 2000; // Bites the Dust
            return cost;
        }
        return switch (slot) {
            case "q1" -> 150;
            case "q2" -> 400;
            case "p2" -> 300;
            default -> 0;
        };
    }

    /** Habilidade de combate anterior que precisa estar desbloqueada. */
    public static String prereq(String stand, String slot) {
        if (!slot.startsWith("c")) return null;
        int n = Integer.parseInt(slot.substring(1));
        return n >= 3 ? "c" + (n - 1) : null;
    }

    public static int statCost(int currentLevel) {
        return 60 * (currentLevel + 1);
    }

    /** Estamina maxima (barra de todos os Stands): cresce com o nivel do Stand. */
    public static int maxBreath(JojoData d) {
        return Math.min(400, 100 + 10 * d.level());
    }

    // ---------- bonus dos atributos (servidor) ----------
    private static JojoData data(ServerPlayer p) {
        return p.getData(ModAttachments.JOJO);
    }

    public static float dmg(ServerPlayer p, float base) {
        return base * (1.0F + 0.08F * data(p).stat(0));
    }

    public static int cd(ServerPlayer p, int ticks) {
        return Math.max(10, (int) (ticks * (1.0 - 0.06 * data(p).stat(1))));
    }

    public static double range(ServerPlayer p, double base) {
        return base + 0.5 * data(p).stat(2);
    }

    public static double passiveChance(ServerPlayer p, double base) {
        JojoData d = data(p);
        return Math.min(0.95, base + 0.02 * (d.level() - 1) + 0.03 * d.stat(4));
    }

    public static float durabilityFactor(ServerPlayer p) {
        return 1.0F - 0.02F * data(p).stat(3);
    }

    public static void addXp(ServerPlayer p, int amount) {
        JojoData d = data(p);
        if (d.stand.isEmpty()) return;
        d.standXp += (int) Math.ceil(amount * (1.0 + 0.1 * d.stat(5)));
    }

    // ---------- arvore ----------
    public static void buy(ServerPlayer p, String node) {
        JojoData d = data(p);
        if (d.stand.isEmpty() || node == null || node.length() < 2) return;
        int idx;
        try {
            idx = Integer.parseInt(node.substring(1));
        } catch (NumberFormatException e) {
            return;
        }

        if (node.charAt(0) == 'u') {
            List<String> list = unlockables(d.stand);
            if (idx < 0 || idx >= list.size()) return;
            String slot = list.get(idx);
            if ((d.standUnlocks & (1 << idx)) != 0) {
                Combat.msg(p, "already_unlocked");
                return;
            }
            String pre = prereq(d.stand, slot);
            if (pre != null && !unlocked(d.stand, pre, d.standUnlocks)) {
                Combat.msg(p, "need_previous");
                return;
            }
            int cost = unlockCost(d.stand, slot);
            if (d.standXp < cost) {
                Combat.msg(p, "not_enough_xp", cost);
                return;
            }
            d.standXp -= cost;
            d.standUnlocks |= (1 << idx);
            if (!isPassive(slot)) Hotbar.add(d, d.stand + "." + slot);
            Combat.msg(p, "unlocked", Component.translatable("ability.jojomod." + d.stand + "." + slot));
            if (slot.equals("c5") || slot.equals("c6") || (d.stand.equals("crazy_diamond") && slot.equals("c4"))) Awards.grant(p, "diamond_is_unbreakable");
        } else if (node.charAt(0) == 's') {
            if (idx < 0 || idx >= STAT_KEYS.length) return;
            int lvl = d.stat(idx);
            if (lvl >= cap(d.stand, idx)) {
                Combat.msg(p, "stat_cap", grade(cap(d.stand, idx)));
                return;
            }
            int cost = statCost(lvl);
            if (d.standXp < cost) {
                Combat.msg(p, "not_enough_xp", cost);
                return;
            }
            d.standXp -= cost;
            d.setStat(idx, lvl + 1);
            Combat.msg(p, "stat_up", Component.translatable("stat.jojomod." + STAT_KEYS[idx]), lvl + 1);
        }
    }
}
