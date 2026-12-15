package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.DeathPlugin;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.HashMap;
import java.util.Locale;

public class ExchangeCommand implements CommandExecutor {
    private final DeathPlugin plugin;
    private final SQLBridge sqlBridge;

    public ExchangeCommand(DeathPlugin plugin, SQLBridge sqlBridge) {
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!plugin.isFeatureEnabled("exchange")) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeDisabled")));
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can use the exchange.");
            return true;
        }
        if (plugin.getValueMap().isEmpty()) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeEmpty")));
            return true;
        }

        Player player = (Player) sender;
        if (args.length == 0) {
            sellHeldItem(player);
            return true;
        }
        if (args.length != 2) {
            sender.sendMessage("Usage: /exchange <item> <amount>, or hold an item and run /exchange to sell it.");
            return true;
        }

        buyItem(player, args[0], args[1]);
        return true;
    }

    private void sellHeldItem(Player player) {
        ItemStack held = player.getInventory().getItemInMainHand();
        ItemStack registered = plugin.findSimilar(held);
        if (registered == null) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeNotSellable")));
            return;
        }

        int value = plugin.getValueMap().get(registered);
        final int payout;
        try {
            payout = Math.multiplyExact(value, held.getAmount());
        } catch (ArithmeticException e) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeInvalidAmount")));
            return;
        }
        if (!sqlBridge.addMoney(player.getUniqueId(), payout)) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeMaxBalance")));
            return;
        }

        player.getInventory().setItemInMainHand(new ItemStack(Material.AIR));
        player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeSold"))
                .replace("%amount%", Integer.toString(held.getAmount()))
                .replace("%item%", held.getType().name())
                .replace("%money%", Integer.toString(payout)));
    }

    private void buyItem(Player player, String itemName, String amountText) {
        String normalizedName = itemName.toLowerCase(Locale.ROOT);
        ItemStack template = plugin.getNameMap().get(normalizedName);
        Integer value = plugin.getItemValue(normalizedName);
        if (template == null || value == null) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeNotBuyable")));
            return;
        }

        final int amount;
        final int price;
        try {
            amount = Integer.parseInt(amountText);
            if (amount <= 0) {
                throw new NumberFormatException();
            }
            price = Math.multiplyExact(amount, value);
        } catch (NumberFormatException | ArithmeticException e) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeInvalidAmount")));
            return;
        }

        if (!sqlBridge.removeMoney(player.getUniqueId(), price)) {
            player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeNotEnough")));
            return;
        }

        ItemStack purchased = template.clone();
        purchased.setAmount(amount);
        HashMap<Integer, ItemStack> overflow = player.getInventory().addItem(purchased);
        overflow.values().forEach(item ->
                player.getWorld().dropItemNaturally(player.getLocation(), item));
        player.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeBought"))
                .replace("%amount%", Integer.toString(amount))
                .replace("%item%", normalizedName)
                .replace("%money%", Integer.toString(price)));
    }
}
