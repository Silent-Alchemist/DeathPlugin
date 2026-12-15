package com.isilently.deathplugin.commands;

import com.isilently.deathplugin.utils.SQLBridge;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.UUID;

public class DeathMoneySendCommand implements CommandExecutor, TabCompleter {

    private final SQLBridge sqlBridge;
    private final String message1;
    private final String message2;
    private final String currencyName;

    public DeathMoneySendCommand(SQLBridge sqlBridge, String message1, String message2, String currencyName) {
        this.sqlBridge = sqlBridge;
        this.message1 = message1;
        this.message2 = message2;
        this.currencyName = currencyName;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(Component.text("Only players can use this command!").color(NamedTextColor.RED));
            return true;
        }
        if (args.length < 1) {
            sender.sendMessage(Component.text("You must specify a player!").color(NamedTextColor.RED));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(Component.text("You must specify an Amount to send!").color(NamedTextColor.RED));
            return true;
        }

        final int amount;
        try {
            amount = Integer.parseInt(args[1]);
            if (amount <= 0) {
                throw new NumberFormatException();
            }
        } catch (NumberFormatException e) {
            sender.sendMessage(Component.text("You must use a positive integer number!").color(NamedTextColor.RED));
            return true;
        }

        Player player = (Player) sender;
        UUID receiver = sqlBridge.getUUID(args[0]);

        if (receiver == null) {
            sender.sendMessage(Component.text("The player " + args[0] + " could not be found!").color(NamedTextColor.RED));
            return true;
        }
        if (player.getUniqueId().equals(receiver)) {
            sender.sendMessage(Component.text("You cannot send " + currencyName + " to yourself.")
                    .color(NamedTextColor.RED));
            return true;
        }
        if (!sqlBridge.transferMoney(player.getUniqueId(), receiver, amount)) {
            sender.sendMessage(Component.text("You do not have enough " + currencyName
                            + ", or the recipient's balance is full.")
                    .color(NamedTextColor.RED));
            return true;
        }

        String newMessage1 = message1.replace("%money%", Integer.toString(amount));
        newMessage1 = newMessage1.replace("%player%", args[0]);
        String newMessage2 = message2.replace("%money%", Integer.toString(amount));
        newMessage2 = newMessage2.replace("%player%", player.getName());
        player.sendMessage(newMessage1);

        Player player2 = Bukkit.getPlayer(receiver);
        if (player2 != null && player2.isOnline())
            player2.sendMessage(newMessage2);

        return true;
    }

    @Override
    public @Nullable List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
        if (args.length == 1) {
            return null;
        } else if (args.length == 2) {
            return Collections.singletonList("[Amount]");
        } else {
            return Collections.emptyList();
        }
    }
}

