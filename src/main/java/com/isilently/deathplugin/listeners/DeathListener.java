package com.isilently.deathplugin.listeners;

import com.isilently.deathplugin.utils.BanDuration;
import com.isilently.deathplugin.utils.BanScreen;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.Bukkit;
import org.bukkit.BanEntry;
import org.bukkit.BanList;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerLoginEvent;

import java.time.Instant;
import java.util.Date;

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
            String reason = BanScreen.PREFIX + " " + banMessage;
            Date expiration = BanDuration.expiration(banDuration, Instant.now());
            Bukkit.getBanList(BanList.Type.NAME).addBan(
                    player.getName(), reason, expiration,
                    "DeathPlugin");
            player.kick(BanScreen.format(reason, expiration));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onLogin(PlayerLoginEvent event) {
        if (event.getResult() != PlayerLoginEvent.Result.KICK_BANNED) {
            return;
        }
        BanEntry<?> entry = Bukkit.getBanList(BanList.Type.NAME).getBanEntry(event.getPlayer().getName());
        if (entry != null && "DeathPlugin".equals(entry.getSource())
                && entry.getReason() != null && entry.getReason().startsWith(BanScreen.PREFIX)) {
            event.kickMessage(BanScreen.format(entry.getReason(), entry.getExpiration()));
        }
    }
}
