package com.bgsoftware.superiorskyblock.commands.player;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.player.algorithm.PlayerTeleportAlgorithm;
import com.bgsoftware.superiorskyblock.api.world.Dimension;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.commands.CommandTabCompletes;
import com.bgsoftware.superiorskyblock.commands.ISuperiorCommand;
import com.bgsoftware.superiorskyblock.core.events.plugin.PluginEventsFactory;
import com.bgsoftware.superiorskyblock.core.formatting.Formatters;
import com.bgsoftware.superiorskyblock.core.menu.impl.internal.PlayerIslandsMenu;
import com.bgsoftware.superiorskyblock.core.messages.Message;
import com.bgsoftware.superiorskyblock.island.privilege.IslandPrivileges;
import com.bgsoftware.superiorskyblock.world.EntityTeleports;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class CmdTeleport implements ISuperiorCommand {

    @Override
    public List<String> getAliases() {
        return Arrays.asList("teleport", "tp", "go", "home");
    }

    @Override
    public String getPermission() {
        return "superior.island.teleport";
    }

    @Override
    public String getUsage(java.util.Locale locale) {
        return "teleport [" +
                Message.COMMAND_ARGUMENT_PLAYER_NAME.getMessage(locale) + "/" +
                Message.COMMAND_ARGUMENT_ISLAND_NAME.getMessage(locale) + "]";
    }

    @Override
    public String getDescription(java.util.Locale locale) {
        return Message.COMMAND_DESCRIPTION_TELEPORT.getMessage(locale);
    }

    @Override
    public int getMinArgs() {
        return 1;
    }

    @Override
    public int getMaxArgs() {
        return 2;
    }

    @Override
    public boolean canBeExecutedByConsole() {
        return false;
    }

    @Override
    public void execute(SuperiorSkyblockPlugin plugin, CommandSender sender, String[] args) {
        SuperiorPlayer superiorPlayer = plugin.getPlayers().getSuperiorPlayer(sender);
        Island island;

        if (args.length == 2) {
            island = findAccessibleIsland(superiorPlayer, args[1]);
            if (island == null) {
                Message.CUSTOM.send(superiorPlayer, "&cKhông tìm thấy đảo nào của bạn hoặc đảo Co-op có tên/chủ đảo '&e" + args[1] + "&c'.", true);
                return;
            }
        } else {
            Island ownIsland = superiorPlayer.getIsland();
            List<Island> coopIslands = superiorPlayer.getCoopIslands();
            int totalIslands = (ownIsland != null ? 1 : 0) + coopIslands.size();

            if (totalIslands >= 2) {
                PlayerIslandsMenu.open(superiorPlayer);
                return;
            }

            if (ownIsland != null) {
                island = ownIsland;
            } else if (coopIslands.size() == 1) {
                island = coopIslands.get(0);
            } else {
                Message.INVALID_ISLAND.send(superiorPlayer);
                return;
            }
        }

        if (island.isLocked() && !island.hasPermission(superiorPlayer, IslandPrivileges.CLOSE_BYPASS)) {
            Message.NO_CLOSE_BYPASS.send(superiorPlayer);
            return;
        }

        Dimension dimension = plugin.getSettings().getWorlds().getDefaultWorldDimension();

        if (!PluginEventsFactory.callIslandHomeTeleportEvent(island, superiorPlayer, dimension))
            return;

        Island targetIsland = island;
        EntityTeleports.warmupTeleport(superiorPlayer, plugin.getSettings().getHomeWarmup(),
                unused -> teleportToIsland(superiorPlayer, targetIsland));
    }

    @Override
    public List<String> tabComplete(SuperiorSkyblockPlugin plugin, CommandSender sender, String[] args) {
        if (args.length != 2)
            return Collections.emptyList();

        SuperiorPlayer superiorPlayer = plugin.getPlayers().getSuperiorPlayer(sender);
        Set<String> suggestions = new LinkedHashSet<>();

        Island ownIsland = superiorPlayer.getIsland();
        if (ownIsland != null) {
            addIslandSuggestions(ownIsland, suggestions);
        }
        for (Island coopIsland : superiorPlayer.getCoopIslands()) {
            if (coopIsland != null) {
                addIslandSuggestions(coopIsland, suggestions);
            }
        }

        return CommandTabCompletes.getCustomComplete(args[1], new ArrayList<>(suggestions));
    }

    private static void addIslandSuggestions(Island island, Set<String> out) {
        SuperiorPlayer owner = island.getOwner();
        if (owner != null && owner.getName() != null && !owner.getName().isEmpty()) {
            out.add(owner.getName());
        }
        if (island.getName() != null && !island.getName().isEmpty()) {
            String stripped = Formatters.STRIP_COLOR_FORMATTER.format(island.getName());
            if (!stripped.isEmpty()) {
                out.add(stripped);
            }
        }
    }

    private static Island findAccessibleIsland(SuperiorPlayer superiorPlayer, String query) {
        Island ownIsland = superiorPlayer.getIsland();
        if (ownIsland != null && matchesIsland(ownIsland, query)) {
            return ownIsland;
        }
        for (Island coopIsland : superiorPlayer.getCoopIslands()) {
            if (coopIsland != null && matchesIsland(coopIsland, query)) {
                return coopIsland;
            }
        }
        return null;
    }

    private static boolean matchesIsland(Island island, String query) {
        SuperiorPlayer owner = island.getOwner();
        if (owner != null && owner.getName() != null && owner.getName().equalsIgnoreCase(query)) {
            return true;
        }
        if (island.getName() != null && !island.getName().isEmpty()) {
            String stripped = Formatters.STRIP_COLOR_FORMATTER.format(island.getName());
            if (stripped.equalsIgnoreCase(query)) {
                return true;
            }
        }
        return false;
    }

    private void teleportToIsland(SuperiorPlayer superiorPlayer, Island island) {
        superiorPlayer.setTeleportTask(null);
        superiorPlayer.teleportWithResult(island, result -> {
            if (result == PlayerTeleportAlgorithm.TeleportResult.SUCCESS)
                Message.TELEPORTED_SUCCESS.send(superiorPlayer);
            else if (result != PlayerTeleportAlgorithm.TeleportResult.CUSTOM)
                Message.TELEPORTED_FAILED.send(superiorPlayer);
        });
    }

}
