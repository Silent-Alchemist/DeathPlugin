package com.isilently.deathplugin.utils;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;

public class PlaytimeMilestoneTest {
    private final List<PlaytimeMilestone> example = Arrays.asList(
            new PlaytimeMilestone(15, 1),
            new PlaytimeMilestone(30, 1),
            new PlaytimeMilestone(45, 1),
            new PlaytimeMilestone(60, 3));

    @Test
    public void awardsSixCurrencyByTheOneHourMilestone() {
        assertEquals(6, PlaytimeMilestone.rewardBetween(example, 0, 60 * 60));
    }

    @Test
    public void awardsTheMilestoneOnlyOnceAcrossFlushes() {
        assertEquals(3, PlaytimeMilestone.rewardBetween(example, 45 * 60, 60 * 60));
        assertEquals(60 * 60, PlaytimeMilestone.highestReached(example, 45 * 60, 60 * 60));
    }
}
