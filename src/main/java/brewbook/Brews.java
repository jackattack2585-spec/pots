package brewbook;

import java.util.*;

/** Vanilla brewing graph. Plain Java with no Minecraft imports. Ids omit "minecraft:". */
public final class Brews {
    public enum Form {
        DRINK("potion", "Drink"), SPLASH("splash_potion", "Splash"), LINGER("lingering_potion", "Linger");
        public final String item, label;
        Form(String item, String label) { this.item = item; this.label = label; }
    }
    public enum Kind { POSITIVE, NEGATIVE, UTILITY, BASE }
    public record Step(String ingredient, Form form, String potion) {}
    public record Potion(String id, String name, Kind kind, String info) {
        public boolean extended() { return id.startsWith("long_"); }
        public boolean levelTwo() { return id.startsWith("strong_"); }
    }

    public static final Map<String, Potion> POTIONS = new LinkedHashMap<>();
    private static final Map<String, List<String[]>> EDGES = new HashMap<>();

    private static void edge(String from, String ingredient, String to) {
        EDGES.computeIfAbsent(from, k -> new ArrayList<>()).add(new String[] {ingredient, to});
    }
    private static void add(String id, String name, Kind kind, String info) {
        POTIONS.put(id, new Potion(id, name, kind, info));
    }
    /** An effect with its optional extended and level II forms (null when absent). */
    private static void effect(String base, String ingredient, String id, String name, Kind kind,
                               String time, String longTime, String strongTime) {
        add(id, name, kind, time);
        if (base != null) edge(base, ingredient, id);
        if (longTime != null) {
            add("long_" + id, name + " +", kind, longTime);
            edge(id, "redstone", "long_" + id);
        }
        if (strongTime != null) {
            add("strong_" + id, name + " II", kind, strongTime);
            edge(id, "glowstone_dust", "strong_" + id);
        }
    }

    static {
        add("awkward", "Awkward", Kind.BASE, "No effect. Base for most potions");
        add("thick", "Thick", Kind.BASE, "No effect");
        add("mundane", "Mundane", Kind.BASE, "No effect");
        edge("water", "nether_wart", "awkward");
        edge("water", "glowstone_dust", "thick");
        edge("water", "redstone", "mundane");
        effect("awkward", "golden_carrot", "night_vision", "Night Vision", Kind.UTILITY, "3:00", "8:00", null);
        effect(null, null, "invisibility", "Invisibility", Kind.UTILITY, "3:00", "8:00", null);
        effect("awkward", "magma_cream", "fire_resistance", "Fire Resistance", Kind.POSITIVE, "3:00", "8:00", null);
        effect("awkward", "rabbit_foot", "leaping", "Leaping", Kind.UTILITY, "3:00", "8:00", "1:30");
        effect("awkward", "sugar", "swiftness", "Swiftness", Kind.POSITIVE, "3:00", "8:00", "1:30");
        effect(null, null, "slowness", "Slowness", Kind.NEGATIVE, "1:30", "4:00", "0:20 (level IV)");
        effect("awkward", "pufferfish", "water_breathing", "Water Breathing", Kind.UTILITY, "3:00", "8:00", null);
        effect("awkward", "glistering_melon_slice", "healing", "Healing", Kind.POSITIVE, "Instant", null, "Instant");
        effect(null, null, "harming", "Harming", Kind.NEGATIVE, "Instant", null, "Instant");
        effect("awkward", "spider_eye", "poison", "Poison", Kind.NEGATIVE, "0:45", "1:30", "0:21");
        effect("awkward", "ghast_tear", "regeneration", "Regeneration", Kind.POSITIVE, "0:45", "1:30", "0:22");
        effect("awkward", "blaze_powder", "strength", "Strength", Kind.POSITIVE, "3:00", "8:00", "1:30");
        effect("water", "fermented_spider_eye", "weakness", "Weakness", Kind.NEGATIVE, "1:30", "4:00", null);
        effect("awkward", "phantom_membrane", "slow_falling", "Slow Falling", Kind.UTILITY, "1:30", "4:00", null);
        effect("awkward", "turtle_helmet", "turtle_master", "Turtle Master", Kind.UTILITY,
               "0:20 (Slowness IV, Resistance III)", "0:40", "0:20 (Slowness VI, Resistance IV)");
        effect("awkward", "breeze_rod", "wind_charged", "Wind Charged", Kind.NEGATIVE, "3:00", null, null);
        effect("awkward", "cobweb", "weaving", "Weaving", Kind.NEGATIVE, "3:00", null, null);
        effect("awkward", "slime_block", "oozing", "Oozing", Kind.NEGATIVE, "3:00", null, null);
        effect("awkward", "stone", "infested", "Infested", Kind.NEGATIVE, "3:00", null, null);
        String f = "fermented_spider_eye";
        edge("night_vision", f, "invisibility");
        edge("long_night_vision", f, "long_invisibility");
        for (String s : new String[] {"swiftness", "leaping"}) {
            edge(s, f, "slowness");
            edge("long_" + s, f, "long_slowness");
        }
        edge("healing", f, "harming");
        edge("strong_healing", f, "strong_harming");
        edge("poison", f, "harming");
        edge("long_poison", f, "harming");
        edge("strong_poison", f, "strong_harming");
    }

    /** Every vanilla mix in all three bottle types, including the two bottle upgrades. */
    public static List<Book.Recipe> vanilla() {
        List<Book.Recipe> out = new ArrayList<>();
        EDGES.forEach((from, list) -> {
            for (String[] e : list)
                for (Form f : Form.values()) out.add(new Book.Recipe(key(f, from), "minecraft:" + e[0], key(f, e[1])));
        });
        List<String> all = new ArrayList<>(POTIONS.keySet());
        all.add("water");
        for (String p : all) {
            out.add(new Book.Recipe(key(Form.DRINK, p), "minecraft:gunpowder", key(Form.SPLASH, p)));
            out.add(new Book.Recipe(key(Form.SPLASH, p), "minecraft:dragon_breath", key(Form.LINGER, p)));
        }
        return out;
    }

    public static String key(Form form, String potion) { return "minecraft:" + form.item + "|minecraft:" + potion; }
}
