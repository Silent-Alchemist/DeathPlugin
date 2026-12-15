package com.isilently.deathplugin.utils;

import org.junit.Test;

import java.time.Instant;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class BanDurationTest {
    @Test
    public void parsesCompoundDuration() {
        Instant now = Instant.parse("2026-01-01T00:00:00Z");
        Date expiry = BanDuration.expiration("1d12h", now);

        assertEquals(Date.from(now.plusSeconds(129600)), expiry);
    }

    @Test
    public void supportsPermanentBansAndZeroCooldown() {
        assertNull(BanDuration.expiration("0", Instant.EPOCH));
        assertEquals(0, BanDuration.durationMillis("0"));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejectsInvalidDuration() {
        BanDuration.durationMillis("24 hours");
    }
}
