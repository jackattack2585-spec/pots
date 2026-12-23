package brewbook;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.display.SlotDisplayContext;
import brewbook.mixin.ContainerAccessor;

/** A recipe book like the crafting table's: pick a recipe and it appears as faded items in the slots. */
final class StationPanel extends AbstractWidget implements Panel {
    private static final Identifier BOOK = Identifier.withDefaultNamespace("textures/gui/recipe_book.png");

    private final AbstractContainerScreen<?> screen;
    private final String station;
    private final EditBox search;
    private final List<Guides.Entry> entries = new ArrayList<>();
    private final List<Guides.Entry> shown = new ArrayList<>();
    private final Map<String, Integer> have = new HashMap<>();
    private Guides.Entry selected;
    private Button toggle;
    private float scale = 1;
    private int page;
    /** The block in the stonecutter's input, or "" when empty or at another station. */
    private String input = "";

    StationPanel(AbstractContainerScreen<?> screen, String station, EditBox search) {
        super(0, 0, BrewPanel.WIDTH, BrewPanel.BOOK_H, Component.literal("Recipe Book"));
        this.screen = screen;
        this.station = station;
        this.search = search;
        for (Guides.Entry e : source()) {
            if (Recipes.item(e.icon()).isEmpty()) continue;
            List<List<String>> slots = e.slots().stream().map(StationPanel::expand).toList();
            // Skip anything this game version does not have.
            if (e.slots().stream().anyMatch(s -> !s.isEmpty() && expand(s).isEmpty())) continue;
            entries.add(new Guides.Entry(e.name(), e.icon(), e.note(), slots));
        }
    }

    private List<Guides.Entry> source() {
        return switch (station) {
            case "smithing" -> Recipes.smithing();
            case "anvil" -> Guides.anvil();
            case "cartography" -> Guides.cartography();
            case "loom" -> Guides.loom();
            default -> stonecutting();
        };
    }

    /** The server already sends every stonecutter recipe, so data packs are included. */
    private static List<Guides.Entry> stonecutting() {
        var level = Minecraft.getInstance().level;
        var context = SlotDisplayContext.fromLevel(level);
        List<Guides.Entry> out = new ArrayList<>();
        for (var entry : level.recipeAccess().stonecutterRecipes().entries()) {
            ItemStack result = entry.recipe().optionDisplay().resolveForFirstStack(context);
            if (result.isEmpty()) continue;
            List<String> inputs = entry.input().items()
                    .map(h -> BuiltInRegistries.ITEM.getKey(h.value()).toString()).toList();
            out.add(new Guides.Entry(label(result), Recipes.itemId(result), "Then pick it in the list", List.of(inputs)));
        }
        out.sort(Comparator.comparing(Guides.Entry::name));
        return out;
    }

    private static String label(ItemStack result) {
        return result.getHoverName().getString() + (result.getCount() > 1 ? " x" + result.getCount() : "");
    }

    private void followInput() {
        if (!(screen.getMenu() instanceof StonecutterMenu menu)) return;
        ItemStack s = menu.getSlot(0).getItem();
        String now = s.isEmpty() ? "" : Recipes.itemId(s);
        if (now.equals(input)) return;
        input = now;
        page = 0;
        selected = null;
    }

    /** Where this entry sits in the stonecutter's own list, or -1. */
    private static int cut(StonecutterMenu menu, Guides.Entry e) {
        var context = SlotDisplayContext.fromLevel(Minecraft.getInstance().level);
        var list = menu.getVisibleRecipes().entries();
        for (int i = 0; i < list.size(); i++) {
            ItemStack result = list.get(i).recipe().optionDisplay().resolveForFirstStack(context);
            if (!result.isEmpty() && Recipes.itemId(result).equals(e.icon()) && label(result).equals(e.name())) return i;
        }
        return -1;
    }

    /** With a block in the slot, picking from the book selects that cut, as clicking the center list does. */
    private void pick(Guides.Entry e) {
        if (!input.isEmpty() && screen.getMenu() instanceof StonecutterMenu menu) {
            var mc = Minecraft.getInstance();
            int i = cut(menu, e);
            if (i >= 0 && menu.clickMenuButton(mc.player, i))
                mc.gameMode.handleInventoryButtonClick(menu.containerId, i);
            selected = null;
        } else selected = e.equals(selected) ? null : e;
    }

    /** Turns "#tag" into the items in it, and drops items that do not exist. */
    private static List<String> expand(List<String> accepted) {
        List<String> out = new ArrayList<>();
        for (String id : accepted) {
            if (id.startsWith("#")) {
                var tag = TagKey.create(Registries.ITEM, Identifier.parse(id.substring(1)));
                for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(tag))
                    out.add(BuiltInRegistries.ITEM.getKey(holder.value()).toString());
            } else if (!Recipes.item(id).isEmpty()) out.add(id);
        }
        return out;
    }

    @Override
    public void attach(Button toggle) {
        this.toggle = toggle;
        visible = State.open;
        search.setVisible(visible);
        int sw = Layout.windowWidth(), sh = screen.height, left = Layout.left(sw, sh);
        if (visible) {
            scale = Layout.scale(sw, sh);
            width = (int) (BrewPanel.WIDTH * scale);
            height = (int) (BrewPanel.BOOK_H * scale);
            setX(left - width - 2);
            setY((sh - height) / 2);
            search.setX(getX() + (int) ((BrewPanel.TABS + 25) * scale));
            search.setY(getY() + (int) (13 * scale));
            search.setWidth((int) (81 * scale));
        }
        int[] spot = Stations.button(station);
        toggle.setX(left + spot[0]);
        toggle.setY((sh - 166) / 2 + spot[1]);
    }
    @Override
    public void searched(String text) { State.search = text; page = 0; }
    @Override
    public void scroll(int by) { page = Math.max(0, page + by); }
    @Override
    public boolean contains(double x, double y) {
        // The strip left of the book is empty here (no tabs), so clicks pass through it.
        return visible && x >= getX() + BrewPanel.TABS * scale && x < getX() + width
                && y >= getY() && y < getY() + height;
    }

    /** The screen gives a click to the first widget under the mouse, so leave the search box to itself. */
    @Override public boolean isMouseOver(double mx, double my) {
        return contains(mx, my) && !search.isMouseOver(mx, my);
    }

    private void count() {
        have.clear();
        var inventory = Minecraft.getInstance().player.getInventory();
        for (var slot : screen.getMenu().slots) {
            ItemStack s = slot.getItem();
            boolean input = slot.container != inventory && slot.index < inputs();
            if (!s.isEmpty() && (input || slot.container == inventory))
                have.merge(Recipes.itemId(s), s.getCount(), Integer::sum);
        }
    }
    private int inputs() {
        return switch (station) { case "smithing", "loom" -> 3; case "stonecutter" -> 1; default -> 2; };
    }

    private void sprite(GuiGraphicsExtractor g, String name, int x, int y, int w, int h) {
        g.blitSprite(GuiPipeline.TEXTURED, Identifier.withDefaultNamespace(name), x, y, w, h);
    }
    /** Left edge of the book itself, in unscaled coordinates. */
    private int bookX() { return getX() + BrewPanel.TABS; }
    private double local(double v, int origin) { return origin + (v - origin) / scale; }
    private static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g) {
        count();
        followInput();
        var font = Minecraft.getInstance().font;
        int mx = (int) g.mouseX(), my = (int) g.mouseY();
        int lx = (int) local(mx, getX()), ly = (int) local(my, getY());
        int x = bookX(), y = getY();
        List<Component> tooltip = null;

        g.pose().pushMatrix();
        g.pose().translate(getX(), getY());
        g.pose().scale(scale, scale);
        g.pose().translate(-getX(), -getY());
        g.blit(GuiPipeline.TEXTURED, BOOK, x, y, 1f, 1f, BrewPanel.BOOK_W, BrewPanel.BOOK_H, 256, 256);

        boolean overFilter = in(lx, ly, x + 110, y + 12, 26, 16);
        sprite(g, "recipe_book/filter_" + (State.craftableOnly ? "enabled" : "disabled")
                + (overFilter ? "_highlighted" : ""), x + 110, y + 12, 26, 16);
        if (overFilter) tooltip = List.of(Component.literal(State.craftableOnly ? "Showing Craftable" : "Showing All"));

        String q = State.search.toLowerCase(Locale.ROOT).trim();
        shown.clear();
        for (Guides.Entry e : entries) {
            if (!input.isEmpty() && !e.slots().get(0).contains(input)) continue;
            if (State.craftableOnly && !Guides.canMake(e.slots(), have)) continue;
            boolean match = q.startsWith("@")
                    ? e.slots().stream().anyMatch(s -> s.stream().anyMatch(id -> id.contains(q.substring(1).replace(' ', '_'))))
                    : e.name().toLowerCase(Locale.ROOT).contains(q);
            if (match) shown.add(e);
        }
        int pages = Math.max(1, (shown.size() + 19) / 20);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < 20 && page * 20 + i < shown.size(); i++) {
            Guides.Entry e = shown.get(page * 20 + i);
            int sx = x + 11 + 25 * (i % 5), sy = y + 31 + 25 * (i / 5);
            sprite(g, Guides.canMake(e.slots(), have) ? "recipe_book/slot_craftable" : "recipe_book/slot_uncraftable",
                    sx, sy, 25, 25);
            g.item(Recipes.item(e.icon()), sx + 4, sy + 4);
            if (e.equals(selected) || !input.isEmpty() && screen.getMenu() instanceof StonecutterMenu menu
                    && menu.getSelectedRecipeIndex() >= 0 && cut(menu, e) == menu.getSelectedRecipeIndex())
                ring(g, sx + 4, sy + 4);
            if (in(lx, ly, sx, sy, 25, 25)) tooltip = describe(e);
        }
        if (shown.isEmpty()) g.text(font, "Nothing found", x + 40, y + 76, 0xFFFFFFFF, false);
        if (page > 0) sprite(g, "recipe_book/page_backward", x + 38, y + 137, 12, 17);
        if (page < pages - 1) sprite(g, "recipe_book/page_forward", x + 93, y + 137, 12, 17);
        if (pages > 1) {
            String label = (page + 1) + "/" + pages;
            g.text(font, label, x + 73 - font.width(label) / 2, y + 141, 0xFFFFFFFF, false);
        }
        g.pose().popMatrix();

        if (selected != null) ghosts(g);
        if (tooltip != null) g.setComponentTooltipForNextFrame(font, tooltip, mx, my);
    }

    private List<Component> describe(Guides.Entry e) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.literal(e.name()));
        for (List<String> s : e.slots())
            if (!s.isEmpty()) lines.add(Component.literal("• " + Recipes.item(s.get(0)).getHoverName().getString()
                    + (s.size() > 1 ? " (or similar)" : "")));
        lines.add(Component.literal(e.note()));
        return lines;
    }

    private void ring(GuiGraphicsExtractor g, int x, int y) {
        int c = 0xFFFFD000;
        g.fill(x - 1, y - 1, x + 17, y, c);
        g.fill(x - 1, y + 16, x + 17, y + 17, c);
        g.fill(x - 1, y, x, y + 16, c);
        g.fill(x + 16, y, x + 17, y + 16, c);
    }

    /** Faded items in the empty input slots, and rings around what to move there. */
    private void ghosts(GuiGraphicsExtractor g) {
        var inventory = Minecraft.getInstance().player.getInventory();
        int left = ((ContainerAccessor) screen).brewbook$getLeftPos(), top = (screen.height - 166) / 2;
        Set<String> wanted = new HashSet<>();
        for (var slot : screen.getMenu().slots) {
            if (slot.container == inventory || slot.index >= selected.slots().size()) continue;
            List<String> accepted = selected.slots().get(slot.index);
            if (accepted.isEmpty() || !slot.getItem().isEmpty()) continue;
            wanted.addAll(accepted);
            int x = left + slot.x, y = top + slot.y;
            String shownId = accepted.get((int) (System.currentTimeMillis() / 1000 % accepted.size()));
            g.fill(x, y, x + 16, y + 16, 0x30FF0000);
            g.item(Recipes.item(shownId), x, y);
            g.fill(x, y, x + 16, y + 16, 0x60FFFFFF);
        }
        for (var slot : screen.getMenu().slots)
            if (slot.container == inventory && !slot.getItem().isEmpty() && wanted.contains(Recipes.itemId(slot.getItem())))
                ring(g, left + slot.x, top + slot.y);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!contains(event.x(), event.y())) return false;
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        double mx = local(event.x(), getX()), my = local(event.y(), getY());
        int x = bookX(), y = getY();
        boolean hit = true;
        if (in(mx, my, x + 110, y + 12, 26, 16)) { State.craftableOnly = !State.craftableOnly; page = 0; }
        else if (in(mx, my, x + 38, y + 137, 12, 17) && page > 0) page--;
        else if (in(mx, my, x + 93, y + 137, 12, 17) && (page + 1) * 20 < shown.size()) page++;
        else {
            hit = false;
            for (int i = 0; i < 20 && page * 20 + i < shown.size(); i++) {
                if (!in(mx, my, x + 11 + 25 * (i % 5), y + 31 + 25 * (i / 5), 25, 25)) continue;
                Guides.Entry e = shown.get(page * 20 + i);
                pick(e);
                hit = true;
            }
        }
        if (hit) playDownSound(Minecraft.getInstance().getSoundManager());
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {}
}
