package brewbook;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Where the stand and the book go. */
public final class Layout {
    public static int windowWidth() { return Minecraft.getInstance().getWindow().getGuiScaledWidth(); }

    static float scale(int sw, int sh) {
        return Math.min(1f, Math.min((sw - 178f) / BrewPanel.WIDTH, (float) sh / BrewPanel.BOOK_H));
    }

    /** The stand's left edge: centred when the book is closed, shifted right like the crafting table when open. */
    static int left(int sw, int sh) {
        if (!State.open) return (sw - 176) / 2;
        int book = (int) (BrewPanel.WIDTH * scale(sw, sh));
        return sw >= 379 ? 177 + (sw - 376) / 2 : (sw - 176 - book - 2) / 2 + book + 2;
    }

    /** Runs before the screen lays itself out, so slots, background and labels all agree. */
    public static void shift(Screen screen) {
        int sw = windowWidth();
        screen.width = sw + 2 * (left(sw, screen.height) - (sw - 176) / 2);
    }
}
