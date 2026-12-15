package com.isilently.deathplugin.listeners;

import com.isilently.deathplugin.utils.PlaytimeMilestone;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class PlaytimeListener implements Listener {
    private final JavaPlugin plugin;
    private final SQLBridge sqlBridge;
    private final List<PlaytimeMilestone> milestones;
    private final String rewardMessage;
    private final Map<UUID, Session> sessions = new HashMap<>();
    private BukkitTask ticker;

    public PlaytimeListener(JavaPlugin plugin, SQLBridge sqlBridge,
                            List<PlaytimeMilestone> milestones, String rewardMessage) {
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
        this.milestones = new ArrayList<>(milestones);
        this.rewardMessage = rewardMessage;
    }

    public void start() {
        Instant now = Instant.now();
        for (Player player : Bukkit.getOnlinePlayers()) {
            sessions.put(player.getUniqueId(), new Session(LocalDate.now(), now));
        }
        ticker = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void stop() {
        if (ticker != null) {
            ticker.cancel();
        }
        Instant now = Instant.now();
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            accrueToNow(entry.getKey(), entry.getValue(), player, now, LocalDate.now());
            flush(entry.getKey(), entry.getValue(), player);
        }
        sessions.clear();
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Instant now = Instant.now();
        sessions.put(event.getPlayer().getUniqueId(), new Session(LocalDate.now(), now));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        UUID uuid = event.getPlayer().getUniqueId();
        Session session = sessions.remove(uuid);
        if (session != null) {
            Instant now = Instant.now();
            accrueToNow(uuid, session, event.getPlayer(), now, LocalDate.now());
            flush(uuid, session, event.getPlayer());
        }
    }

    private void tick() {
        Instant now = Instant.now();
        LocalDate today = LocalDate.now();
        for (Map.Entry<UUID, Session> entry : sessions.entrySet()) {
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player == null || !player.isOnline()) {
                continue;
            }
            Session session = entry.getValue();
            accrueToNow(entry.getKey(), session, player, now, today);
            if (session.pendingSeconds >= 20) {
                flush(entry.getKey(), session, player);
            }
        }
    }

    private void accrueToNow(UUID uuid, Session session, Player player, Instant now, LocalDate today) {
        while (today.isAfter(session.date)) {
            Instant midnight = session.date.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant();
            accrueUntil(session, midnight);
            flush(uuid, session, player);
            session.date = session.date.plusDays(1);
            session.lastTick = midnight;
            session.fractionalNanos = 0;
        }
        accrueUntil(session, now);
    }

    private void accrueUntil(Session session, Instant end) {
        if (!end.isAfter(session.lastTick)) {
            return;
        }
        long elapsedNanos = Duration.between(session.lastTick, end).toNanos();
        long totalNanos = session.fractionalNanos + elapsedNanos;
        session.pendingSeconds += (int) (totalNanos / 1_000_000_000L);
        session.fractionalNanos = totalNanos % 1_000_000_000L;
        session.lastTick = end;
    }

    private void flush(UUID uuid, Session session, Player player) {
        if (session.pendingSeconds == 0) {
            return;
        }
        try {
            int reward = sqlBridge.recordPlaytime(
                    uuid, session.date, session.pendingSeconds, milestones);
            session.pendingSeconds = 0;
            if (reward > 0 && player != null && player.isOnline()) {
                player.sendMessage(rewardMessage.replace("%money%", Integer.toString(reward)));
            }
        } catch (IllegalStateException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not save playtime for " + uuid + ".", e);
        }
    }

    private static final class Session {
        private LocalDate date;
        private Instant lastTick;
        private long fractionalNanos;
        private int pendingSeconds;

        private Session(LocalDate date, Instant lastTick) {
            this.date = date;
            this.lastTick = lastTick;
        }
    }
}
