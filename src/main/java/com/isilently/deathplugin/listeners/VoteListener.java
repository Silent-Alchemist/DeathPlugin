package com.isilently.deathplugin.listeners;

import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.EventExecutor;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

public class VoteListener {
    private final Plugin plugin;
    private final SQLBridge sqlBridge;
    private final int reward;
    private final long defaultCooldownMillis;
    private final Map<String, Long> siteCooldownMillis;
    private final String rewardMessage;

    public VoteListener(Plugin plugin, SQLBridge sqlBridge, int reward,
                        long defaultCooldownMillis, Map<String, Long> siteCooldownMillis,
                        String rewardMessage) {
        this.plugin = plugin;
        this.sqlBridge = sqlBridge;
        this.reward = reward;
        this.defaultCooldownMillis = defaultCooldownMillis;
        this.siteCooldownMillis = Collections.unmodifiableMap(siteCooldownMillis);
        this.rewardMessage = rewardMessage;
    }

    public void register() {
        Plugin votifier = Bukkit.getPluginManager().getPlugin("Votifier");
        if (votifier == null) {
            votifier = Bukkit.getPluginManager().getPlugin("NuVotifier");
        }
        if (votifier == null || !votifier.isEnabled()) {
            plugin.getLogger().warning("Voting rewards are enabled, but NuVotifier is not installed.");
            return;
        }

        final Class<? extends Event> voteEvent;
        try {
            voteEvent = Class.forName(
                    "com.vexsoftware.votifier.model.VotifierEvent",
                    true,
                    votifier.getClass().getClassLoader()).asSubclass(Event.class);
        } catch (ClassNotFoundException | ClassCastException e) {
            plugin.getLogger().log(Level.SEVERE, "Could not load the NuVotifier vote event.", e);
            return;
        }

        Listener listener = new Listener() { };
        Bukkit.getPluginManager().registerEvent(
                voteEvent,
                listener,
                EventPriority.NORMAL,
                (registeredListener, event) -> {
                    if (Bukkit.isPrimaryThread()) {
                        rewardForVote(event);
                    } else {
                        Bukkit.getScheduler().runTask(plugin, () -> rewardForVote(event));
                    }
                },
                plugin);
        plugin.getLogger().info("NuVotifier vote rewards are active.");
    }

    private void rewardForVote(Event event) {
        final String username;
        final String service;
        try {
            Method getVote = event.getClass().getMethod("getVote");
            Object vote = getVote.invoke(event);
            username = (String) vote.getClass().getMethod("getUsername").invoke(vote);
            service = (String) vote.getClass().getMethod("getServiceName").invoke(vote);
        } catch (NoSuchMethodException | IllegalAccessException
                 | InvocationTargetException | NullPointerException e) {
            plugin.getLogger().log(Level.SEVERE,
                    "Could not read the player or service from a NuVotifier vote.", e);
            return;
        }
        if (username == null || username.trim().isEmpty()
                || service == null || service.trim().isEmpty()) {
            plugin.getLogger().warning("NuVotifier delivered a vote without a player or service name.");
            return;
        }

        long cooldown = siteCooldownMillis.getOrDefault(
                service.trim().toLowerCase(Locale.ROOT), defaultCooldownMillis);
        UUID uuid = sqlBridge.getUUID(username);
        if (uuid == null || !sqlBridge.addVoteReward(
                uuid, service, reward, System.currentTimeMillis(), cooldown)) {
            return;
        }

        Player player = Bukkit.getPlayer(uuid);
        if (player != null) {
            player.sendMessage(rewardMessage.replace("%money%", Integer.toString(reward)));
        }
    }
}
