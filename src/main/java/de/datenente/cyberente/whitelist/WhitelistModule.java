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

import de.datenente.cyberente.hibernate.Databases;
import de.datenente.cyberente.hibernate.PluginDatabase;
import de.datenente.cyberente.menu.Menus;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.plugin.Plugin;

/** Who may join, from the shared database; off unless {@code whitelist} is set in {@code config.json}. */
public final class WhitelistModule {

    private static final String FLOODGATE = "floodgate";

    /** What a server is called until the admin names it. */
    private static final String NO_NAME = "server";

    private final TaskScheduler scheduler;
    private final Whitelist whitelist;
    private final WhitelistGate gate;
    private final WhitelistCommand command;

    /**
     * @param sharedDatabase see {@link Databases#openShared}
     * @param shared one list for all servers, else this server has its own
     * @param server name of this server
     */
    public WhitelistModule(
            Plugin plugin,
            Databases databases,
            String sharedDatabase,
            boolean shared,
            String server,
            TaskScheduler scheduler,
            Messages messages,
            Menus menus,
            BedrockPlayers bedrockPlayers) {
        Logger logger = plugin.getLogger();
        if (server.equals(NO_NAME)) {
            logger.warning("Give each server its own network.server in CyberEnte-Core/config.json: by that name the"
                    + " whitelist knows whose list of Minecraft it already has.");
        }
        this.scheduler = scheduler;
        PluginDatabase database = databases.openShared(
                sharedDatabase,
                plugin,
                SQLWhitelist.class,
                SQLWhitelistSwitch.class,
                SQLWhitelistEntry.class,
                SQLWhitelistImport.class);
        this.whitelist = new Whitelist(
                logger,
                database,
                new WhitelistTables(shared, server),
                WhitelistModule::minecraftPlayers,
                new ServerWhitelist(logger, scheduler).andThen(new WhitelistWatch(scheduler, messages)));
        this.gate = new WhitelistGate(
                logger, this.whitelist, WhitelistModule::isOperator, messages, WhitelistGate.MAX_WAIT);
        WhitelistView view = new WhitelistView(shared, messages);
        this.command = new WhitelistCommand(
                this.whitelist,
                new AccountSearch(logger, scheduler, bedrock(logger), databases.getPlayerDatabase()),
                view,
                new WhitelistMenu(menus, view, messages),
                WhitelistModule::isOperator,
                bedrockPlayers,
                scheduler,
                messages);
    }

    public void start(Plugin plugin) {
        Bukkit.getPluginManager().registerEvents(this.gate, plugin);
        this.whitelist.start(this.scheduler);
    }

    /** {@code /whitelist}, instead of the one of Minecraft. */
    public Command getCommand() {
        return this.command;
    }

    public void stop() {
        this.whitelist.stop();
    }

    /**
     * The core stops, but the server runs on, for example after an error at the start: nobody asks the database any more. So
     * that no stranger gets in, the whitelist of the server is switched on; it has the players of the last time.
     */
    public static void lockServer(Logger logger) {
        Bukkit.setWhitelist(true);
        logger.severe(
                "CyberEnte-Core has stopped and cannot ask the database who may join, so the whitelist of the server is on"
                        + " now. Once the core runs again it is as before; if not: /whitelist off");
    }

    /** From any thread: Paper keeps the OPs in a concurrent map. */
    private static boolean isOperator(UUID player) {
        return Bukkit.getOfflinePlayer(player).isOp();
    }

    /** From any thread, like the OPs. */
    private static Collection<Person> minecraftPlayers() {
        return Bukkit.getWhitelistedPlayers().stream()
                .map(player -> new Person(player.getUniqueId(), name(player)))
                .toList();
    }

    private static String name(OfflinePlayer player) {
        String name = player.getName();
        return name == null || name.isEmpty() ? "?" : name;
    }

    /** Floodgate is loaded before the core, if it is there. */
    private static PlayerSearch bedrock(Logger logger) {
        if (Bukkit.getPluginManager().getPlugin(FLOODGATE) != null) return new FloodgateSearch(logger);
        return name -> CompletableFuture.completedFuture(Optional.empty());
    }
}
