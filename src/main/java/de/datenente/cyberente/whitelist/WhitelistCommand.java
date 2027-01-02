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

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import de.datenente.cyberente.commands.brigadier.Nodes;
import de.datenente.cyberente.commands.brigadier.TreeCommand;
import de.datenente.cyberente.messages.Messages;
import de.datenente.cyberente.network.Person;
import de.datenente.cyberente.platform.BedrockPlayers;
import de.datenente.cyberente.scheduler.TaskScheduler;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /whitelist} instead of the one of Minecraft, with the same words. While the feature is off it is not there, and
 * {@code /whitelist} is the one of Minecraft.
 */
final class WhitelistCommand extends Command implements TreeCommand {

    static final String PERMISSION = "cyberente.whitelist";

    private static final String NAME = "whitelist";
    private static final String ADD = "add";
    private static final String REMOVE = "remove";
    private static final String LIST = "list";
    private static final String ON = "on";
    private static final String OFF = "off";
    private static final String RELOAD = "reload";

    private final Whitelist whitelist;
    private final PlayerSearch search;
    private final WhitelistView view;
    private final WhitelistMenu menu;
    private final Predicate<UUID> operators;
    private final BedrockPlayers bedrockPlayers;
    private final TaskScheduler scheduler;
    private final Messages messages;

    WhitelistCommand(
            Whitelist whitelist,
            PlayerSearch search,
            WhitelistView view,
            WhitelistMenu menu,
            Predicate<UUID> operators,
            BedrockPlayers bedrockPlayers,
            TaskScheduler scheduler,
            Messages messages) {
        super(NAME, messages.raw("command.whitelist.description"), messages.raw("command.whitelist.usage"), List.of());
        this.setPermission(PERMISSION);
        this.whitelist = whitelist;
        this.search = search;
        this.view = view;
        this.menu = menu;
        this.operators = operators;
        this.bedrockPlayers = bedrockPlayers;
        this.scheduler = scheduler;
        this.messages = messages;
    }

    @Override
    public boolean execute(
            @NotNull CommandSender sender, @NotNull String commandLabel, @NotNull String @NotNull [] args) {
        if (!this.testPermission(sender)) return true;
        String action = args.length == 0 ? LIST : args[0].toLowerCase(Locale.ROOT);
        // Names of Bedrock can have spaces
        String rest = args.length < 2
                ? ""
                : String.join(" ", Arrays.copyOfRange(args, 1, args.length)).trim();
        switch (action) {
            case ADD -> withName(sender, rest, this::add);
            case REMOVE -> withName(sender, rest, this::remove);
            case LIST -> list(sender);
            case ON -> switchOn(sender);
            case OFF -> switchOff(sender);
            case RELOAD -> reload(sender);
            default -> usage(sender);
        }
        return true;
    }

    private void usage(CommandSender sender) {
        this.messages.send(sender, "common.usage", this.getUsage());
    }

    // region Players
    @FunctionalInterface
    private interface NameAction {
        void run(CommandSender sender, String name);
    }

    private void withName(CommandSender sender, String name, NameAction action) {
        if (name.isEmpty()) usage(sender);
        else action.run(sender, name);
    }

    private void add(CommandSender sender, String name) {
        answer(
                sender,
                this.search.find(name),
                found -> found.ifPresentOrElse(
                        player -> add(sender, player),
                        () -> this.messages.send(
                                sender,
                                AccountSearch.isJavaName(name) ? "whitelist.unknown.java" : "whitelist.unknown.bedrock",
                                name)));
    }

    private void add(CommandSender sender, Person player) {
        String edition = this.bedrockPlayers.isBedrock(player.id()) ? "Bedrock" : "Java";
        answer(sender, this.whitelist.add(player, Editor.of(sender)), added -> {
            this.messages.send(sender, added ? "whitelist.added" : "whitelist.already", player.name(), edition);
        });
    }

    private void remove(CommandSender sender, String name) {
        answer(sender, this.whitelist.remove(name, Editor.of(sender)), removed -> {
            if (removed.isEmpty()) {
                this.messages.send(sender, "whitelist.not-listed", name);
                return;
            }
            removed.forEach(player -> tellRemoved(sender, player));
        });
    }

    private void tellRemoved(CommandSender sender, Person player) {
        boolean stays = this.operators.test(player.id());
        this.messages.send(sender, stays ? "whitelist.removed.op" : "whitelist.removed", player.name());
    }

    private void list(CommandSender sender) {
        answer(sender, this.whitelist.rows(), rows -> {
            Snapshot now = this.whitelist.last();
            // Until somebody switches our list the server decides itself
            boolean enabled = now.switched() ? now.enabled() : Bukkit.hasWhitelist();
            if (sender instanceof Player player && !rows.isEmpty()) {
                this.scheduler.runOn(
                        player, () -> this.menu.show(player, enabled, rows, this::removeInMenu, this::list), null);
            } else {
                this.view.lines(enabled, rows).forEach(sender::sendMessage);
            }
        });
    }

    private void removeInMenu(Player admin, Person player) {
        if (!this.testPermission(admin)) return;
        answer(admin, this.whitelist.remove(player, Editor.of(admin)), removed -> {
            if (removed) tellRemoved(admin, player);
            list(admin);
        });
    }
    // endregion

    // region Switch
    private void switchOn(CommandSender sender) {
        answer(
                sender,
                this.whitelist.setEnabled(true, Editor.of(sender)),
                done -> tellOn(sender, this.whitelist.last()));
    }

    private void tellOn(CommandSender sender, Snapshot now) {
        this.messages.send(sender, "whitelist.on-here", now.players().size());
        String guests = Bukkit.getOnlinePlayers().stream()
                .filter(player -> !now.lists(player.getUniqueId()) && !this.operators.test(player.getUniqueId()))
                .map(Player::getName)
                .collect(Collectors.joining(", "));
        if (!guests.isEmpty()) this.messages.send(sender, "whitelist.on.guests", guests);
    }

    private void switchOff(CommandSender sender) {
        answer(sender, this.whitelist.setEnabled(false, Editor.of(sender)), done -> {
            this.messages.send(sender, "whitelist.off-here");
        });
    }

    private void reload(CommandSender sender) {
        answer(sender, this.whitelist.reload(), now -> {
            this.messages.send(sender, "whitelist.reloaded", now.players().size());
        });
    }
    // endregion

    private <T> void answer(CommandSender sender, CompletableFuture<T> result, Consumer<T> then) {
        result.whenComplete((value, error) -> {
            if (error == null) then.accept(value);
            else this.messages.send(sender, "common.database-unavailable");
        });
    }

    @Override
    public void arguments(LiteralArgumentBuilder<CommandSourceStack> root, Nodes nodes) {
        root.then(nodes.literal(ADD).then(nodes.text("spieler", (sender, words) -> notListed())));
        root.then(nodes.literal(REMOVE).then(nodes.text("spieler", (sender, words) -> listed())));
        for (String word : List.of(LIST, ON, OFF, RELOAD)) root.then(nodes.literal(word));
    }

    private List<String> listed() {
        return this.whitelist.last().players().stream().map(Person::name).toList();
    }

    private List<String> notListed() {
        List<String> listed = listed();
        return Bukkit.getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(name -> !listed.contains(name))
                .toList();
    }
}
