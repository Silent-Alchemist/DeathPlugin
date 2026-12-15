package com.isilently.deathplugin.utils;

import java.util.List;

public final class PlaytimeMilestone {
    private final int seconds;
    private final int amount;

    public PlaytimeMilestone(int minutes, int amount) {
        if (minutes <= 0 || minutes > 1440 || amount < 0) {
            throw new IllegalArgumentException("Playtime minutes must be between 1 and 1440, and amount cannot be negative.");
        }
        try {
            this.seconds = Math.multiplyExact(minutes, 60);
        } catch (ArithmeticException e) {
            throw new IllegalArgumentException("Playtime milestone is too large.", e);
        }
        this.amount = amount;
    }

    public int getSeconds() {
        return seconds;
    }

    public int getAmount() {
        return amount;
    }

    public static int rewardBetween(List<PlaytimeMilestone> milestones,
                                    int previouslyRewardedSeconds, int totalSeconds) {
        int reward = 0;
        for (PlaytimeMilestone milestone : milestones) {
            if (milestone.seconds > previouslyRewardedSeconds && milestone.seconds <= totalSeconds) {
                reward = Math.addExact(reward, milestone.amount);
            }
        }
        return reward;
    }

    public static int highestReached(List<PlaytimeMilestone> milestones,
                                     int previouslyRewardedSeconds, int totalSeconds) {
        int highest = previouslyRewardedSeconds;
        for (PlaytimeMilestone milestone : milestones) {
            if (milestone.seconds > previouslyRewardedSeconds && milestone.seconds <= totalSeconds) {
                highest = Math.max(highest, milestone.seconds);
            }
        }
        return highest;
    }
}
