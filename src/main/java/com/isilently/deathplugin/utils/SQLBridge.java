package com.isilently.deathplugin.utils;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SQLBridge {
    private final String url;
    private final String user;
    private final String password;
    private final Logger logger;
    private Connection connection;

    public SQLBridge(String url, String user, String password, Logger logger) {
        this.url = url;
        this.user = user;
        this.password = password;
        this.logger = logger;

        try {
            connection = DriverManager.getConnection(url, user, password);
            initializeSchema();
        } catch (SQLException e) {
            close();
            throw new IllegalStateException("Could not initialize the DeathPlugin database.", e);
        }
    }

    private void initializeSchema() throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "CREATE TABLE IF NOT EXISTS player_data (" +
                        "UUID VARCHAR(36) NOT NULL PRIMARY KEY," +
                        "Name VARCHAR(32) NOT NULL," +
                        "Money INT NOT NULL," +
                        "LastOnline DATE NOT NULL," +
                        "Banned BOOLEAN NOT NULL," +
                        "LastVote BIGINT NOT NULL DEFAULT 0" +
                        ")")) {
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT LastVote FROM player_data WHERE 1 = 0")) {
            statement.executeQuery();
        } catch (SQLException missingColumn) {
            if (!"42S22".equals(missingColumn.getSQLState()) && missingColumn.getErrorCode() != 1054) {
                throw missingColumn;
            }
            try (PreparedStatement statement = connection.prepareStatement(
                    "ALTER TABLE player_data ADD COLUMN LastVote BIGINT NOT NULL DEFAULT 0")) {
                statement.executeUpdate();
            }
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "CREATE TABLE IF NOT EXISTS vote_cooldowns (" +
                        "UUID VARCHAR(36) NOT NULL," +
                        "VoteSite VARCHAR(128) NOT NULL," +
                        "LastVote BIGINT NOT NULL," +
                        "PRIMARY KEY (UUID, VoteSite)" +
                        ")")) {
            statement.executeUpdate();
        }

        try (PreparedStatement statement = connection.prepareStatement(
                "CREATE TABLE IF NOT EXISTS player_playtime (" +
                        "UUID VARCHAR(36) NOT NULL PRIMARY KEY," +
                        "PlayDate DATE NOT NULL," +
                        "PlaySeconds INT NOT NULL DEFAULT 0," +
                        "RewardedSeconds INT NOT NULL DEFAULT 0" +
                        ")")) {
            statement.executeUpdate();
        }
    }

    private synchronized Connection getConnection() {
        try {
            if (connection == null || connection.isClosed()) {
                connection = DriverManager.getConnection(url, user, password);
            }
            return connection;
        } catch (SQLException e) {
            logger.log(Level.SEVERE, "DeathPlugin cannot connect to its database.", e);
            throw new IllegalStateException("DeathPlugin database connection is unavailable.", e);
        }
    }

    public synchronized boolean playerExist(UUID uuid) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "SELECT 1 FROM player_data WHERE UUID = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet results = statement.executeQuery()) {
                return results.next();
            }
        } catch (SQLException e) {
            throw databaseError("checking whether a player exists", e);
        }
    }

    public synchronized boolean playerExist(String name) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "SELECT 1 FROM player_data WHERE Name = ?")) {
            statement.setString(1, name);
            try (ResultSet results = statement.executeQuery()) {
                return results.next();
            }
        } catch (SQLException e) {
            throw databaseError("checking whether a player exists", e);
        }
    }

    public synchronized UUID getUUID(String name) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "SELECT UUID FROM player_data WHERE Name = ?")) {
            statement.setString(1, name);
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? UUID.fromString(results.getString("UUID")) : null;
            }
        } catch (SQLException e) {
            throw databaseError("looking up a player's UUID", e);
        }
    }

    public synchronized boolean isBanned(UUID uuid) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "SELECT Banned FROM player_data WHERE UUID = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet results = statement.executeQuery()) {
                return results.next() && results.getBoolean("Banned");
            }
        } catch (SQLException e) {
            throw databaseError("checking plugin ban status", e);
        }
    }

    public synchronized void banPlayer(UUID uuid, boolean banStatus) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET Banned = ? WHERE UUID = ?")) {
            statement.setBoolean(1, banStatus);
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw databaseError("updating plugin ban status", e);
        }
    }

    public synchronized void createPlayerData(UUID uuid, String name) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "INSERT INTO player_data (UUID, Name, Money, LastOnline, Banned, LastVote) " +
                        "VALUES (?, ?, 0, ?, FALSE, 0)")) {
            statement.setString(1, uuid.toString());
            statement.setString(2, name);
            statement.setDate(3, java.sql.Date.valueOf(LocalDate.now().minusDays(1)));
            statement.executeUpdate();
        } catch (SQLException e) {
            throw databaseError("creating player data", e);
        }
    }

    public synchronized void updateName(UUID uuid, String name) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET Name = ? WHERE UUID = ?")) {
            statement.setString(1, name);
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw databaseError("updating a player's name", e);
        }
    }

    public synchronized boolean claimDailyJoinReward(UUID uuid, LocalDate today, int reward) {
        if (reward < 0) {
            throw new IllegalArgumentException("Daily reward cannot be negative.");
        }
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET LastOnline = ?, Money = Money + ? " +
                        "WHERE UUID = ? AND LastOnline < ? AND Money <= ?")) {
            java.sql.Date rewardDate = java.sql.Date.valueOf(today);
            statement.setDate(1, rewardDate);
            statement.setInt(2, reward);
            statement.setString(3, uuid.toString());
            statement.setDate(4, rewardDate);
            statement.setInt(5, Integer.MAX_VALUE - reward);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw databaseError("claiming a daily join reward", e);
        }
    }

    public synchronized int recordPlaytime(UUID uuid, LocalDate today, int elapsedSeconds,
                                           List<PlaytimeMilestone> milestones) {
        if (elapsedSeconds < 0) {
            throw new IllegalArgumentException("Elapsed playtime cannot be negative.");
        }

        Connection current = getConnection();
        try {
            current.setAutoCommit(false);
            try {
                try (PreparedStatement insert = current.prepareStatement(
                        "INSERT IGNORE INTO player_playtime (UUID, PlayDate, PlaySeconds, RewardedSeconds) " +
                                "VALUES (?, ?, 0, 0)")) {
                    insert.setString(1, uuid.toString());
                    insert.setDate(2, java.sql.Date.valueOf(today));
                    insert.executeUpdate();
                }

                LocalDate playDate;
                int storedSeconds;
                int rewardedSeconds;
                try (PreparedStatement select = current.prepareStatement(
                        "SELECT PlayDate, PlaySeconds, RewardedSeconds FROM player_playtime " +
                                "WHERE UUID = ? FOR UPDATE")) {
                    select.setString(1, uuid.toString());
                    try (ResultSet results = select.executeQuery()) {
                        if (!results.next()) {
                            current.rollback();
                            return 0;
                        }
                        playDate = results.getDate("PlayDate").toLocalDate();
                        storedSeconds = results.getInt("PlaySeconds");
                        rewardedSeconds = results.getInt("RewardedSeconds");
                    }
                }

                if (!playDate.equals(today)) {
                    storedSeconds = 0;
                    rewardedSeconds = 0;
                }

                int totalSeconds = (int) Math.min(86400L, (long) storedSeconds + elapsedSeconds);
                int reward = PlaytimeMilestone.rewardBetween(milestones, rewardedSeconds, totalSeconds);
                int throughSeconds = PlaytimeMilestone.highestReached(
                        milestones, rewardedSeconds, totalSeconds);

                if (reward > 0) {
                    try (PreparedStatement balance = current.prepareStatement(
                            "SELECT Money FROM player_data WHERE UUID = ? FOR UPDATE")) {
                        balance.setString(1, uuid.toString());
                        try (ResultSet results = balance.executeQuery()) {
                            if (!results.next() || results.getInt("Money") > Integer.MAX_VALUE - reward) {
                                reward = 0;
                                throughSeconds = rewardedSeconds;
                            }
                        }
                    }
                    if (reward > 0) {
                        try (PreparedStatement updateBalance = current.prepareStatement(
                                "UPDATE player_data SET Money = Money + ? WHERE UUID = ?")) {
                            updateBalance.setInt(1, reward);
                            updateBalance.setString(2, uuid.toString());
                            updateBalance.executeUpdate();
                        }
                    }
                }

                try (PreparedStatement update = current.prepareStatement(
                        "UPDATE player_playtime SET PlayDate = ?, PlaySeconds = ?, RewardedSeconds = ? " +
                                "WHERE UUID = ?")) {
                    update.setDate(1, java.sql.Date.valueOf(today));
                    update.setInt(2, totalSeconds);
                    update.setInt(3, throughSeconds);
                    update.setString(4, uuid.toString());
                    update.executeUpdate();
                }
                current.commit();
                return reward;
            } catch (SQLException | ArithmeticException e) {
                current.rollback();
                throw e;
            } finally {
                current.setAutoCommit(true);
            }
        } catch (SQLException | ArithmeticException e) {
            throw databaseError("recording daily playtime", e instanceof SQLException
                    ? (SQLException) e : new SQLException("Playtime reward total overflowed.", e));
        }
    }

    public synchronized int getMoney(UUID uuid) {
        try (PreparedStatement statement = getConnection().prepareStatement(
                "SELECT Money FROM player_data WHERE UUID = ?")) {
            statement.setString(1, uuid.toString());
            try (ResultSet results = statement.executeQuery()) {
                return results.next() ? results.getInt("Money") : 0;
            }
        } catch (SQLException e) {
            throw databaseError("reading a player's balance", e);
        }
    }

    public synchronized void setMoney(UUID uuid, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("A currency balance cannot be negative.");
        }
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET Money = ? WHERE UUID = ?")) {
            statement.setInt(1, amount);
            statement.setString(2, uuid.toString());
            statement.executeUpdate();
        } catch (SQLException e) {
            throw databaseError("setting a player's balance", e);
        }
    }

    public synchronized boolean addMoney(UUID uuid, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("The amount must not be negative.");
        }
        if (amount == 0) {
            return playerExist(uuid);
        }
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET Money = Money + ? " +
                        "WHERE UUID = ? AND Money <= ?")) {
            statement.setInt(1, amount);
            statement.setString(2, uuid.toString());
            statement.setInt(3, Integer.MAX_VALUE - amount);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw databaseError("adding to a player's balance", e);
        }
    }

    public synchronized boolean removeMoney(UUID uuid, int amount) {
        if (amount < 0) {
            throw new IllegalArgumentException("The amount must not be negative.");
        }
        if (amount == 0) {
            return playerExist(uuid);
        }
        try (PreparedStatement statement = getConnection().prepareStatement(
                "UPDATE player_data SET Money = Money - ? WHERE UUID = ? AND Money >= ?")) {
            statement.setInt(1, amount);
            statement.setString(2, uuid.toString());
            statement.setInt(3, amount);
            return statement.executeUpdate() == 1;
        } catch (SQLException e) {
            throw databaseError("deducting from a player's balance", e);
        }
    }

    public synchronized boolean transferMoney(UUID sender, UUID receiver, int amount) {
        if (amount <= 0 || sender.equals(receiver)) {
            return false;
        }

        Connection current = getConnection();
        try {
            current.setAutoCommit(false);
            try (PreparedStatement debit = current.prepareStatement(
                    "UPDATE player_data SET Money = Money - ? WHERE UUID = ? AND Money >= ?");
                 PreparedStatement credit = current.prepareStatement(
                         "UPDATE player_data SET Money = Money + ? WHERE UUID = ? AND Money <= ?")) {
                debit.setInt(1, amount);
                debit.setString(2, sender.toString());
                debit.setInt(3, amount);
                if (debit.executeUpdate() != 1) {
                    current.rollback();
                    return false;
                }

                credit.setInt(1, amount);
                credit.setString(2, receiver.toString());
                credit.setInt(3, Integer.MAX_VALUE - amount);
                if (credit.executeUpdate() != 1) {
                    current.rollback();
                    return false;
                }
                current.commit();
                return true;
            } catch (SQLException e) {
                current.rollback();
                throw e;
            } finally {
                current.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw databaseError("transferring currency", e);
        }
    }

    public synchronized boolean addVoteReward(UUID uuid, String service, int reward,
                                              long nowMillis, long cooldownMillis) {
        if (reward < 0 || cooldownMillis < 0) {
            throw new IllegalArgumentException("Vote reward and cooldown must not be negative.");
        }
        if (service == null || service.trim().isEmpty()) {
            throw new IllegalArgumentException("Vote service name cannot be empty.");
        }
        long eligibleAfter = cooldownMillis >= nowMillis
                ? Long.MIN_VALUE
                : nowMillis - cooldownMillis;
        String normalizedService = service.trim().toLowerCase(Locale.ROOT);
        Connection current = getConnection();
        try {
            current.setAutoCommit(false);
            try {
                try (PreparedStatement insert = current.prepareStatement(
                        "INSERT IGNORE INTO vote_cooldowns (UUID, VoteSite, LastVote) VALUES (?, ?, 0)")) {
                    insert.setString(1, uuid.toString());
                    insert.setString(2, normalizedService);
                    insert.executeUpdate();
                }

                long lastVote;
                try (PreparedStatement select = current.prepareStatement(
                        "SELECT LastVote FROM vote_cooldowns WHERE UUID = ? AND VoteSite = ? FOR UPDATE")) {
                    select.setString(1, uuid.toString());
                    select.setString(2, normalizedService);
                    try (ResultSet results = select.executeQuery()) {
                        if (!results.next()) {
                            current.rollback();
                            return false;
                        }
                        lastVote = results.getLong("LastVote");
                    }
                }
                if (lastVote != 0 && lastVote > eligibleAfter) {
                    current.rollback();
                    return false;
                }

                try (PreparedStatement balance = current.prepareStatement(
                        "SELECT Money FROM player_data WHERE UUID = ? FOR UPDATE")) {
                    balance.setString(1, uuid.toString());
                    try (ResultSet results = balance.executeQuery()) {
                        if (!results.next() || results.getInt("Money") > Integer.MAX_VALUE - reward) {
                            current.rollback();
                            return false;
                        }
                    }
                }

                if (reward > 0) {
                    try (PreparedStatement updateBalance = current.prepareStatement(
                            "UPDATE player_data SET Money = Money + ? WHERE UUID = ?")) {
                        updateBalance.setInt(1, reward);
                        updateBalance.setString(2, uuid.toString());
                        updateBalance.executeUpdate();
                    }
                }
                try (PreparedStatement updateVote = current.prepareStatement(
                        "UPDATE vote_cooldowns SET LastVote = ? WHERE UUID = ? AND VoteSite = ?")) {
                    updateVote.setLong(1, nowMillis);
                    updateVote.setString(2, uuid.toString());
                    updateVote.setString(3, normalizedService);
                    updateVote.executeUpdate();
                }
                current.commit();
                return true;
            } catch (SQLException e) {
                current.rollback();
                throw e;
            } finally {
                current.setAutoCommit(true);
            }
        } catch (SQLException e) {
            throw databaseError("applying a vote reward", e);
        }
    }

    public synchronized void close() {
        if (connection != null) {
            try {
                connection.close();
            } catch (SQLException e) {
                logger.log(Level.WARNING, "Could not close the DeathPlugin database connection.", e);
            }
        }
    }

    private IllegalStateException databaseError(String action, SQLException cause) {
        logger.log(Level.SEVERE, "Database error while " + action + ".", cause);
        return new IllegalStateException("Database error while " + action + ".", cause);
    }
}
