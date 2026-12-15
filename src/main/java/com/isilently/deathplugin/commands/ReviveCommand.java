package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.DeathPlugin;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class ReviveCommand implements CommandExecutor {
    private final DeathPlugin plugin;
    private final SQLBridge sqlBridge;

    public ReviveCommand(DeathPlugin plugin, SQLBridge sqlBridge) {
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (!plugin.isFeatureEnabled("revive")) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.reviveDisabled")));
            return true;
        }
        if (!(sender instanceof Player)) {
            sender.sendMessage("Only players can pay " + plugin.getCurrencyName() + " to revive someone.");
            return true;
        }
        if (args.length != 1) {
            sender.sendMessage("Usage: /revive <player>");
            return true;
        }

        UUID targetId = sqlBridge.getUUID(args[0]);
        if (targetId == null) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.playerNotFound"))
                    .replace("%player%", args[0]));
            return true;
        }

        BanEntry entry = Bukkit.getBanList(BanList.Type.NAME).getBanEntry(args[0]);
        if (!sqlBridge.isBanned(targetId) || entry == null
                || entry.getReason() == null || !entry.getReason().startsWith("[DeathPlugin]")) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.reviveNotPluginBanned"))
                    .replace("%player%", args[0]));
            return true;
        }

        Player payer = (Player) sender;
        int cost = plugin.getConfig().getInt("Money.reviveCost");
        if (!sqlBridge.removeMoney(payer.getUniqueId(), cost)) {
            sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.reviveNotEnough"))
                    .replace("%money%", Integer.toString(cost)));
            return true;
        }

        Bukkit.getBanList(BanList.Type.NAME).pardon(args[0]);
        sqlBridge.banPlayer(targetId, false);
        Player revivedPlayer = Bukkit.getPlayer(targetId);
        if (revivedPlayer != null) {
            revivedPlayer.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.revived"))
                    .replace("%player%", payer.getName()));
        }
        sender.sendMessage(plugin.formatCurrency(plugin.getConfig().getString("Messages.revive"))
                .replace("%player%", args[0])
                .replace("%money%", Integer.toString(cost)));
        return true;
    }
}
