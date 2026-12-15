package com.isilently.deathplugin.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CurrencyFormatterTest {
    @Test
    public void insertsConfiguredCurrencyName() {
        assertEquals("You received 3 essence.",
                CurrencyFormatter.format("You received 3 %currency%.", "essence"));
    }

    @Test
    public void replacesEveryCurrencyPlaceholder() {
        assertEquals("2 moon shards; 5 moon shards.",
                CurrencyFormatter.format("2 %currency%; 5 %currency%.", "moon shards"));
    }
}
