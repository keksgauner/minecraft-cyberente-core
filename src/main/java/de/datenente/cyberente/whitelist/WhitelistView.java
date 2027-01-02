/*
 * MIT License
 *
 * Copyright (c) 2025 - 2026 KeksGauner, CyberEnte
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package de.datenente.cyberente.whitelist;

import de.datenente.cyberente.messages.ChatList;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.utils.TimeFormat;
import java.util.ArrayList;
import java.util.List;
import net.kyori.adventure.text.Component;

/** What the whitelist looks like in words. */
final class WhitelistView {

    private final boolean shared;
    private final Messages messages;

    /** @param shared whether all servers have one list */
    WhitelistView(boolean shared, Messages messages) {
        this.shared = shared;
        this.messages = messages;
    }

    /** For the console, which has no menus and enough room, and for an empty list. */
    List<Component> lines(boolean enabled, List<WhitelistRow> rows) {
        List<Component> lines = new ArrayList<>();
        lines.add(new ChatList(this.messages).title(this.messages.text("whitelist.list.title")));
        lines.add(state(enabled, rows.size()));
        if (rows.isEmpty()) lines.add(this.messages.text("whitelist.list.empty"));
        for (WhitelistRow row : rows) {
            lines.add(
                    this.messages.text("whitelist.list.row-plain", row.player().name(), origin(row)));
        }
        return lines;
    }

    /** On or off here, whose list it is, and how many players. */
    Component state(boolean enabled, int players) {
        return this.messages.text(
                "whitelist.list.state-here",
                this.messages.text(enabled ? "common.on" : "common.off"),
                this.messages.text(this.shared ? "whitelist.list.shared" : "whitelist.list.own"),
                players);
    }

    /** Since when a player is on it, and by whom. */
    Component origin(WhitelistRow row) {
        String key = EntrySource.MINECRAFT.name().equals(row.source())
                ? "whitelist.list.from-minecraft"
                : "whitelist.list.added";
        return this.messages.text(key, TimeFormat.dateTime(row.added()), row.addedBy());
    }
}
