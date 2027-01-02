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

import de.datenente.cyberente.network.Person;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.hibernate.Session;
import org.hibernate.type.StandardBasicTypes;

/**
 * The tables of the whitelist, for one list and one server. All times are those of the database. Everything runs in the
 * transaction of the caller.
 */
final class WhitelistTables {

    /** The list of all servers. No server can have this name. */
    static final String SHARED = "*";

    private static final String ACCESS = "SELECT IF(COALESCE(s.enabled, l.enabled), 1, 0),"
            + " (SELECT COUNT(*) FROM whitelist_imports i WHERE i.listName = :list AND i.server = :server),"
            + " IF(e.active, 1, 0), e.name"
            + " FROM (SELECT 1 AS one) o"
            + " LEFT JOIN whitelist_switches s ON s.server = :server"
            + " LEFT JOIN whitelist_lists l ON l.name = :list"
            + " LEFT JOIN whitelist_entries e ON e.listName = :list AND e.playerUuid = :player";

    private static final String ACTIVATE = "UPDATE whitelist_entries SET active = TRUE, name = :name, source = :source,"
            + " added = UTC_TIMESTAMP(3), addedByUuid = :byUuid, addedByName = :byName,"
            + " removed = NULL, removedByUuid = NULL, removedByName = NULL"
            + " WHERE listName = :list AND playerUuid = :player AND active = FALSE";

    private static final String INSERT = "INSERT IGNORE INTO whitelist_entries"
            + " (listName, playerUuid, name, active, source, added, addedByUuid, addedByName)"
            + " VALUES (:list, :player, :name, TRUE, :source, UTC_TIMESTAMP(3), :byUuid, :byName)";

    private static final String DEACTIVATE = "UPDATE whitelist_entries SET active = FALSE, removed = UTC_TIMESTAMP(3),"
            + " removedByUuid = :byUuid, removedByName = :byName"
            + " WHERE listName = :list AND playerUuid = :player AND active = TRUE";

    /** The server itself first, then what was set for the whole list before each server had its own switch. */
    private static final String STATE = "SELECT IF(enabled, 1, 0) FROM ("
            + "SELECT enabled, 0 AS place FROM whitelist_switches WHERE server = :server"
            + " UNION ALL SELECT enabled, 1 FROM whitelist_lists WHERE name = :list) found ORDER BY place LIMIT 1";

    private static final String SWITCH = "INSERT INTO whitelist_switches (server, enabled, changed, changedByUuid,"
            + " changedByName) VALUES (:server, :enabled, UTC_TIMESTAMP(3), :byUuid, :byName)"
            + " ON DUPLICATE KEY UPDATE enabled = VALUES(enabled), changed = VALUES(changed),"
            + " changedByUuid = VALUES(changedByUuid), changedByName = VALUES(changedByName)";

    private static final String ROWS = "SELECT playerUuid, name, source,"
            + " TIMESTAMPDIFF(MICROSECOND, '1970-01-01', added), addedByName FROM whitelist_entries"
            + " WHERE listName = :list AND active = TRUE ORDER BY name, id";

    private final String list;
    private final String server;

    /**
     * @param shared whether all servers have one list
     * @param server name of this server
     */
    WhitelistTables(boolean shared, String server) {
        this.list = shared ? SHARED : server;
        this.server = server;
    }

    // region Read
    Access access(Session session, UUID player) {
        Object[] row = session.createNativeQuery(ACCESS, Object[].class)
                .setParameter("list", this.list)
                .setParameter("server", this.server)
                .setParameter("player", player.toString())
                .getSingleResult();
        return new Access(number(row[0]) != 0, number(row[1]) != 0, number(row[2]) != 0, (String) row[3]);
    }

    /** Whether this server has not added its whitelist of Minecraft yet. */
    boolean needsImport(Session session) {
        return number(session.createNativeQuery(
                                "SELECT COUNT(*) FROM whitelist_imports WHERE listName = :list AND server = :server",
                                Object.class)
                        .setParameter("list", this.list)
                        .setParameter("server", this.server)
                        .getSingleResult())
                == 0;
    }

    /** On or off on this server; empty if nobody has ever switched it. */
    private Optional<Boolean> state(Session session) {
        return session
                .createNativeQuery(STATE, Object.class)
                .setParameter("server", this.server)
                .setParameter("list", this.list)
                .getResultList()
                .stream()
                .findFirst()
                .map(enabled -> number(enabled) != 0);
    }

    Snapshot snapshot(Session session) {
        List<Person> players = new ArrayList<>();
        Set<UUID> removed = new HashSet<>();
        List<Object[]> rows = session.createNativeQuery(
                        "SELECT playerUuid, name, IF(active, 1, 0) FROM whitelist_entries WHERE listName = :list"
                                + " ORDER BY name, id",
                        Object[].class)
                .setParameter("list", this.list)
                .getResultList();
        for (Object[] row : rows) {
            UUID id = UUID.fromString((String) row[0]);
            if (number(row[2]) != 0) players.add(new Person(id, (String) row[1]));
            else removed.add(id);
        }
        Optional<Boolean> state = state(session);
        return new Snapshot(state.orElse(false), state.isPresent(), List.copyOf(players), Set.copyOf(removed));
    }

    /** Everybody on the list, by name. */
    List<WhitelistRow> rows(Session session) {
        return session.createNativeQuery(ROWS, Object[].class).setParameter("list", this.list).getResultList().stream()
                .map(row -> new WhitelistRow(
                        new Person(UUID.fromString((String) row[0]), (String) row[1]),
                        (String) row[2],
                        Instant.EPOCH.plus(number(row[3]), ChronoUnit.MICROS),
                        (String) row[4]))
                .toList();
    }
    // endregion

    // region Write
    /** @return false if he is on it already */
    boolean add(Session session, Person player, EntrySource source, Editor by) {
        return write(session, ACTIVATE, player, source, by) || write(session, INSERT, player, source, by);
    }

    private boolean write(Session session, String sql, Person player, EntrySource source, Editor by) {
        return session.createNativeMutationQuery(sql)
                        .setParameter("list", this.list)
                        .setParameter("player", player.id().toString())
                        .setParameter("name", player.name())
                        .setParameter("source", source.name())
                        .setParameter("byUuid", by.idText(), StandardBasicTypes.STRING)
                        .setParameter("byName", by.name())
                        .executeUpdate()
                > 0;
    }

    /** Active entries with this name, more than one if a player got the former name of another one. */
    List<Person> find(Session session, String name) {
        return session
                .createNativeQuery(
                        "SELECT playerUuid, name FROM whitelist_entries WHERE listName = :list AND name = :name"
                                + " AND active = TRUE",
                        Object[].class)
                .setParameter("list", this.list)
                .setParameter("name", name)
                .getResultList()
                .stream()
                .map(row -> new Person(UUID.fromString((String) row[0]), (String) row[1]))
                .toList();
    }

    /** @return false if he is not on it */
    boolean remove(Session session, UUID player, Editor by) {
        return session.createNativeMutationQuery(DEACTIVATE)
                        .setParameter("list", this.list)
                        .setParameter("player", player.toString())
                        .setParameter("byUuid", by.idText(), StandardBasicTypes.STRING)
                        .setParameter("byName", by.name())
                        .executeUpdate()
                > 0;
    }

    void rename(Session session, Person player) {
        session.createNativeMutationQuery(
                        "UPDATE whitelist_entries SET name = :name WHERE listName = :list AND playerUuid = :player")
                .setParameter("name", player.name())
                .setParameter("list", this.list)
                .setParameter("player", player.id().toString())
                .executeUpdate();
    }

    /** For this server only. */
    void setEnabled(Session session, boolean enabled, Editor by) {
        session.createNativeMutationQuery(SWITCH)
                .setParameter("server", this.server)
                .setParameter("enabled", enabled)
                .setParameter("byUuid", by.idText(), StandardBasicTypes.STRING)
                .setParameter("byName", by.name())
                .executeUpdate();
    }

    /**
     * Adds the whitelist of Minecraft, once per server and list. Whoever has a row stays as he is, so nobody who was removed
     * comes back.
     *
     * @return how many are new; 0 if this server has done it before
     */
    int importOnce(Session session, Collection<Person> players) {
        boolean first = session.createNativeMutationQuery("INSERT IGNORE INTO whitelist_imports"
                                + " (listName, server, imported) VALUES (:list, :server, UTC_TIMESTAMP(3))")
                        .setParameter("list", this.list)
                        .setParameter("server", this.server)
                        .executeUpdate()
                > 0;
        if (!first) return 0;
        Editor by = new Editor(null, this.server);
        int added = 0;
        for (Person player : players) {
            if (write(session, INSERT, player, EntrySource.MINECRAFT, by)) added++;
        }
        return added;
    }
    // endregion

    private static long number(Object value) {
        return ((Number) value).longValue();
    }
}
