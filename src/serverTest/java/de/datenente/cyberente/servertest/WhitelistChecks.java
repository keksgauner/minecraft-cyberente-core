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
package de.datenente.cyberente.servertest;

import com.destroystokyo.paper.profile.PlayerProfile;
import de.datenente.cyberente.core.CyberEnteCore;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.whitelist.WhitelistModule;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent;
import org.bukkit.event.player.AsyncPlayerPreLoginEvent.Result;

/** The whitelist with real logins up to the point where the player would appear, and with a second server. */
final class WhitelistChecks {

    /** On the whitelist of Minecraft. */
    private static final String OLD = "OldFriend";

    private static final String NEW = "NewFriend";
    private static final String STRANGER = "Stranger";
    private static final String ADMIN = "TheAdmin";
    private static final String SHARED = "*";

    private final CoreServerTest test;
    private final CyberEnteCore core;
    private final PluginDatabase database;

    WhitelistChecks(CoreServerTest test, CyberEnteCore core) {
        this.test = test;
        this.core = core;
        this.database = core.getDatabases().openShared(core.getCoreConfig().getSharedDatabase(), test);
    }

    static void failsWithoutDatabase(CoreServerTest test) throws Exception {
        operator(test, true);
        CoreServerTest.isTrue(!isAllowed(STRANGER), "a stranger gets in");
        CoreServerTest.isTrue(isAllowed(ADMIN), "the OP is locked out");
        operator(test, false);
        CoreServerTest.isTrue(!isAllowed(ADMIN), "no OP any more, but he gets in");
    }

    void run() {
        this.test.check("whitelist: off until it is switched on", () -> {
            CoreServerTest.isTrue(isAllowed(STRANGER), "nobody gets in");
            command("add " + STRANGER);
            CoreServerTest.eventually(() -> isListed(SHARED, STRANGER), "not added");
            command("remove " + STRANGER);
            CoreServerTest.eventually(() -> !isListed(SHARED, STRANGER), "not removed");
            CoreServerTest.isTrue(isAllowed(STRANGER), "the list is off");
        });
        this.test.check("whitelist: takes the players of Minecraft", this::takesOver);
        this.test.check("whitelist: the one of the server follows the database", this::fillsTheServer);
        this.test.check("whitelist: OPs always get in", () -> {
            CoreServerTest.isTrue(!isAllowed(ADMIN), "gets in without being an OP");
            operator(this.test, true);
            CoreServerTest.isTrue(isAllowed(ADMIN), "locked out");
            operator(this.test, false);
        });
        this.test.check("whitelist: players come and go by name", this::addsAndRemoves);
        this.test.check("whitelist: the UUID counts, not the name", this::comparesIds);
        this.test.check("whitelist: another server does not bring removed players back", this::keepsRemoved);
        this.test.check("whitelist: a server can have its own", this::hasItsOwn);
        this.test.check("whitelist: each server has its own switch", this::switchesAlone);
        this.test.check("whitelist: another program writes the tables", this::readsOthers);
        this.test.check("whitelist: off again", () -> {
            command("off");
            CoreServerTest.eventually(() -> isAllowed(STRANGER), "still on");
            CoreServerTest.eventually(() -> !Bukkit.hasWhitelist(), "the one of the server is still on");
            command("list");
            command("reload");
        });
    }

    private void takesOver() throws Exception {
        // The core has read its list long ago, so a new server brings the player. The core may be faster and remove
        // him.
        for (int round = 0; round < 5 && !isListed(SHARED, OLD); round++) {
            whitelistOfMinecraft(OLD, true);
            String server = "old" + round;
            withServer(true, server, command -> CoreServerTest.eventually(() -> imports(server) == 1, "added no list"));
        }
        command("on");
        CoreServerTest.eventually(() -> !isAllowed(STRANGER), "a stranger gets in");
        CoreServerTest.isTrue(isAllowed(OLD), "not taken over");
        CoreServerTest.isTrue(
                PlainTextComponentSerializer.plainText()
                        .serialize(login(id(STRANGER), STRANGER).kickMessage())
                        .contains("Whitelist"),
                "no text");
    }

    private void fillsTheServer() throws Exception {
        CoreServerTest.eventually(() -> Bukkit.hasWhitelist() && isWhitelisted(OLD), "not filled");
        whitelistOfMinecraft(STRANGER, true);
        whitelistOfMinecraft(OLD, false);
        CoreServerTest.eventually(() -> isWhitelisted(OLD) && !isWhitelisted(STRANGER), "changes of others stay");
    }

    private void addsAndRemoves() throws Exception {
        CoreServerTest.isTrue(!isAllowed(NEW), "gets in too early");
        command("add " + NEW);
        CoreServerTest.eventually(() -> isAllowed(NEW), "not added");
        command("remove " + NEW.toLowerCase());
        CoreServerTest.eventually(() -> !isAllowed(NEW), "not removed");
        command("add " + NEW);
        CoreServerTest.eventually(() -> isAllowed(NEW), "does not come back");
        command("add .Nobody_Knows");
        command("list");
    }

    private void comparesIds() throws Exception {
        CoreServerTest.isTrue(
                login(UUID.randomUUID(), NEW).getLoginResult() == Result.KICK_WHITELIST, "the name is enough");
        CoreServerTest.isTrue(login(id(NEW), "Renamed").getLoginResult() == Result.ALLOWED, "a new name is refused");
        CoreServerTest.eventually(
                () -> count("SELECT COUNT(*) FROM whitelist_entries WHERE name = 'Renamed' AND active = TRUE") == 1,
                "the new name is not saved");
        login(id(NEW), NEW);
    }

    private void keepsRemoved() throws Exception {
        command("remove " + OLD);
        CoreServerTest.eventually(() -> !isAllowed(OLD), "not removed");
        withServer(true, "two", command -> {
            command.execute(Bukkit.getConsoleSender(), "whitelist", new String[] {"on"});
            CoreServerTest.eventually(() -> imports("two") == 1, "the other server did not add its list");
        });
        CoreServerTest.isTrue(!isAllowed(OLD), "is back");
        command("on");
        CoreServerTest.isTrue(!isAllowed(OLD), "is back after switching on again");
    }

    private void hasItsOwn() throws Exception {
        withServer(false, "solo", command -> {
            command.execute(Bukkit.getConsoleSender(), "whitelist", new String[] {"add", STRANGER});
            CoreServerTest.eventually(() -> isListed("solo", STRANGER), "not on the own list");
        });
        CoreServerTest.isTrue(!isAllowed(STRANGER), "got on the list of all servers");
    }

    private void switchesAlone() throws Exception {
        CoreServerTest.isTrue(!isAllowed(STRANGER), "the list is off");
        withServer(true, "open", command -> {
            command.execute(Bukkit.getConsoleSender(), "whitelist", new String[] {"off"});
            CoreServerTest.eventually(() -> isSwitched("open", false), "not switched off");
        });
        CoreServerTest.isTrue(!isAllowed(STRANGER), "off on this server too");
        // As from before each server had its own switch: what was set for all still counts for a server without one
        sql("INSERT INTO whitelist_lists (name, enabled, changed, changedByName) VALUES ('*', TRUE,"
                + " UTC_TIMESTAMP(3), 'CONSOLE') ON DUPLICATE KEY UPDATE enabled = TRUE");
        sql("DELETE FROM whitelist_switches");
        CoreServerTest.isTrue(!isAllowed(STRANGER), "the former state is forgotten");
        sql("UPDATE whitelist_lists SET enabled = FALSE WHERE name = '*'");
        CoreServerTest.isTrue(isAllowed(STRANGER), "the former switch does not count");
        command("on");
        CoreServerTest.eventually(() -> !isAllowed(STRANGER), "not switched on");
    }

    private boolean isSwitched(String server, boolean on) throws Exception {
        return count("SELECT COUNT(*) FROM whitelist_switches WHERE server = '" + server + "' AND enabled = " + on)
                == 1;
    }

    /** The statements of {@code docs/whitelist.md}. */
    private void readsOthers() throws Exception {
        sql(
                "INSERT INTO whitelist_entries (listName, playerUuid, name, active, source, added, addedByName) VALUES ('*', '"
                        + id(STRANGER) + "', '" + STRANGER + "', TRUE, 'WEBSITE', UTC_TIMESTAMP(3), 'Website')"
                        + " ON DUPLICATE KEY UPDATE name = VALUES(name), active = TRUE, source = VALUES(source),"
                        + " added = VALUES(added), addedByUuid = NULL, addedByName = VALUES(addedByName), removed = NULL,"
                        + " removedByUuid = NULL, removedByName = NULL");
        CoreServerTest.isTrue(isAllowed(STRANGER), "not added");
        sql("UPDATE whitelist_entries SET active = FALSE, removed = UTC_TIMESTAMP(3), removedByName = 'Website'"
                + " WHERE listName = '*' AND playerUuid = '" + id(STRANGER) + "'");
        CoreServerTest.isTrue(!isAllowed(STRANGER), "not removed");
    }

    // region Tools
    @FunctionalInterface
    private interface ServerCheck {
        void run(Command command) throws Exception;
    }

    /** Another server on the same database. */
    private void withServer(boolean shared, String name, ServerCheck check) throws Exception {
        WhitelistModule module = new WhitelistModule(
                this.test,
                this.core.getDatabases(),
                this.core.getCoreConfig().getSharedDatabase(),
                shared,
                name,
                this.core.getTaskScheduler(),
                this.core.getMessages(),
                this.core.getMenus(),
                this.core.getBedrockPlayers());
        try {
            module.start(this.test);
            check.run(module.getCommand());
        } finally {
            HandlerList.unregisterAll(this.test);
            module.stop();
        }
    }

    private void command(String words) throws Exception {
        this.test.onServer(() -> Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "whitelist " + words));
    }

    /** As in offline mode, in which the test server runs. */
    private static UUID id(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private static void operator(CoreServerTest test, boolean on) throws Exception {
        test.onServer(() -> {
            Bukkit.getOfflinePlayer(id(ADMIN)).setOp(on);
            return true;
        });
    }

    private static boolean isAllowed(String name) {
        return login(id(name), name).getLoginResult() == Result.ALLOWED;
    }

    /** Not on the server: like a login. */
    private static AsyncPlayerPreLoginEvent login(UUID id, String name) {
        PlayerProfile profile = Bukkit.createProfileExact(id, name);
        InetAddress address = InetAddress.getLoopbackAddress();
        AsyncPlayerPreLoginEvent event = new AsyncPlayerPreLoginEvent(name, address, address, id, false, profile);
        event.callEvent();
        return event;
    }

    private void whitelistOfMinecraft(String name, boolean on) throws Exception {
        this.test.onServer(() -> {
            Bukkit.getOfflinePlayer(id(name)).setWhitelisted(on);
            return true;
        });
    }

    private static boolean isWhitelisted(String name) {
        return Bukkit.getOfflinePlayer(id(name)).isWhitelisted();
    }

    private long imports(String server) throws Exception {
        return count("SELECT COUNT(*) FROM whitelist_imports WHERE listName = '" + SHARED + "' AND server = '" + server
                + "'");
    }

    private boolean isListed(String list, String name) throws Exception {
        return count("SELECT COUNT(*) FROM whitelist_entries WHERE active = TRUE AND listName = '" + list
                        + "' AND playerUuid = '" + id(name) + "'")
                == 1;
    }

    private long count(String sql) throws Exception {
        List<Object> rows = CoreServerTest.await(this.database.supplyAsync(
                "count", session -> session.createNativeQuery(sql, Object.class).getResultList()));
        return ((Number) rows.getFirst()).longValue();
    }

    private void sql(String statement) throws Exception {
        CoreServerTest.await(this.database.supplyAsync(
                "write like a website",
                session -> session.createNativeMutationQuery(statement).executeUpdate()));
    }
    // endregion
}
