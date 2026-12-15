package com.isilently.deathplugin;

import com.isilently.deathplugin.commands.DeathMoneyCommand;
import com.isilently.deathplugin.commands.DeathMoneySendCommand;
import com.isilently.deathplugin.commands.DeathPluginCommand;
import com.isilently.deathplugin.commands.ExchangeCommand;
import com.isilently.deathplugin.commands.ExchangeListCommand;
import com.isilently.deathplugin.commands.ReviveCommand;
import com.isilently.deathplugin.gui.ExchangeMenu;
import com.isilently.deathplugin.listeners.DeathListener;
import com.isilently.deathplugin.listeners.JoinListener;
import com.isilently.deathplugin.listeners.PlaytimeListener;
import com.isilently.deathplugin.listeners.VoteListener;
import com.isilently.deathplugin.utils.BanDuration;
import com.isilently.deathplugin.utils.CurrencyFormatter;
import com.isilently.deathplugin.utils.PlaytimeMilestone;
import com.isilently.deathplugin.utils.SQLBridge;
import org.bukkit.Material;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.logging.Level;

public final class DeathPlugin extends JavaPlugin {
    private static final Pattern LEGACY_CURRENCY_NAME = Pattern.compile("(?i)\\bvigor\\b");
    private SQLBridge sqlBridge;
    private final Map<ItemStack, Integer> valueMap = new HashMap<>();
    private final Map<String, ItemStack> nameMap = new HashMap<>();
    private final Map<String, String> itemConfigNames = new HashMap<>();
    private File itemsFile;
    private FileConfiguration itemsConfig;
    private List<PlaytimeMilestone> playtimeMilestones;
    private PlaytimeListener playtimeListener;

    @Override
    public void onEnable() {
        getConfig().options().copyDefaults(true);
        migrateLegacyCurrencyText();
        if (getCurrencyName().trim().isEmpty()) {
            getLogger().severe("Currency.name must not be empty.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        saveConfig();

        long voteCooldownMillis = 0;
        Map<String, Long> siteCooldownMillis = new HashMap<>();
        int dailyJoinMinutes;
        try {
            String banDuration = getConfig().getString("DeathPenalty.banDuration", "24h");
            BanDuration.expiration(banDuration, Instant.now());
            if (isFeatureEnabled("voting")) {
                voteCooldownMillis = BanDuration.durationMillis(
                        getConfig().getString("Features.voting.cooldown", "24h"));
                if (getConfig().isConfigurationSection("Features.voting.siteCooldowns")) {
                    for (String site : getConfig().getConfigurationSection(
                            "Features.voting.siteCooldowns").getKeys(false)) {
                        siteCooldownMillis.put(site.toLowerCase(Locale.ROOT),
                                BanDuration.durationMillis(getConfig().getString(
                                        "Features.voting.siteCooldowns." + site)));
                    }
                }
            }
            playtimeMilestones = isFeatureEnabled("playtime")
                    ? loadPlaytimeMilestones()
                    : new ArrayList<>();
            dailyJoinMinutes = getConfig().getInt("Features.dailyJoin.minimumConsecutiveMinutes", 0);
            if (dailyJoinMinutes < 0 || dailyJoinMinutes > Integer.MAX_VALUE / 1200) {
                throw new IllegalArgumentException("Daily join minutes must be a non-negative, supported value.");
            }
            if (getConfig().getInt("Money.death") < 0
                    || getConfig().getInt("Money.dailyJoin") < 0
                    || getConfig().getInt("Money.vote") < 0
                    || getConfig().getInt("Money.reviveCost") < 0) {
                throw new IllegalArgumentException("Money settings cannot be negative.");
            }
            sqlBridge = new SQLBridge(
                    getConfig().getString("SQL.url"),
                    getConfig().getString("SQL.user"),
                    getConfig().getString("SQL.password"),
                    getLogger());
        } catch (IllegalArgumentException | IllegalStateException e) {
            getLogger().log(Level.SEVERE, "DeathPlugin could not start.", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        loadExchangeItems();
        registerListeners();
        registerCommands();

        if (isFeatureEnabled("voting")) {
            new VoteListener(
                    this,
                    sqlBridge,
                    getConfig().getInt("Money.vote"),
                    voteCooldownMillis,
                    siteCooldownMillis,
                    formatCurrency(getConfig().getString("Messages.vote",
                            "You received %money% %currency% for voting."))
            ).register();
        }
    }

    @Override
    public void onDisable() {
        if (sqlBridge != null) {
            if (playtimeListener != null) {
                playtimeListener.stop();
            }
            sqlBridge.close();
        }
    }

    private void loadExchangeItems() {
        itemsFile = new File(getDataFolder(), "items.yml");
        if (!itemsFile.exists()) {
            saveResource("items.yml", false);
        }
        itemsConfig = YamlConfiguration.loadConfiguration(itemsFile);

        Set<String> keys = itemsConfig.getKeys(false);
        for (String key : keys) {
            try {
                String name = normalizeItemName(key);
                ItemStack itemStack = itemsConfig.getItemStack(key);
                int value = itemsConfig.getInt(key + ".value", -1);
                if (itemStack == null || itemStack.getType() == Material.AIR || value < 1) {
                    throw new IllegalArgumentException("Item or value is missing.");
                }
                itemStack.setAmount(1);
                if (findSimilar(itemStack) != null || nameMap.containsKey(name)) {
                    getLogger().warning("Duplicate exchange item ignored: " + key);
                    continue;
                }
                nameMap.put(name, itemStack);
                itemConfigNames.put(name, key);
                valueMap.put(itemStack, value);
            } catch (IllegalArgumentException e) {
                getLogger().severe("Exchange item '" + key + "' is invalid: " + e.getMessage());
            }
        }
    }

    private void registerListeners() {
        getServer().getPluginManager().registerEvents(
                new JoinListener(
                        this,
                        sqlBridge,
                        formatCurrency(getConfig().getString("Messages.dailyJoin")),
                        getConfig().getInt("Money.dailyJoin"),
                        isFeatureEnabled("dailyJoin"),
                        getConfig().getInt("Features.dailyJoin.minimumConsecutiveMinutes", 0)),
                this);
        getServer().getPluginManager().registerEvents(
                new DeathListener(
                        sqlBridge,
                        formatCurrency(getConfig().getString("Messages.death")),
                        getConfig().getInt("Money.death"),
                        getConfig().getBoolean("Money.loseAll"),
                        formatCurrency(getConfig().getString("Messages.ban")),
                        getConfig().getString("DeathPenalty.banDuration", "24h")),
                this);
        getServer().getPluginManager().registerEvents(new ExchangeMenu.Listener(this), this);

        if (isFeatureEnabled("playtime")) {
            playtimeListener = new PlaytimeListener(
                    this,
                    sqlBridge,
                    playtimeMilestones,
                    formatCurrency(getConfig().getString("Features.playtime.message",
                            "You earned %money% %currency% from playtime.")));
            getServer().getPluginManager().registerEvents(playtimeListener, this);
            playtimeListener.start();
        }
    }

    private List<PlaytimeMilestone> loadPlaytimeMilestones() {
        List<PlaytimeMilestone> milestones = new ArrayList<>();
        int previousMinutes = 0;
        for (Map<?, ?> entry : getConfig().getMapList("Features.playtime.milestones")) {
            Object minutesValue = entry.get("minutes");
            Object amountValue = entry.get("amount");
            if (!(minutesValue instanceof Number) || !(amountValue instanceof Number)) {
                throw new IllegalArgumentException("Each playtime milestone requires numeric minutes and amount.");
            }
            int minutes = ((Number) minutesValue).intValue();
            int amount = ((Number) amountValue).intValue();
            if (minutes <= previousMinutes) {
                throw new IllegalArgumentException("Playtime milestones must be listed in increasing minute order.");
            }
            milestones.add(new PlaytimeMilestone(minutes, amount));
            previousMinutes = minutes;
        }
        return milestones;
    }

    private void registerCommands() {
        getCommand("deathmoney").setExecutor(new DeathMoneyCommand(
                sqlBridge,
                formatCurrency(getConfig().getString("Messages.money")),
                formatCurrency(getConfig().getString("Messages.otherMoney"))));
        getCommand("deathmoneysend").setExecutor(new DeathMoneySendCommand(
                sqlBridge,
                formatCurrency(getConfig().getString("Messages.moneySend1")),
                formatCurrency(getConfig().getString("Messages.moneySend2")),
                getCurrencyName()));
        getCommand("revive").setExecutor(new ReviveCommand(this, sqlBridge));
        getCommand("exchange").setExecutor(new ExchangeCommand(this, sqlBridge));
        getCommand("exchangelist").setExecutor(new ExchangeListCommand(this));

        DeathPluginCommand adminCommand = new DeathPluginCommand(this, sqlBridge);
        getCommand("deathplugin").setExecutor(adminCommand);
        getCommand("deathplugin").setTabCompleter(adminCommand);
    }

    public Map<ItemStack, Integer> getValueMap() {
        return valueMap;
    }

    public Map<String, ItemStack> getNameMap() {
        return nameMap;
    }

    public String getCurrencyName() {
        String name = getConfig().getString("Currency.name", "essence");
        return name == null ? "" : name.trim();
    }

    public String formatCurrency(String message) {
        return CurrencyFormatter.format(message, getCurrencyName());
    }

    public boolean isFeatureEnabled(String feature) {
        return getConfig().getBoolean("Features." + feature + ".enabled", true);
    }

    public boolean newItem(String name, ItemStack itemStack, int value) {
        String normalizedName = normalizeItemName(name);
        if (nameMap.containsKey(normalizedName) || value < 1
                || itemStack == null || itemStack.getType() == Material.AIR
                || findSimilar(itemStack) != null) {
            return false;
        }

        ItemStack storedItem = itemStack.clone();
        storedItem.setAmount(1);
        writeItemDefinition(normalizedName, storedItem, value);
        nameMap.put(normalizedName, storedItem);
        itemConfigNames.put(normalizedName, normalizedName);
        valueMap.put(storedItem, value);
        return true;
    }

    public boolean setItemValue(String name, int value) {
        String normalizedName = normalizeItemName(name);
        ItemStack item = nameMap.get(normalizedName);
        if (item == null || value < 1) {
            return false;
        }
        writeItemDefinition(itemConfigNames.get(normalizedName), item, value);
        valueMap.put(item, value);
        return true;
    }

    public boolean replaceItem(String name, ItemStack itemStack, int value) {
        String normalizedName = normalizeItemName(name);
        ItemStack oldItem = nameMap.get(normalizedName);
        if (oldItem == null || value < 1 || itemStack == null
                || itemStack.getType() == Material.AIR
                || findSimilarExcept(itemStack, normalizedName) != null) {
            return false;
        }

        ItemStack replacement = itemStack.clone();
        replacement.setAmount(1);
        writeItemDefinition(itemConfigNames.get(normalizedName), replacement, value);
        nameMap.put(normalizedName, replacement);
        valueMap.remove(oldItem);
        valueMap.put(replacement, value);
        return true;
    }

    public boolean removeItem(String name) {
        String normalizedName = normalizeItemName(name);
        ItemStack item = nameMap.get(normalizedName);
        if (item == null) {
            return false;
        }
        deleteItemDefinition(itemConfigNames.get(normalizedName));
        nameMap.remove(normalizedName);
        itemConfigNames.remove(normalizedName);
        valueMap.remove(item);
        return true;
    }

    public Integer getItemValue(String name) {
        try {
            ItemStack item = nameMap.get(normalizeItemName(name));
            return item == null ? null : valueMap.get(item);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public ItemStack findSimilar(ItemStack candidate) {
        return findSimilarExcept(candidate, null);
    }

    private ItemStack findSimilarExcept(ItemStack candidate, String excludedName) {
        for (Map.Entry<String, ItemStack> entry : nameMap.entrySet()) {
            if (entry.getKey().equals(excludedName)) {
                continue;
            }
            if (entry.getValue().isSimilar(candidate)) {
                return entry.getValue();
            }
        }
        return null;
    }

    private String normalizeItemName(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Use only letters, numbers, underscores, and hyphens in item names.");
        }
        return name.toLowerCase(Locale.ROOT);
    }

    private void writeItemDefinition(String key, ItemStack item, int value) {
        Object previousItem = itemsConfig.get(key);
        Object previousValue = itemsConfig.get(key + ".value");
        itemsConfig.set(key, item);
        itemsConfig.set(key + ".value", value);
        try {
            saveItems();
        } catch (IllegalStateException e) {
            itemsConfig.set(key, previousItem);
            itemsConfig.set(key + ".value", previousValue);
            throw e;
        }
    }

    private void deleteItemDefinition(String key) {
        Object previousItem = itemsConfig.get(key);
        Object previousValue = itemsConfig.get(key + ".value");
        itemsConfig.set(key, null);
        try {
            saveItems();
        } catch (IllegalStateException e) {
            itemsConfig.set(key, previousItem);
            itemsConfig.set(key + ".value", previousValue);
            throw e;
        }
    }

    private void saveItems() {
        try {
            itemsConfig.save(itemsFile);
        } catch (IOException e) {
            throw new IllegalStateException("Could not save items.yml.", e);
        }
    }

    private void migrateLegacyCurrencyText() {
        String currencyName = getConfig().getString("Currency.name", "essence");
        if (currencyName == null) {
            currencyName = "essence";
        }
        currencyName = currencyName.trim();
        for (String path : getCurrencyMessagePaths()) {
            String message = getConfig().getString(path);
            if (message != null) {
                getConfig().set(path, LEGACY_CURRENCY_NAME.matcher(message)
                        .replaceAll(Matcher.quoteReplacement(currencyName)));
            }
        }

        List<Map<String, Object>> milestones = new ArrayList<>();
        boolean migratedMilestones = false;
        for (Map<?, ?> entry : getConfig().getMapList("Features.playtime.milestones")) {
            Map<String, Object> migrated = new LinkedHashMap<>();
            for (Map.Entry<?, ?> value : entry.entrySet()) {
                if (value.getKey() instanceof String && !"vigor".equals(value.getKey())) {
                    migrated.put((String) value.getKey(), value.getValue());
                }
            }
            if (entry.containsKey("vigor")) {
                migratedMilestones = true;
                if (!migrated.containsKey("amount")) {
                    migrated.put("amount", entry.get("vigor"));
                }
            }
            milestones.add(migrated);
        }
        if (migratedMilestones) {
            getConfig().set("Features.playtime.milestones", milestones);
        }
    }

    private List<String> getCurrencyMessagePaths() {
        List<String> paths = new ArrayList<>();
        if (getConfig().isConfigurationSection("Messages")) {
            for (String key : getConfig().getConfigurationSection("Messages").getKeys(false)) {
                paths.add("Messages." + key);
            }
        }
        paths.add("Features.playtime.message");
        return paths;
    }
}
