package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.DeathPlugin;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

public class DeathPluginCommand implements CommandExecutor, TabCompleter {
    private final DeathPlugin plugin;
    private final SQLBridge sqlBridge;

    public DeathPluginCommand(DeathPlugin plugin, SQLBridge sqlBridge) {
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "balance":
                handleBalance(sender, args);
                break;
            case "exchange":
                handleExchange(sender, args);
                break;
            case "unban":
                handleUnban(sender, args);
                break;
            default:
                sendHelp(sender);
        }
        return true;
    }

    private void handleBalance(CommandSender sender, String[] args) {
        if (!sender.hasPermission("deathplugin.admin.balance")) {
            sender.sendMessage("You do not have permission to change balances.");
            return;
        }
        if (args.length != 4) {
            sender.sendMessage("Usage: /deathplugin balance <set|add|take> <player> <amount>");
            return;
        }

        UUID target = sqlBridge.getUUID(args[2]);
        if (target == null) {
            sender.sendMessage("Player " + args[2] + " was not found.");
            return;
        }

        final int amount;
        try {
            amount = Integer.parseInt(args[3]);
            if (amount < 0 || (!"set".equalsIgnoreCase(args[1]) && amount == 0)) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            sender.sendMessage("Enter a non-negative integer amount; add and take must be greater than zero.");
            return;
        }

        boolean success;
        switch (args[1].toLowerCase(Locale.ROOT)) {
            case "set":
                sqlBridge.setMoney(target, amount);
                success = true;
                break;
            case "add":
                success = sqlBridge.addMoney(target, amount);
                break;
            case "take":
                success = sqlBridge.removeMoney(target, amount);
                break;
            default:
                sender.sendMessage("Usage: /deathplugin balance <set|add|take> <player> <amount>");
                return;
        }

        if (!success) {
            sender.sendMessage("Balance was not changed; the player may not have enough "
                    + plugin.getCurrencyName() + " or the balance may overflow.");
            return;
        }
        sender.sendMessage("Updated " + args[2] + "'s " + plugin.getCurrencyName() + " balance.");
        Player onlineTarget = Bukkit.getPlayer(target);
        if (onlineTarget != null) {
            String message;
            switch (args[1].toLowerCase(Locale.ROOT)) {
                case "add":
                    message = plugin.formatCurrency(plugin.getConfig().getString("Messages.giveMoney"));
                    break;
                case "take":
                    message = plugin.formatCurrency(plugin.getConfig().getString("Messages.takeMoney"));
                    break;
                default:
                    message = plugin.formatCurrency(plugin.getConfig().getString("Messages.balanceSet"));
                    break;
            }
            onlineTarget.sendMessage(message.replace("%money%", Integer.toString(amount)));
        }
    }

    private void handleExchange(CommandSender sender, String[] args) {
        if (!sender.hasPermission("deathplugin.admin.exchange")) {
            sender.sendMessage("You do not have permission to manage exchange items.");
            return;
        }
        if (args.length < 3) {
            sender.sendMessage("Usage: /deathplugin exchange <add|set|replace|remove> <name> [value]");
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        try {
            switch (action) {
                case "add":
                    addExchangeItem(sender, args);
                    return;
                case "replace":
                case "edit":
                    replaceExchangeItem(sender, args);
                    return;
                case "set":
                    setExchangeItemValue(sender, args);
                    return;
                case "remove":
                    removeExchangeItem(sender, args);
                    return;
                default:
                    sender.sendMessage("Usage: /deathplugin exchange <add|set|replace|remove> <name> [value]");
            }
        } catch (IllegalArgumentException e) {
            sender.sendMessage(e.getMessage());
        }
    }

    private void addExchangeItem(CommandSender sender, String[] args) {
        if (args.length != 4) {
            sender.sendMessage("Usage: /deathplugin exchange add <name> <value> (hold the item in your main hand)");
            return;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("A player must hold the item to add it to the exchange.");
            return;
        }
        int value = parsePositiveAmount(args[3]);
        ItemStack held = ((Player) sender).getInventory().getItemInMainHand();
        if (plugin.newItem(args[2], held, value)) {
            sender.sendMessage("Added " + args[2] + " to the exchange at " + value
                    + " " + plugin.getCurrencyName() + " each.");
        } else {
            sender.sendMessage("Could not add that item; the name or item may already be registered.");
        }
    }

    private void setExchangeItemValue(CommandSender sender, String[] args) {
        if (args.length != 4) {
            sender.sendMessage("Usage: /deathplugin exchange set <name> <value>");
            return;
        }
        int value = parsePositiveAmount(args[3]);
        if (plugin.setItemValue(args[2], value)) {
            sender.sendMessage("Updated " + args[2] + " to " + value
                    + " " + plugin.getCurrencyName() + " each.");
        } else {
            sender.sendMessage("Exchange item " + args[2] + " was not found.");
        }
    }

    private void replaceExchangeItem(CommandSender sender, String[] args) {
        if (args.length != 4) {
            sender.sendMessage("Usage: /deathplugin exchange replace <name> <value> (hold the replacement item)");
            return;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("A player must hold the replacement item.");
            return;
        }
        int value = parsePositiveAmount(args[3]);
        ItemStack held = ((Player) sender).getInventory().getItemInMainHand();
        if (plugin.replaceItem(args[2], held, value)) {
            sender.sendMessage("Replaced " + args[2] + " with the held item at " + value
                    + " " + plugin.getCurrencyName() + " each.");
        } else {
            sender.sendMessage("Could not replace the item; check the name and make sure the item is not already registered.");
        }
    }

    private void removeExchangeItem(CommandSender sender, String[] args) {
        if (args.length != 3) {
            sender.sendMessage("Usage: /deathplugin exchange remove <name>");
            return;
        }
        if (plugin.removeItem(args[2])) {
            sender.sendMessage("Removed " + args[2] + " from the exchange.");
        } else {
            sender.sendMessage("Exchange item " + args[2] + " was not found.");
        }
    }

    private void handleUnban(CommandSender sender, String[] args) {
        if (!sender.hasPermission("deathplugin.admin.unban")) {
            sender.sendMessage("You do not have permission to override bans.");
            return;
        }
        if (args.length != 2) {
            sender.sendMessage("Usage: /deathplugin unban <player>");
            return;
        }
        if (!Bukkit.getBanList(BanList.Type.NAME).isBanned(args[1])) {
            sender.sendMessage(args[1] + " is not currently banned.");
            return;
        }

        Bukkit.getBanList(BanList.Type.NAME).pardon(args[1]);
        UUID target = sqlBridge.getUUID(args[1]);
        if (target != null) {
            sqlBridge.banPlayer(target, false);
        }
        sender.sendMessage("Removed the ban for " + args[1] + ".");
    }

    private int parsePositiveAmount(String value) {
        try {
            int amount = Integer.parseInt(value);
            if (amount > 0) {
                return amount;
            }
        } catch (NumberFormatException ignored) {
        }
        throw new IllegalArgumentException("Enter a positive integer amount.");
    }

    private void sendHelp(CommandSender sender) {
        boolean hasActions = false;
        if (sender.hasPermission("deathplugin.admin.balance")) {
            sender.sendMessage("/deathplugin balance <set|add|take> <player> <amount>");
            hasActions = true;
        }
        if (sender.hasPermission("deathplugin.admin.exchange")) {
            sender.sendMessage("/deathplugin exchange <add|set|replace|remove> <name> [value]");
            hasActions = true;
        }
        if (sender.hasPermission("deathplugin.admin.unban")) {
            sender.sendMessage("/deathplugin unban <player>");
            hasActions = true;
        }
        if (!hasActions) {
            sender.sendMessage("No DeathPlugin administration actions are available to you.");
        }
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command,
                                                @NotNull String alias, @NotNull String[] args) {
        List<String> suggestions = new ArrayList<>();
        if (args.length == 1) {
            if (sender.hasPermission("deathplugin.admin.balance")) suggestions.add("balance");
            if (sender.hasPermission("deathplugin.admin.exchange")) suggestions.add("exchange");
            if (sender.hasPermission("deathplugin.admin.unban")) suggestions.add("unban");
        } else if (args.length == 2 && "balance".equalsIgnoreCase(args[0])
                && sender.hasPermission("deathplugin.admin.balance")) {
            Collections.addAll(suggestions, "set", "add", "take");
        } else if (args.length == 2 && "exchange".equalsIgnoreCase(args[0])
                && sender.hasPermission("deathplugin.admin.exchange")) {
            Collections.addAll(suggestions, "add", "set", "replace", "remove");
        } else if (args.length == 3 && "exchange".equalsIgnoreCase(args[0])
                && sender.hasPermission("deathplugin.admin.exchange")
                && !"add".equalsIgnoreCase(args[1])) {
            suggestions.addAll(plugin.getNameMap().keySet());
        }
        String prefix = args[args.length - 1].toLowerCase(Locale.ROOT);
        return suggestions.stream()
                .filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(prefix))
                .collect(Collectors.toList());
    }
}
