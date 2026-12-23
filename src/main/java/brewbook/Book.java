package brewbook;

import java.util.*;

/** A brewing graph. Keys are "item|potion". Plain Java, no Minecraft imports. */
public final class Book {
    public record Recipe(String in, String reagent, String out) {}
    public static final String WATER = "minecraft:potion|minecraft:water";

    private final Map<String, List<Recipe>> from = new HashMap<>();
    private final Set<String> outputs = new LinkedHashSet<>();
    private final Map<String, List<List<Recipe>>> cache = new HashMap<>();

    public Book(List<Recipe> recipes) {
        for (Recipe r : recipes) {
            from.computeIfAbsent(r.in(), k -> new ArrayList<>()).add(r);
            outputs.add(r.out());
        }
    }
    public Set<String> outputs() { return outputs; }
    public static String item(String key) { return key.substring(0, key.indexOf('|')); }
    public static String content(String key) { return key.substring(key.indexOf('|') + 1); }

    /** Routes from a water bottle, shortest first. */
    public List<List<Recipe>> routes(String goal) {
        return cache.computeIfAbsent(goal, g -> {
            List<List<Recipe>> found = new ArrayList<>();
            search(WATER, g, found);
            // Custom recipes can start from something else, such as a bucket.
            if (found.isEmpty() && !g.equals(WATER))
                for (String start : from.keySet())
                    if (!outputs.contains(start)) search(start, g, found);
            found.sort(Comparator.comparingInt(r -> r.size()));
            return found.size() > 12 ? new ArrayList<>(found.subList(0, 12)) : found;
        });
    }
    private void search(String start, String goal, List<List<Recipe>> found) {
        walk(start, goal, new ArrayList<>(), new HashSet<>(Set.of(start)), found, new int[] {20000});
    }
    private void walk(String at, String goal, List<Recipe> path, Set<String> seen,
                      List<List<Recipe>> found, int[] budget) {
        if (at.equals(goal)) { found.add(new ArrayList<>(path)); return; }
        if (path.size() >= 8 || budget[0]-- <= 0) return;
        for (Recipe r : from.getOrDefault(at, List.of())) {
            // Only change the bottle type once the potion itself is right, so routes don't multiply.
            boolean bottleOnly = !content(r.in()).isEmpty() && content(r.in()).equals(content(r.out()));
            if (bottleOnly && !content(r.out()).equals(content(goal))) continue;
            if (!seen.add(r.out())) continue;
            path.add(r);
            walk(r.out(), goal, path, seen, found, budget);
            path.remove(path.size() - 1);
            seen.remove(r.out());
        }
    }

    /** Steps already done, judged by the furthest matching bottle held. */
    public static int progress(List<Recipe> route, Set<String> bottles) {
        for (int i = route.size() - 1; i >= 0; i--) if (bottles.contains(route.get(i).out())) return i + 1;
        return 0;
    }
    /** Ingredients left. One ingredient serves a stand load of up to 3 bottles. */
    public static Map<String, Integer> needs(List<Recipe> route, int done, int batches) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (Recipe r : route.subList(done, route.size())) m.merge(r.reagent(), batches, Integer::sum);
        return m;
    }
}
