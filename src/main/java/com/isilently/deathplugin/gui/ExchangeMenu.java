package com.isilently.deathplugin.gui;

import com.isilently.deathplugin.DeathPlugin;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class ExchangeMenu implements InventoryHolder {
    private static final int PAGE_SIZE = 45;
    private static final int PREVIOUS_SLOT = 45;
    private static final int PAGE_SLOT = 49;
    private static final int CLOSE_SLOT = 50;
    private static final int NEXT_SLOT = 53;

    private final DeathPlugin plugin;
    private final Inventory inventory;
    private int page;

    public ExchangeMenu(DeathPlugin plugin) {
        this.plugin = plugin;
        this.inventory = Bukkit.createInventory(this, 54,
                Component.text("DeathPlugin", NamedTextColor.DARK_AQUA)
                        .append(Component.text(" | Exchange", NamedTextColor.AQUA)));
    }

    public void open(Player player) {
        render();
        player.openInventory(inventory);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    private void render() {
        List<String> names = new ArrayList<>(plugin.getNameMap().keySet());
        Collections.sort(names);
        int pages = pageCount(names.size());
        page = Math.min(page, pages - 1);
        inventory.clear();

        int start = page * PAGE_SIZE;
        for (int i = start; i < Math.min(start + PAGE_SIZE, names.size()); i++) {
            String name = names.get(i);
            ItemStack item = plugin.getNameMap().get(name).clone();
            ItemMeta meta = item.getItemMeta();
            List<Component> lore = meta.lore() == null ? new ArrayList<>() : new ArrayList<>(meta.lore());
            lore.add(Component.empty());
            lore.add(label("Exchange name: ", NamedTextColor.GRAY)
                    .append(label(name, NamedTextColor.AQUA)));
            lore.add(label("Price: ", NamedTextColor.GRAY)
                    .append(label(plugin.getItemValue(name) + " " + plugin.getCurrencyName() + " each",
                            NamedTextColor.GOLD)));
            lore.add(label("Buy: /exchange " + name + " <amount>", NamedTextColor.DARK_GRAY));
            meta.lore(lore);
            item.setItemMeta(meta);
            inventory.setItem(i - start, item);
        }

        ItemStack border = button(Material.GRAY_STAINED_GLASS_PANE, " ", NamedTextColor.GRAY);
        for (int slot = PAGE_SIZE; slot < inventory.getSize(); slot++) {
            inventory.setItem(slot, border);
        }
        if (page > 0) {
            inventory.setItem(PREVIOUS_SLOT, button(Material.ARROW, "Previous page", NamedTextColor.AQUA));
        }
        inventory.setItem(PAGE_SLOT, button(Material.BOOK, "Page " + (page + 1) + " / " + pages,
                NamedTextColor.GOLD));
        inventory.setItem(CLOSE_SLOT, button(Material.BARRIER, "Close", NamedTextColor.RED));
        if (page + 1 < pages) {
            inventory.setItem(NEXT_SLOT, button(Material.ARROW, "Next page", NamedTextColor.AQUA));
        }
    }

    static int pageCount(int itemCount) {
        return Math.max(1, (int) (((long) itemCount + PAGE_SIZE - 1) / PAGE_SIZE));
    }

    private static Component label(String text, NamedTextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    private static ItemStack button(Material material, String name, NamedTextColor color) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(label(name, color));
        item.setItemMeta(meta);
        return item;
    }

    public static final class Listener implements org.bukkit.event.Listener {
        private final DeathPlugin plugin;

        public Listener(DeathPlugin plugin) {
            this.plugin = plugin;
        }

        @EventHandler
        public void onClick(InventoryClickEvent event) {
            if (!(event.getView().getTopInventory().getHolder() instanceof ExchangeMenu)) {
                return;
            }
            ExchangeMenu menu = (ExchangeMenu) event.getView().getTopInventory().getHolder();
            event.setCancelled(true);
            if (event.getRawSlot() == CLOSE_SLOT) {
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (event.getWhoClicked().getOpenInventory().getTopInventory() == menu.inventory) {
                        event.getWhoClicked().closeInventory();
                    }
                });
            } else if (event.getRawSlot() == PREVIOUS_SLOT && menu.page > 0) {
                menu.page--;
                menu.render();
            } else if (event.getRawSlot() == NEXT_SLOT
                    && menu.page + 1 < pageCount(plugin.getNameMap().size())) {
                menu.page++;
                menu.render();
            }
        }

        @EventHandler
        public void onDrag(InventoryDragEvent event) {
            if (event.getView().getTopInventory().getHolder() instanceof ExchangeMenu) {
                event.setCancelled(true);
            }
        }
    }
}
