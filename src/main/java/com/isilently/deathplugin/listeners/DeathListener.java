package com.isilently.deathplugin.listeners;

import com.isilently.deathplugin.utils.BanDuration;
import com.isilently.deathplugin.utils.SQLBridge;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.BanList;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.time.Instant;

public class DeathListener implements Listener {

    private final SQLBridge sqlBridge;
    private final String deathMessage;
    private final int cost;
    private final boolean fullLost;
    private final String banMessage;
    private final String banDuration;

    public DeathListener(SQLBridge sqlBridge, String deathMessage, int cost, boolean fullLost,
                         String banMessage, String banDuration) {
        this.sqlBridge = sqlBridge;
        this.deathMessage = deathMessage;
        this.cost = cost;
        this.fullLost = fullLost;
        this.banMessage = banMessage;
        this.banDuration = banDuration;
    }

    @EventHandler
    public void onDeath (PlayerDeathEvent e) {
        Player player = e.getPlayer();
        if (sqlBridge.getMoney(player.getUniqueId()) >= cost) {
            player.sendMessage(deathMessage);
            if (fullLost)
                sqlBridge.setMoney(player.getUniqueId(), 0);
            else
                sqlBridge.setMoney(player.getUniqueId(), sqlBridge.getMoney(player.getUniqueId()) - cost);
        } else {
            sqlBridge.banPlayer(player.getUniqueId(), true);
            player.getInventory().clear();
            String reason = "[DeathPlugin] " + banMessage;
            Bukkit.getBanList(BanList.Type.NAME).addBan(
                    player.getName(), reason, BanDuration.expiration(banDuration, Instant.now()),
                    "DeathPlugin");
            player.kick(Component.text(reason));
        }
    }
}
