package brewbook;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;

/** Settings and favorites, kept between visits and restarts. */
final class State {
    static boolean open = true, craftableOnly = false, serverRecipes = true;
    static int form = 0, variant = 0, kind = 0, batches = 1, route = 0;
    static String search = "", selected = null;
    static final Set<String> favorites = new LinkedHashSet<>();

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("brewbook.properties"); }

    static void load() {
        try (var in = Files.newInputStream(file())) {
            Properties p = new Properties();
            p.load(in);
            open = Boolean.parseBoolean(p.getProperty("open", "true"));
            serverRecipes = Boolean.parseBoolean(p.getProperty("serverRecipes", "true"));
            for (String f : p.getProperty("favorites", "").split("\n"))
                if (!f.isBlank()) favorites.add(f);
        } catch (IOException ignored) { /* first run */ }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("open", String.valueOf(open));
        p.setProperty("favorites", String.join("\n", favorites));
        p.setProperty("serverRecipes", String.valueOf(serverRecipes));
        try (var out = Files.newOutputStream(file())) { p.store(out, "Brew Book"); }
        catch (IOException e) { System.err.println("Brew Book could not save: " + e); }
    }
}
