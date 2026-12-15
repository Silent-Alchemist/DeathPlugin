package com.isilently.deathplugin.utils;

public final class CurrencyFormatter {
    private CurrencyFormatter() {
    }

    public static String format(String message, String currencyName) {
        return message.replace("%currency%", currencyName);
    }
}
