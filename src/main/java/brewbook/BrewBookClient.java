package brewbook;

import com.mojang.blaze3d.platform.InputConstants;
import brewbook.mixin.ContainerAccessor;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.*;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.WidgetSprites;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.network.chat.Component;

public final class BrewBookClient implements ClientModInitializer {
    /** The screen the book was last added to, and what was added. */
    private Screen lastScreen;
    private List<AbstractWidget> added = List.of();

    @Override
    public void onInitializeClient() {
        State.load();
        ClientPlayNetworking.registerGlobalReceiver(RecipesPayload.TYPE, (payload, context) -> Recipes.receive(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, mc) -> { Recipes.clear(); State.selected = null; });
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            String station = Stations.of(screen);
            if (station == null) return;
            EditBox search = new EditBox(mc.font, 0, 0, 81, 14, Component.literal("Search"));
            search.setHint(Component.literal("Search..."));
            State.search = "";
            AbstractWidget book = screen instanceof BrewingStandScreen brewing
                    ? new BrewPanel(brewing, search)
                    : new StationPanel((AbstractContainerScreen<?>) screen, station, search);
            Panel panel = (Panel) book;
            search.setResponder(panel::searched);
            // Opening or closing moves the whole stand, so the screen is laid out again.
            boolean[] rebuild = {false};
            ScreenEvents.afterTick(screen).register(s -> {
                if (!rebuild[0]) return;
                rebuild[0] = false;
                s.resize(Layout.windowWidth(), s.height);
            });
            // The same green book button the crafting table uses.
            ImageButton toggle = new ImageButton(0, 0, 20, 18, new WidgetSprites(
                    Identifier.withDefaultNamespace("recipe_book/button"),
                    Identifier.withDefaultNamespace("recipe_book/button_highlighted")),
                    button -> { State.open = !State.open; State.save(); rebuild[0] = true; });
            var widgets = Screens.getWidgets(screen);
            // Some screens re-run this without clearing their widgets, which would leave a second button.
            if (screen == lastScreen) widgets.removeAll(added);
            // A screen does not always move over for the book, so move it and its widgets here.
            ContainerAccessor container = (ContainerAccessor) screen;
            int left = Layout.left(Layout.windowWidth(), screen.height);
            int dx = left - container.brewbook$getLeftPos();
            if (dx != 0) {
                container.brewbook$setLeftPos(left);
                for (AbstractWidget widget : widgets) widget.setX(widget.getX() + dx);
            }
            // Items are drawn by slot widgets, which keep their old spots until rebuilt.
            container.brewbook$updateSlotWidgets();
            panel.attach(toggle);
            widgets.add(book);
            widgets.add(search);
            widgets.add(toggle);
            lastScreen = screen;
            added = List.of(book, search, toggle);

            // Keeps typing "e" in the search box from closing the screen.
            ScreenKeyboardEvents.allowKeyPress(screen).register((s, event) -> {
                if (!search.isFocused()) return true;
                if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_TAB) return true;
                search.keyPressed(event);
                return false;
            });
            // Clicking outside the search box releases the keyboard.
            ScreenMouseEvents.allowMouseClick(screen).register((s, event) -> {
                if (!search.isMouseOver(event.x(), event.y())) {
                    search.setFocused(false);
                    // Also drop screen focus, or the box cannot be focused a second time.
                    if (s.getFocused() == search) s.setFocused(null);
                }
                return true;
            });
            // Stops a release over the panel from dropping the stack on the cursor.
            ScreenMouseEvents.allowMouseRelease(screen).register((s, event) -> !panel.contains(event.x(), event.y()));
            ScreenMouseEvents.allowMouseScroll(screen).register((s, mx, my, horizontal, vertical) -> {
                if (!panel.contains(mx, my)) return true;
                panel.scroll((int) -Math.signum(vertical));
                return false;
            });
        });
    }
}
