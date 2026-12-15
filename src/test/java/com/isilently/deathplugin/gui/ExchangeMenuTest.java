package com.isilently.deathplugin.gui;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ExchangeMenuTest {
    @Test
    public void calculatesPagesAtInventoryBoundaries() {
        assertEquals(1, ExchangeMenu.pageCount(0));
        assertEquals(1, ExchangeMenu.pageCount(45));
        assertEquals(2, ExchangeMenu.pageCount(46));
        assertEquals(2, ExchangeMenu.pageCount(90));
        assertEquals(3, ExchangeMenu.pageCount(91));
    }
}
