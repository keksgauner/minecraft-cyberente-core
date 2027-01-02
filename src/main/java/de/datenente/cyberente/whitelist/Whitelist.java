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

import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.hibernate.SharedState;
import de.datenente.cyberente.hibernate.Transactions;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Logger;
import org.hibernate.Session;

/**
 * The whitelist in the shared database. It counts the UUIDs, names are only for people. A server adds its whitelist of
 * Minecraft once, the first time it reads the list; after that {@link ServerWhitelist} fills that one from here. Everything
 * runs on database threads.
 *
 * <p>Who may join is always asked of the database. The copy in memory is read often, so that what another server or a website
 * changes also arrives here; without an answer everybody who is here may stay.
 */
final class Whitelist {

    private static final Duration PERIOD = Duration.ofSeconds(5);

    private final Logger logger;
    private final WhitelistTables tables;
    private final SharedState state;

    /** Asked from a database thread. */
    private final Supplier<Collection<Person>> minecraftPlayers;

    private volatile Snapshot last = Snapshot.EMPTY;

    /**
     * @param minecraftPlayers who is on the whitelist of Minecraft of this server
     * @param watcher gets the whole list each time it was read
     */
    Whitelist(
            Logger logger,
            PluginDatabase database,
            WhitelistTables tables,
            Supplier<Collection<Person>> minecraftPlayers,
            Consumer<Snapshot> watcher) {
        this.logger = logger;
        this.tables = tables;
        this.minecraftPlayers = minecraftPlayers;
        Transactions transactions = new Transactions(database.getHibernateConnection());
        this.state = new SharedState(logger, "Whitelist checks", database, transactions, again -> {
            this.last = transactions.run(this::read);
            watcher.accept(this.last);
        });
    }

    /** Not before the first tick: only then the server surely has the whitelist of Minecraft, which is taken only once. */
    void start(TaskScheduler scheduler) {
        scheduler.runGlobalLater(() -> this.state.start(scheduler, PERIOD), 1);
    }

    /** Closes the database too. */
    void stop() {
        this.state.stop();
    }

    /** The list as it was read last, from memory. */
    Snapshot last() {
        return this.last;
    }

    private Snapshot read(Session session) {
        if (this.tables.needsImport(session)) importOnce(session);
        return this.tables.snapshot(session);
    }

    /** What the list says about somebody who wants to join. Fails if the database does not answer. */
    CompletableFuture<Access> access(UUID player) {
        return this.state.change(
                "read the list",
                session -> {
                    Access access = this.tables.access(session, player);
                    if (!access.needsImport()) return access;
                    importOnce(session);
                    return this.tables.access(session, player);
                },
                access -> false);
    }

    /** Everybody on the list. */
    CompletableFuture<List<WhitelistRow>> rows() {
        return this.state.change("read the rows", this.tables::rows, found -> false);
    }

    /** Reads the list at once and not only with the next round. */
    CompletableFuture<Snapshot> reload() {
        return this.state
                .change("read the list again", session -> true, again -> true)
                .thenApply(done -> this.last);
    }

    /** False if the player is on it already. */
    CompletableFuture<Boolean> add(Person player, Editor by) {
        return this.state.change(
                "add a player",
                session -> this.tables.add(session, player, EntrySource.COMMAND, by),
                Boolean::booleanValue);
    }

    /**
     * Takes everybody with this name off the list.
     *
     * @return who that was; empty if nobody on it has the name
     */
    CompletableFuture<List<Person>> remove(String name, Editor by) {
        return this.state.change(
                "remove a player",
                session -> {
                    List<Person> found = this.tables.find(session, name);
                    found.forEach(player -> this.tables.remove(session, player.id(), by));
                    return found;
                },
                removed -> !removed.isEmpty());
    }

    /** Takes one player off the list. False if he is not on it any more. */
    CompletableFuture<Boolean> remove(Person player, Editor by) {
        return this.state.change(
                "remove a player", session -> this.tables.remove(session, player.id(), by), Boolean::booleanValue);
    }

    /** The player has a new name. */
    void rename(Person player) {
        this.state.change(
                "rename a player",
                session -> {
                    this.tables.rename(session, player);
                    return true;
                },
                renamed -> false);
    }

    /** For this server only. */
    CompletableFuture<Boolean> setEnabled(boolean enabled, Editor by) {
        return this.state.change(
                "switch the list",
                session -> {
                    // First, so nobody of this server is missing for a moment
                    if (this.tables.needsImport(session)) importOnce(session);
                    this.tables.setEnabled(session, enabled, by);
                    return true;
                },
                Boolean::booleanValue);
    }

    private void importOnce(Session session) {
        int added = this.tables.importOnce(session, this.minecraftPlayers.get());
        if (added > 0) this.logger.info("Added " + added + " players from the whitelist of Minecraft.");
    }
}
