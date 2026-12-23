package brewbook;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.*;

/** Which screens get a book. */
public final class Stations {
    public static String of(Screen s) {
        if (s instanceof BrewingStandScreen) return "brewing";
        if (s instanceof SmithingScreen) return "smithing";
        if (s instanceof AnvilScreen) return "anvil";
        if (s instanceof StonecutterScreen) return "stonecutter";
        if (s instanceof CartographyTableScreen) return "cartography";
        if (s instanceof LoomScreen) return "loom";
        return null;
    }

    /** An empty spot for the book button, from the station's top left corner. */
    static int[] button(String station) {
        return switch (station) {
            case "smithing" -> new int[] {66, 24};
            case "anvil" -> new int[] {4, 48};
            case "stonecutter" -> new int[] {18, 54};
            case "cartography" -> new int[] {38, 14};
            case "loom" -> new int[] {40, 46};
            default -> new int[] {5, 50};
        };
    }
}
