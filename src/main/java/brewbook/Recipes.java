package brewbook;

import brewbook.Brews.Kind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.alchemy.PotionContents;

/** The client's recipe set: built-in vanilla, or whatever the server shared. */
final class Recipes {
    private static final Book VANILLA = new Book(Brews.vanilla());
    private static final List<String> received = new ArrayList<>();
    private static Book server;
    private static final Map<String, ItemStack> stacks = new HashMap<>();

    private static final List<Guides.Entry> smithing = new ArrayList<>();

    static List<Guides.Entry> smithing() {
        return State.serverRecipes && !smithing.isEmpty() ? smithing : Guides.smithing();
    }
    static boolean hasServer() { return server != null; }
    static Book book() { return server != null && State.serverRecipes ? server : VANILLA; }
    static void clear() { received.clear(); server = null; stacks.clear(); smithing.clear(); }

    static void receive(RecipesPayload payload) {
        if (payload.first()) clear();
        received.addAll(payload.recipes());
        smithing.clear();
        List<Book.Recipe> list = new ArrayList<>();
        var ops = Minecraft.getInstance().level.registryAccess().createSerializationContext(JsonOps.INSTANCE);
        for (String text : received) {
            try {
                JsonObject json = JsonParser.parseString(text).getAsJsonObject();
                if (json.get("type").getAsString().startsWith("minecraft:smithing")) {
                    addSmithing(json);
                    continue;
                }
                ItemStack out = ItemStack.CODEC.parse(ops, json.get("output")).result().orElse(ItemStack.EMPTY);
                List<String> reagents = items(json.getAsJsonObject("reagent"));
                List<String> inputs = inputKeys(json.getAsJsonObject("input"));
                if (out.isEmpty() || reagents.isEmpty() || inputs.isEmpty()) {
                    System.err.println("Brew Book cannot show a server recipe: " + text);
                    continue;
                }
                String outKey = key(out);
                stacks.put(outKey, out);
                for (String in : inputs)
                    for (String reagent : reagents) list.add(new Book.Recipe(in, reagent, outKey));
            } catch (RuntimeException e) {
                System.err.println("Brew Book skipped a server recipe: " + e);
            }
        }
        // Never show an empty book: fall back to vanilla if nothing can be brewed from water.
        Book book = new Book(list);
        boolean usable = book.outputs().stream().anyMatch(k -> !k.equals(Book.WATER) && !book.routes(k).isEmpty());
        server = usable ? book : null;
        if (!usable && received.stream().anyMatch(t -> t.contains("\"minecraft:brewing\"")))
            System.err.println("Brew Book could not read the server recipes, for example: " + received.get(0));
    }

    private static void addSmithing(JsonObject json) {
        List<String> template = ingredient(json.get("template"));
        List<List<String>> slots = List.of(template, ingredient(json.get("base")), ingredient(json.get("addition")));
        String icon, name, note;
        if (json.has("result")) {
            icon = id(json.getAsJsonObject("result").get("id").getAsString());
            name = item(icon).getHoverName().getString();
            note = "Smithing upgrade";
        } else {
            if (template.isEmpty()) return;
            icon = template.get(0);
            String path = icon.substring(icon.indexOf(':') + 1).replace("_armor_trim_smithing_template", "");
            name = Character.toUpperCase(path.charAt(0)) + path.substring(1).replace('_', ' ') + " Trim";
            note = "Decorates armor";
        }
        smithing.add(new Guides.Entry(name, icon, note, slots));
    }
    /** An item id, a "#tag", or a list of either. */
    private static List<String> ingredient(JsonElement e) {
        List<String> out = new ArrayList<>();
        if (e == null) return out;
        if (e.isJsonArray()) e.getAsJsonArray().forEach(x -> out.addAll(ingredient(x)));
        else if (e.isJsonPrimitive()) {
            String s = e.getAsString();
            out.add(s.startsWith("#") ? "#" + id(s.substring(1)) : id(s));
        } else if (e.getAsJsonObject().has("item")) out.add(id(e.getAsJsonObject().get("item").getAsString()));
        else if (e.getAsJsonObject().has("tag")) out.add("#" + id(e.getAsJsonObject().get("tag").getAsString()));
        return out;
    }

    private static String id(String s) { return s.indexOf(':') < 0 ? "minecraft:" + s : s; }
    /** The items an ingredient accepts, with tags expanded. */
    private static List<String> items(JsonObject slot) {
        List<String> out = new ArrayList<>();
        for (String s : ingredient(slot.get("item"))) {
            if (!s.startsWith("#")) out.add(s);
            else {
                var tag = TagKey.create(Registries.ITEM, Identifier.parse(s.substring(1)));
                for (var h : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
                    out.add(BuiltInRegistries.ITEM.getKey(h.value()).toString());
            }
        }
        return out;
    }

    /** Every "item|potion" key the input slot accepts. */
    private static List<String> inputKeys(JsonObject input) {
        List<String> potions = new ArrayList<>();
        JsonElement predicate = input.get("potion_contents");
        boolean any = predicate == null;
        if (predicate != null && predicate.isJsonObject()) {
            JsonObject o = predicate.getAsJsonObject();
            // Effect-only conditions cannot be turned into a list of potions.
            if (!o.has("potion") && !o.has("potions")) return List.of();
            predicate = o.get(o.has("potion") ? "potion" : "potions");
        }
        for (String s : ingredient(predicate)) {
            if (!s.startsWith("#")) potions.add(s);
            else {
                var tag = TagKey.create(Registries.POTION, Identifier.parse(s.substring(1)));
                for (var h : BuiltInRegistries.POTION.getTagOrEmpty(tag))
                    h.unwrapKey().ifPresent(k -> potions.add(k.identifier().toString()));
            }
        }
        List<String> out = new ArrayList<>();
        for (String item : items(input)) {
            if (!any) potions.forEach(p -> out.add(item + "|" + p));
            else {
                out.add(item + "|");
                // With no condition, a bottle takes every potion.
                if (item.endsWith("potion"))
                    BuiltInRegistries.POTION.keySet().forEach(p -> out.add(item + "|" + p));
            }
        }
        return out;
    }

    static String itemId(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).toString(); }
    static ItemStack item(String id) { return new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(id))); }

    static String key(ItemStack s) {
        PotionContents c = s.get(DataComponents.POTION_CONTENTS);
        String content = "";
        if (c != null) {
            if (c.potion().isPresent() && c.customEffects().isEmpty())
                content = c.potion().get().unwrapKey().map(k -> k.identifier().toString()).orElse("");
            else if (!c.equals(PotionContents.EMPTY)) content = "custom:" + c;
        }
        return itemId(s) + "|" + content;
    }

    static ItemStack stack(String key) {
        ItemStack known = stacks.get(key);
        if (known != null) return known;
        ItemStack base = item(Book.item(key));
        String content = Book.content(key);
        if (content.isEmpty() || content.startsWith("custom:")) return base;
        return BuiltInRegistries.POTION.get(Identifier.parse(content))
                .map(h -> PotionContents.createItemStack(base.getItem(), h)).orElse(base);
    }

    private static Brews.Potion vanilla(String key) {
        String c = Book.content(key);
        return c.startsWith("minecraft:") ? Brews.POTIONS.get(c.substring(10)) : null;
    }
    static String name(String key) {
        var v = vanilla(key);
        return v != null ? v.name() : stack(key).getHoverName().getString();
    }
    private static Iterable<MobEffectInstance> effects(String key) {
        PotionContents c = stack(key).get(DataComponents.POTION_CONTENTS);
        return c == null ? List.of() : c.getAllEffects();
    }
    static String info(String key) {
        var v = vanilla(key);
        if (v != null) return v.info();
        List<String> parts = new ArrayList<>();
        for (MobEffectInstance e : effects(key)) {
            int sec = e.getDuration() / 20;
            parts.add(e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1)
                    + String.format(" (%d:%02d)", sec / 60, sec % 60));
        }
        return parts.isEmpty() ? "Custom recipe" : String.join(", ", parts);
    }
    /** Everything a name search matches: short name, item name and effect names. */
    static String searchText(String key) {
        StringBuilder s = new StringBuilder(name(key)).append('\n').append(stack(key).getHoverName().getString());
        for (MobEffectInstance e : effects(key))
            s.append('\n').append(e.getEffect().value().getDisplayName().getString());
        return s.toString().toLowerCase(Locale.ROOT);
    }
    static Kind kind(String key) {
        var v = vanilla(key);
        if (v != null) return v.kind();
        Kind kind = Kind.BASE;
        for (MobEffectInstance e : effects(key)) {
            var category = e.getEffect().value().getCategory();
            if (category == MobEffectCategory.HARMFUL) return Kind.NEGATIVE;
            kind = category == MobEffectCategory.BENEFICIAL ? Kind.POSITIVE : Kind.UTILITY;
        }
        return kind;
    }
}
