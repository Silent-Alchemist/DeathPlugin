package com.isilently.deathplugin.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Date;

public final class BanScreen {
    public static final String PREFIX = "[DeathPlugin]";
    private static final DateTimeFormatter EXPIRATION_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd 'at' HH:mm:ss z");

    private BanScreen() {
    }

    public static Component format(String reason, Date expiration) {
        String message = reason.substring(PREFIX.length()).trim();
        Component result = Component.text()
                .append(Component.text("You are banned from this server.", NamedTextColor.DARK_RED))
                .append(Component.newline())
                .append(Component.text("Reason: ", NamedTextColor.GRAY))
                .append(Component.text(PREFIX, NamedTextColor.DARK_AQUA))
                .append(Component.space())
                .append(LegacyComponentSerializer.legacyAmpersand().deserialize(message)
                        .colorIfAbsent(NamedTextColor.RED))
                .append(Component.newline())
                .build();
        if (expiration == null) {
            return result.append(Component.text("This ban is permanent.", NamedTextColor.GRAY));
        }
        return result.append(Component.text("Your ban will be removed on ", NamedTextColor.GRAY))
                .append(Component.text(EXPIRATION_FORMAT.format(
                        expiration.toInstant().atZone(ZoneId.systemDefault())), NamedTextColor.YELLOW));
    }
}
