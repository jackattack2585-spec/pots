package brewbook;

import java.util.*;

/** Built-in vanilla recipes for the other stations. Plain Java, no Minecraft imports. */
public final class Guides {
    /** slots: the items accepted by each input slot, in menu order. "#id" means an item tag. */
    public record Entry(String name, String icon, String note, List<List<String>> slots) {}

    private static List<String> mc(String... ids) {
        return Arrays.stream(ids).map(s -> s.startsWith("#") ? "#minecraft:" + s.substring(1) : "minecraft:" + s).toList();
    }
    private static String title(String id) {
        StringBuilder out = new StringBuilder();
        for (String w : id.split("_"))
            out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return out.toString();
    }

    private static final String[] TOOLS = {"sword", "pickaxe", "axe", "shovel", "hoe", "spear"};
    private static final String[] ARMOR = {"helmet", "chestplate", "leggings", "boots"};

    private static List<String> gear(String material, String[]... kinds) {
        List<String> out = new ArrayList<>();
        for (String[] group : kinds) for (String k : group) out.add(material + "_" + k);
        return out;
    }

    public static List<Entry> smithing() {
        List<Entry> out = new ArrayList<>();
        List<String> upgrades = gear("", TOOLS, ARMOR, new String[] {"horse_armor", "nautilus_armor"});
        for (String g : upgrades)
            out.add(new Entry(title("netherite" + g), "minecraft:netherite" + g, "Netherite upgrade",
                    List.of(mc("netherite_upgrade_smithing_template"), mc("diamond" + g), mc("netherite_ingot"))));
        for (String t : ("sentry dune coast wild ward eye vex tide snout rib spire wayfinder shaper silence "
                + "raiser host flow bolt").split(" ")) {
            String template = t + "_armor_trim_smithing_template";
            out.add(new Entry(title(t) + " Trim", "minecraft:" + template, "Decorates armor",
                    List.of(mc(template), mc("#trimmable_armor"), mc("#trim_materials"))));
        }
        return out;
    }

    public static List<Entry> anvil() {
        List<Entry> out = new ArrayList<>();
        repair(out, "#planks", add(gear("wooden", TOOLS), "shield"));
        repair(out, "#stone_tool_materials", gear("stone", TOOLS));
        repair(out, "copper_ingot", gear("copper", TOOLS, ARMOR));
        repair(out, "iron_ingot", gear("iron", TOOLS, ARMOR));
        repair(out, "iron_ingot", gear("chainmail", ARMOR));
        repair(out, "gold_ingot", gear("golden", TOOLS, ARMOR));
        repair(out, "diamond", gear("diamond", TOOLS, ARMOR));
        repair(out, "netherite_ingot", gear("netherite", TOOLS, ARMOR));
        repair(out, "leather", gear("leather", ARMOR));
        repair(out, "phantom_membrane", List.of("elytra"));
        repair(out, "turtle_scute", List.of("turtle_helmet"));
        repair(out, "armadillo_scute", List.of("wolf_armor"));
        repair(out, "breeze_rod", List.of("mace"));
        return out;
    }
    private static List<String> add(List<String> list, String extra) { list.add(extra); return list; }
    private static void repair(List<Entry> out, String material, List<String> items) {
        for (String item : items)
            out.add(new Entry("Repair " + title(item), "minecraft:" + item, "Costs experience levels",
                    List.of(mc(item), mc(material))));
    }

    public static List<Entry> cartography() {
        return List.of(
                new Entry("Zoom Out Map", "minecraft:paper", "Covers a larger area", List.of(mc("filled_map"), mc("paper"))),
                new Entry("Copy Map", "minecraft:map", "Makes a second copy", List.of(mc("filled_map"), mc("map"))),
                new Entry("Lock Map", "minecraft:glass_pane", "Stops it updating", List.of(mc("filled_map"), mc("glass_pane"))));
    }

    public static List<Entry> loom() {
        List<String> dyes = new ArrayList<>();
        for (String c : ("white light_gray gray black brown red orange yellow lime green cyan light_blue blue "
                + "purple magenta pink").split(" ")) dyes.add("minecraft:" + c + "_dye");
        List<Entry> out = new ArrayList<>();
        for (String p : ("flower creeper skull mojang globe piglin flow guster field_masoned bordure_indented").split(" "))
            out.add(new Entry(title(p) + " Pattern", "minecraft:" + p + "_banner_pattern", "The pattern item is not used up",
                    List.of(mc("#banners"), dyes, mc(p + "_banner_pattern"))));
        return out;
    }

    /** Whether the counted items can fill every slot at once. */
    public static boolean canMake(List<List<String>> slots, Map<String, Integer> have) {
        Map<String, Integer> left = new HashMap<>(have);
        for (List<String> accepted : slots) {
            if (accepted.isEmpty()) continue;
            String found = accepted.stream().filter(id -> left.getOrDefault(id, 0) > 0).findFirst().orElse(null);
            if (found == null) return false;
            left.merge(found, -1, Integer::sum);
        }
        return true;
    }
}
