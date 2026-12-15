package com.isilently.deathplugin.utils;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.junit.Test;

import java.time.Instant;
import java.util.Date;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class BanScreenTest {
    @Test
    public void formatsPermanentBanWithDefaultColors() {
        Component screen = BanScreen.format("[DeathPlugin] Not enough essence.", null);
        assertEquals("You are banned from this server.\nReason: [DeathPlugin] Not enough essence.\n"
                + "This ban is permanent.", PlainTextComponentSerializer.plainText().serialize(screen));
        assertEquals(NamedTextColor.DARK_RED, screen.children().get(0).color());
        assertEquals(NamedTextColor.DARK_AQUA, screen.children().get(3).color());
        assertEquals(NamedTextColor.RED, screen.children().get(5).color());
    }

    @Test
    public void formatsTemporaryBanAndCustomReasonColor() {
        Component screen = BanScreen.format("[DeathPlugin] &bCustom reason",
                Date.from(Instant.parse("2026-12-16T00:00:00Z")));
        String text = PlainTextComponentSerializer.plainText().serialize(screen);
        assertTrue(text.contains("[DeathPlugin] Custom reason"));
        assertTrue(text.contains("Your ban will be removed on "));
        assertEquals(NamedTextColor.AQUA, screen.children().get(5).color());
        assertEquals(NamedTextColor.YELLOW, screen.children().get(8).color());
    }
}
