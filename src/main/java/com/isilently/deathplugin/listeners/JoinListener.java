package com.isilently.deathplugin.listeners;

import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.BanList;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class JoinListener implements Listener {
    private final JavaPlugin plugin;
    private final SQLBridge sqlBridge;
    private final String joinMessage;
    private final int dailyMoney;
    private final boolean dailyRewardEnabled;
    private final long requiredOnlineTicks;
    private final Map<UUID, BukkitTask> pendingDailyRewards = new HashMap<>();

    public JoinListener(JavaPlugin plugin, SQLBridge sqlBridge, String joinMessage,
                        int dailyMoney, boolean dailyRewardEnabled, int requiredOnlineMinutes) {
        if (requiredOnlineMinutes < 0 || requiredOnlineMinutes > Integer.MAX_VALUE / 1200) {
            throw new IllegalArgumentException("Daily reward playtime must be between 0 and "
                    + (Integer.MAX_VALUE / 1200) + " minutes.");
        }
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
        this.joinMessage = joinMessage;
        this.dailyMoney = dailyMoney;
        this.dailyRewardEnabled = dailyRewardEnabled;
        this.requiredOnlineTicks = requiredOnlineMinutes * 1200L;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();
        if (sqlBridge.isBanned(uuid)
                && !Bukkit.getBanList(BanList.Type.NAME).isBanned(player.getName())) {
            sqlBridge.banPlayer(uuid, false);
        }

        if (sqlBridge.playerExist(uuid)) {
            sqlBridge.updateName(uuid, player.getName());
        } else {
            sqlBridge.createPlayerData(uuid, player.getName());
        }

        if (dailyRewardEnabled) {
            scheduleDailyReward(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        BukkitTask task = pendingDailyRewards.remove(event.getPlayer().getUniqueId());
        if (task != null) {
            task.cancel();
        }
    }

    private void scheduleDailyReward(Player player) {
        UUID uuid = player.getUniqueId();
        BukkitTask oldTask = pendingDailyRewards.remove(uuid);
        if (oldTask != null) {
            oldTask.cancel();
        }

        Runnable claimReward = () -> {
            pendingDailyRewards.remove(uuid);
            if (!player.isOnline() || !sqlBridge.claimDailyJoinReward(uuid, LocalDate.now(), dailyMoney)) {
                return;
            }
            player.sendMessage(joinMessage.replace("%money%", Integer.toString(dailyMoney)));
        };

        if (requiredOnlineTicks == 0) {
            claimReward.run();
        } else {
            BukkitTask task = Bukkit.getScheduler().runTaskLater(plugin, claimReward, requiredOnlineTicks);
            pendingDailyRewards.put(uuid, task);
        }
    }
}
