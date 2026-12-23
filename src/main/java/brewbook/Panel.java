package brewbook;

import net.minecraft.client.gui.components.Button;

/** What the screen wiring needs from either book. */
interface Panel {
    void attach(Button toggle);
    void searched(String text);
    void scroll(int by);
    boolean contains(double x, double y);
}
