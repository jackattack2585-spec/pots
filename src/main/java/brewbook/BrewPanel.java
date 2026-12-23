package brewbook;

import brewbook.Brews.Kind;
import brewbook.mixin.ContainerAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.resources.Identifier;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.BrewingStandScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

final class BrewPanel extends AbstractWidget implements Panel {
    /** Vanilla book size, plus the strip on the left where the tabs hang. */
    static final int BOOK_W = 147, BOOK_H = 166, TABS = 30, WIDTH = BOOK_W + TABS;
    private static final int TEXT = 0xFF303030, RED = 0xFFB02020, GREEN = 0xFF1F7A1F, BLUE = 0xFF2040A0;
    private static final String[] FORMS = {"Drink", "Splash", "Linger"}, VARIANTS = {"Any", "Extended", "Level II"},
            KINDS = {"All", "Good", "Bad", "Utility"};

    /** A clickable area, rebuilt every frame. */
    private record Hit(int x, int y, int w, int h, Runnable left, Runnable right) {}
    private final List<Hit> hits = new ArrayList<>();
    private final BrewingStandScreen screen;
    private final EditBox search;
    private int scroll;
    private List<Component> tooltip;

    private Button toggle;
    private float scale = 1;

    BrewPanel(BrewingStandScreen screen, EditBox search) {
        super(0, 0, WIDTH, BOOK_H, Component.literal("Brew Book"));
        this.screen = screen;
        this.search = search;
    }

    @Override public void attach(Button toggle) { this.toggle = toggle; setOpen(State.open); }
    void setOpen(boolean open) {
        State.open = visible = open;
        boolean searching = open && State.selected == null;
        search.setVisible(searching);
        if (!searching) {
            search.setFocused(false);
            if (screen.getFocused() == search) screen.setFocused(null);
        }
        layout();
    }
    /** Places the book, search box and button. The stand itself is placed by Layout. */
    private void layout() {
        int sw = Layout.windowWidth(), sh = screen.height, left = Layout.left(sw, sh);
        if (visible) {
            scale = Layout.scale(sw, sh);
            width = (int) (WIDTH * scale);
            height = (int) (BOOK_H * scale);
            setX(left - width - 2);
            setY((sh - height) / 2);
            search.setX(getX() + (int) ((TABS + 25) * scale));
            search.setY(getY() + (int) (13 * scale));
            search.setWidth((int) (81 * scale));
        }
        toggle.setX(left + 5);
        toggle.setY(sh / 2 - 33);
    }
    private void select(String key) { State.selected = key; State.route = 0; scroll = 0; setOpen(true); }
    @Override public void searched(String text) { State.search = text; scroll = 0; }
    @Override public void scroll(int by) { scroll = Math.max(0, scroll + by); }
    @Override public boolean contains(double mx, double my) {
        return visible && mx >= getX() && mx < getX() + width && my >= getY() && my < getY() + height;
    }

    /** The screen gives a click to the first widget under the mouse, so leave the search box to itself. */
    @Override public boolean isMouseOver(double mx, double my) {
        return contains(mx, my) && !search.isMouseOver(mx, my);
    }

    // ---- what the player has ----
    private final Map<String, Integer> have = new HashMap<>();
    private final Set<String> bottles = new HashSet<>(), standBottles = new HashSet<>();

    private void count(ItemStack s, boolean inStand) {
        if (s.isEmpty()) return;
        have.merge(Recipes.itemId(s), s.getCount(), Integer::sum);
        String key = Recipes.key(s);
        bottles.add(key);
        if (inStand) standBottles.add(key);
    }
    private void scan() {
        have.clear(); bottles.clear(); standBottles.clear();
        var inv = Minecraft.getInstance().player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) count(inv.getItem(i), false);
        for (int i = 0; i < 5; i++) count(screen.getMenu().getSlot(i).getItem(), i < 3);
    }
    private boolean craftable(String id) {
        int fuelNeeded = screen.getMenu().getFuel() == 0 ? 1 : 0;
        for (List<Book.Recipe> r : Recipes.book().routes(id)) {
            // Try every point in the route where a matching bottle is already held.
            for (int start = r.size() - 1; start >= 0; start--) {
                if (!bottles.contains(r.get(start).in())) continue;
                Map<String, Integer> needs = Book.needs(r, start, 1);
                if (fuelNeeded > 0) needs.merge("minecraft:blaze_powder", fuelNeeded, Integer::sum);
                if (needs.entrySet().stream().allMatch(e -> have.getOrDefault(e.getKey(), 0) >= e.getValue())) return true;
            }
        }
        return false;
    }

    // ---- drawing ----
    private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/gui/recipe_book.png");

    private static void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) {
        g.blitSprite(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace(name), x, y, w, h);
    }
    private static String pretty(String id) { return Recipes.item(id).getHoverName().getString(); }
    private static String formItem(int form) { return "minecraft:" + Brews.Form.values()[form].item; }
    private static boolean matchesForm(String key) {
        String item = Book.item(key);
        if (State.form != 0) return item.equals(formItem(State.form));
        return !item.equals(formItem(1)) && !item.equals(formItem(2));
    }
    private void cycleForm() {
        for (int i = 1; i <= 3; i++) {
            int form = (State.form + i) % 3;
            if (State.selected == null) { State.form = form; scroll = 0; return; }
            String key = formItem(form) + "|" + Book.content(State.selected);
            if (Recipes.book().outputs().contains(key)) { State.form = form; select(key); return; }
        }
    }
    private void text(GuiGraphicsExtractor g, String s, int x, int y, int color) {
        g.text(Minecraft.getInstance().font, s, x, y, color, false);
    }
    private String fit(String s, int w) { return Minecraft.getInstance().font.plainSubstrByWidth(s, w); }
    private void tip(String... lines) {
        tooltip = new ArrayList<>();
        for (String line : lines) tooltip.add(Component.literal(line));
    }
    /** Registers a clickable area and reports whether the mouse is over it. */
    private boolean area(int x, int y, int w, int h, int mx, int my, Runnable left, Runnable right) {
        hits.add(new Hit(x, y, w, h, left, right));
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }
    private boolean arrow(GuiGraphicsExtractor g, String name, int x, int y, int mx, int my, Runnable action) {
        boolean over = area(x, y, 12, 17, mx, my, action, null);
        sprite(g, "recipe_book/" + name + (over ? "_highlighted" : ""), x, y, 12, 17);
        return over;
    }
    private boolean small(GuiGraphicsExtractor g, int x, int y, int w, int mx, int my, Runnable action) {
        boolean over = area(x, y, w, 17, mx, my, action, null);
        sprite(g, over ? "widget/button_highlighted" : "widget/button", x, y, w, 17);
        return over;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
        hits.clear();
        tooltip = null;
        scan();
        if (State.selected != null && !Recipes.book().outputs().contains(State.selected)) {
            State.selected = null;
            setOpen(true);
        }
        int mx = (int) g.mouseX(), my = (int) g.mouseY();
        g.pose().pushMatrix();
        g.pose().translate(getX(), getY());
        g.pose().scale(scale, scale);
        g.pose().translate(-getX(), -getY());
        int lx = (int) local(mx, getX()), ly = (int) local(my, getY());
        int x = getX() + TABS, y = getY();
        g.blit(GuiPipeline.TEXTURED, BOOK, x, y, 1f, 1f, BOOK_W, BOOK_H, 256, 256);
        tabs(g, x, y, lx, ly);
        if (State.selected == null) list(g, x, y, lx, ly); else detail(g, x, y, lx, ly);
        g.pose().popMatrix();
        if (State.selected != null) ghosts(g);
        if (tooltip != null) g.setComponentTooltipForNextFrame(Minecraft.getInstance().font, tooltip, mx, my);
    }
    private double local(double v, int origin) { return origin + (v - origin) / scale; }

    private void tabs(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
        String[] icons = {"compass", "golden_apple", "spider_eye", "golden_carrot"};
        int count = Recipes.hasServer() ? 5 : 4;
        for (int i = 0; i < count; i++) {
            int kind = i;
            boolean selected = i < 4 && State.kind == i;
            int tx = x - TABS - (selected ? 2 : 0), ty = y + 3 + 27 * i;
            Runnable action = i < 4
                    ? () -> { State.kind = kind; State.selected = null; scroll = 0; setOpen(true); }
                    : () -> { State.serverRecipes = !State.serverRecipes; State.selected = null; scroll = 0; setOpen(true); State.save(); };
            boolean over = area(x - TABS, ty, TABS, 27, mx, my, action, null);
            sprite(g, selected ? "recipe_book/tab_selected" : "recipe_book/tab", tx, ty, 35, 27);
            String icon = i < 4 ? icons[i] : State.serverRecipes ? "ender_chest" : "chest";
            g.item(Recipes.item("minecraft:" + icon), tx + 9, ty + 5);
            if (over) tip(i < 4 ? KINDS[i] : (State.serverRecipes ? "Server recipes" : "Vanilla recipes"));
        }
    }

    private void list(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
        // Craftable filter, in the same spot as the crafting table's.
        boolean overFilter = area(x + 110, y + 12, 26, 16, mx, my,
                () -> { State.craftableOnly = !State.craftableOnly; scroll = 0; }, null);
        sprite(g, "recipe_book/filter_" + (State.craftableOnly ? "enabled" : "disabled")
                + (overFilter ? "_highlighted" : ""), x + 110, y + 12, 26, 16);
        if (overFilter) tip(State.craftableOnly ? "Showing Craftable" : "Showing All");

        String q = State.search.toLowerCase(Locale.ROOT).trim();
        Book book = Recipes.book();
        List<String> shown = new ArrayList<>();
        for (String key : book.outputs()) {
            if (!matchesForm(key) || Book.content(key).equals("minecraft:water")) continue;
            String potion = Book.content(key).substring(Book.content(key).indexOf(':') + 1);
            if (State.variant == 1 && !potion.startsWith("long_") || State.variant == 2 && !potion.startsWith("strong_")) continue;
            if (State.kind != 0 && Recipes.kind(key).ordinal() != State.kind - 1) continue;
            if (q.startsWith("@")) {
                String want = q.substring(1).replace(' ', '_');
                if (book.routes(key).stream().noneMatch(r -> r.stream().anyMatch(s -> s.reagent().contains(want)))) continue;
            } else if (!Recipes.searchText(key).contains(q)) continue;
            if (book.routes(key).isEmpty() || State.craftableOnly && !craftable(key)) continue;
            shown.add(key);
        }
        shown.sort(Comparator.comparing((String key) -> !State.favorites.contains(favId(key))));

        if (shown.isEmpty()) text(g, "Nothing found", x + 40, y + 76, 0xFFFFFFFF);
        int pages = Math.max(1, (shown.size() + 19) / 20);
        scroll = Math.min(scroll, pages - 1);
        for (int i = 0; i < 20 && scroll * 20 + i < shown.size(); i++) {
            String p = shown.get(scroll * 20 + i);
            int sx = x + 11 + 25 * (i % 5), sy = y + 31 + 25 * (i / 5);
            boolean ready = craftable(p);
            boolean over = area(sx, sy, 25, 25, mx, my, () -> select(p), () -> favorite(p));
            sprite(g, ready ? "recipe_book/slot_craftable" : "recipe_book/slot_uncraftable", sx, sy, 25, 25);
            g.item(Recipes.stack(p), sx + 4, sy + 4);
            if (State.favorites.contains(favId(p))) text(g, "★", sx + 16, sy + 2, 0xFFFFD000);
            if (over) tip(Recipes.name(p), Recipes.info(p), "Right-click to pin");
        }

        if (scroll > 0) arrow(g, "page_backward", x + 38, y + 137, mx, my, () -> scroll--);
        if (scroll < pages - 1) arrow(g, "page_forward", x + 93, y + 137, mx, my, () -> scroll++);
        if (pages > 1) {
            String page = (scroll + 1) + "/" + pages;
            text(g, page, x + 73 - Minecraft.getInstance().font.width(page) / 2, y + 141, 0xFFFFFFFF);
        }
        if (small(g, x + 11, y + 137, 22, mx, my, this::cycleForm)) tip("Bottle: " + FORMS[State.form]);
        g.item(Recipes.item(formItem(State.form)), x + 14, y + 137);
        if (small(g, x + 114, y + 137, 22, mx, my, () -> { State.variant = (State.variant + 1) % 3; scroll = 0; }))
            tip("Variant: " + VARIANTS[State.variant]);
        text(g, new String[] {"All", "+", "II"}[State.variant], x + 119, y + 142, 0xFFFFFFFF);
    }

    private static String favId(String key) { return Book.content(key).isEmpty() ? key : Book.content(key); }
    private void favorite(String key) {
        String id = favId(key);
        if (!State.favorites.remove(id)) State.favorites.add(id);
        State.save();
    }

    private void detail(GuiGraphicsExtractor g, int x, int y, int mx, int my) {
        String p = State.selected;
        var routes = Recipes.book().routes(p);
        if (routes.isEmpty()) { State.selected = null; setOpen(true); return; }
        int index = State.route % routes.size();
        List<Book.Recipe> route = routes.get(index);
        int done = Book.progress(route, standBottles);

        g.fill(x + 9, y + 10, x + 138, y + 30, 0xFFC6C6C6); // covers the search icon
        arrow(g, "page_backward", x + 11, y + 11, mx, my, () -> { State.selected = null; scroll = 0; setOpen(true); });
        text(g, fit(Recipes.name(p), 108), x + 27, y + 11, 0xFF404040);
        text(g, fit(Recipes.info(p), 108), x + 27, y + 21, 0xFF606060);
        if (mx >= x + 27 && mx < x + 136 && my >= y + 10 && my < y + 30) tip(Recipes.name(p), Recipes.info(p));

        scroll = Math.min(scroll, Math.max(0, route.size() - 3));
        for (int i = scroll; i < route.size() && i < scroll + 3; i++) {
            Book.Recipe s = route.get(i);
            int ry = y + 34 + (i - scroll) * 27;
            boolean got = i < done || have.getOrDefault(s.reagent(), 0) >= State.batches;
            boolean over = mx >= x + 11 && mx < x + 136 && my >= ry && my < ry + 25;
            sprite(g, got ? "recipe_book/slot_craftable" : "recipe_book/slot_uncraftable", x + 11, ry, 25, 25);
            g.item(Recipes.item(s.reagent()), x + 15, ry + 4);
            sprite(g, "recipe_book/slot_craftable", x + 111, ry, 25, 25);
            g.item(Recipes.stack(s.out()), x + 115, ry + 4);
            text(g, fit(pretty(s.reagent()), 70), x + 39, ry + 4, 0xFF404040);
            text(g, i < done ? "✔ done" : i == done ? "▶ next" : got ? "ready" : "missing", x + 39, ry + 14,
                    i < done ? GREEN : got ? 0xFF404040 : RED);
            if (over) tip(pretty(s.reagent()));
        }

        int b = State.batches;
        small(g, x + 11, y + 117, 17, mx, my, () -> State.batches = Math.max(1, b - 1));
        small(g, x + 119, y + 117, 17, mx, my, () -> State.batches = Math.min(64, b + 1));
        text(g, "-", x + 17, y + 122, 0xFFFFFFFF);
        text(g, "+", x + 125, y + 122, 0xFFFFFFFF);
        // Centred between the - and + buttons, so it never runs under them.
        String amount = b * 3 + " bottles";
        text(g, amount, x + 73 - Minecraft.getInstance().font.width(amount) / 2, y + 122, 0xFF404040);

        if (small(g, x + 11, y + 137, 22, mx, my, this::cycleForm)) tip("Bottle: " + FORMS[State.form]);
        g.item(Recipes.item(formItem(State.form)), x + 14, y + 137);
        if (routes.size() > 1) {
            arrow(g, "page_backward", x + 38, y + 137, mx, my, () -> State.route = index + routes.size() - 1);
            arrow(g, "page_forward", x + 93, y + 137, mx, my, () -> State.route = index + 1);
            String page = (index + 1) + "/" + routes.size();
            text(g, page, x + 73 - Minecraft.getInstance().font.width(page) / 2, y + 141, 0xFFFFFFFF);
        }

        int brews = (route.size() - done) * b;
        int powder = (Math.max(0, brews - screen.getMenu().getFuel()) + 19) / 20;
        StringBuilder list = new StringBuilder(Recipes.name(p) + " (" + FORMS[State.form] + ") x" + b);
        String start = route.get(0).in();
        if (done == 0) list.append("\n").append(b * 3).append(' ')
                .append(start.equals(Book.WATER) ? "Water Bottles" : Recipes.stack(start).getHoverName().getString());
        Book.needs(route, done, b).forEach((item, n) -> list.append("\n").append(n).append(' ').append(pretty(item)));
        if (powder > 0) list.append("\n").append(powder).append(" Blaze Powder (fuel)");
        if (small(g, x + 114, y + 137, 22, mx, my,
                () -> Minecraft.getInstance().keyboardHandler.setClipboard(list.toString()))) {
            tip(("Click to copy\n" + list + "\nBrew time: " + brews * 20 + "s").split("\n"));
        }
        g.item(Recipes.item("minecraft:writable_book"), x + 117, y + 137);
    }

    /** Like the crafting table: faded items in empty slots, plus rings in your inventory. */
    private void ghosts(GuiGraphicsExtractor g) {
        var routes = Recipes.book().routes(State.selected);
        if (routes.isEmpty()) return;
        var route = routes.get(State.route % routes.size());
        int done = Book.progress(route, standBottles);
        if (done >= route.size()) return;
        Book.Recipe next = route.get(done);
        int left = ((ContainerAccessor) screen).brewbook$getLeftPos(), top = (screen.height - 166) / 2;
        for (var slot : screen.getMenu().slots) {
            int x = left + slot.x, y = top + slot.y;
            if (slot.index < 4 && slot.getItem().isEmpty()) {
                g.fill(x, y, x + 16, y + 16, 0x30FF0000);
                g.item(slot.index == 3 ? Recipes.item(next.reagent()) : Recipes.stack(next.in()), x, y);
                g.fill(x, y, x + 16, y + 16, 0x60FFFFFF);
            } else if (slot.index >= 5 && !slot.getItem().isEmpty()
                    && Recipes.itemId(slot.getItem()).equals(next.reagent())) {
                int c = 0xFFFFD000;
                g.fill(x - 1, y - 1, x + 17, y, c);
                g.fill(x - 1, y + 16, x + 17, y + 17, c);
                g.fill(x - 1, y, x, y + 16, c);
                g.fill(x + 16, y, x + 17, y + 16, c);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!contains(event.x(), event.y())) return false;
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        double ex = local(event.x(), getX()), ey = local(event.y(), getY());
        // Last drawn wins, so controls on top of a tab or row get the click.
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (ex < h.x() || ex >= h.x() + h.w() || ey < h.y() || ey >= h.y() + h.h()) continue;
            Runnable action = right ? h.right() : h.left();
            if (action != null) {
                action.run();
                playDownSound(Minecraft.getInstance().getSoundManager());
            }
            break;
        }
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
