package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.DeathPlugin;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.jetbrains.annotations.NotNull;

import java.util.Map;

public class ExchangeListCommand implements CommandExecutor {
    private final DeathPlugin plugin;

    public ExchangeListCommand(DeathPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!plugin.isFeatureEnabled("exchange")) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeDisabled")));
            return true;
        }
        if (plugin.getNameMap().isEmpty()) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.exchangeEmpty")));
            return true;
        }

        sender.sendMessage("== Exchange items and values ==");
        for (Map.Entry<String, org.bukkit.inventory.ItemStack> entry : plugin.getNameMap().entrySet()) {
            sender.sendMessage(plugin.formatCurrency(entry.getKey() + " : "
                    + plugin.getValueMap().get(entry.getValue()) + " %currency% each"));
        }
        return true;
    }
}
