package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.UUID;

public class DeathMoneyCommand implements CommandExecutor {
    private final SQLBridge sqlBridge;
    private final String ownBalanceMessage;
    private final String otherBalanceMessage;

    public DeathMoneyCommand(SQLBridge sqlBridge, String ownBalanceMessage, String otherBalanceMessage) {
        this.sqlBridge = sqlBridge;
        this.ownBalanceMessage = ownBalanceMessage;
        this.otherBalanceMessage = otherBalanceMessage;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command,
                             @NotNull String label, @NotNull String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player)) {
                sender.sendMessage("Only players can check their own balance.");
                return true;
            }
            Player player = (Player) sender;
            sender.sendMessage(ownBalanceMessage.replace("%money%",
                    Integer.toString(sqlBridge.getMoney(player.getUniqueId()))));
            return true;
        }

        UUID target = sqlBridge.getUUID(args[0]);
        if (target == null) {
            sender.sendMessage("Player " + args[0] + " was not found.");
            return true;
        }

        String playerName = args[0];
        sender.sendMessage(otherBalanceMessage
                .replace("%player%", playerName)
                .replace("%money%", Integer.toString(sqlBridge.getMoney(target))));
        return true;
    }
}
