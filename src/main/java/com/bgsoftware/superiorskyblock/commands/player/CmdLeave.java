package com.bgsoftware.superiorskyblock.commands.player;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.events.IslandUncoopPlayerEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.commands.CommandTabCompletes;
import com.bgsoftware.superiorskyblock.commands.ISuperiorCommand;
import com.bgsoftware.superiorskyblock.core.events.plugin.PluginEventsFactory;
import com.bgsoftware.superiorskyblock.core.formatting.Formatters;
import com.bgsoftware.superiorskyblock.core.menu.view.MenuViewWrapper;
import com.bgsoftware.superiorskyblock.core.messages.Message;
import com.bgsoftware.superiorskyblock.island.IslandUtils;
import org.bukkit.command.CommandSender;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class CmdLeave implements ISuperiorCommand {

    @Override
    public List<String> getAliases() {
        return Collections.singletonList("leave");
    }

    @Override
    public String getPermission() {
        return "superior.island.leave";
    }

    @Override
    public String getUsage(java.util.Locale locale) {
        return "leave [" +
                Message.COMMAND_ARGUMENT_PLAYER_NAME.getMessage(locale) + "/" +
                Message.COMMAND_ARGUMENT_ISLAND_NAME.getMessage(locale) + "]";
    }

    @Override
    public String getDescription(java.util.Locale locale) {
        return Message.COMMAND_DESCRIPTION_LEAVE.getMessage(locale);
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

        if (args.length == 2) {
            Island coopIsland = findCoopIsland(superiorPlayer, args[1]);
            if (coopIsland == null) {
                Message.CUSTOM.send(superiorPlayer, "&cKhông tìm thấy đảo Co-op nào có tên/chủ đảo '&e" + args[1] + "&c'.", true);
                return;
            }
            leaveCoopIsland(superiorPlayer, coopIsland);
            return;
        }

        Island island = superiorPlayer.getIsland();
        if (island == null) {
            List<Island> coopIslands = superiorPlayer.getCoopIslands();
            if (coopIslands.size() == 1) {
                leaveCoopIsland(superiorPlayer, coopIslands.get(0));
            } else if (coopIslands.size() > 1) {
                Message.CUSTOM.send(superiorPlayer, "&eBạn đang tham gia nhiều đảo Co-op. Dùng &f/is leave <tên_chủ_đảo> &ehoặc &f/is islands&e.", true);
            } else {
                Message.INVALID_ISLAND.send(superiorPlayer);
            }
            return;
        }

        if (superiorPlayer.getPlayerRole().getNextRole() == null) {
            Message.LEAVE_ISLAND_AS_LEADER.send(superiorPlayer);
            if (!superiorPlayer.getCoopIslands().isEmpty()) {
                Message.CUSTOM.send(superiorPlayer, "&7Để rời đảo Co-op mà không ảnh hưởng đảo riêng, dùng &e/is leave <tên_chủ_đảo> &7hoặc &e/is islands&7.", true);
            }
            return;
        }

        if (plugin.getSettings().isLeaveConfirm()) {
            plugin.getMenus().openConfirmLeave(superiorPlayer, MenuViewWrapper.fromView(superiorPlayer.getOpenedView()));
        } else {
            IslandUtils.handleLeaveIsland(superiorPlayer, island);
        }
    }

    private static void leaveCoopIsland(SuperiorPlayer superiorPlayer, Island coopIsland) {
        if (!PluginEventsFactory.callIslandUncoopPlayerEvent(coopIsland, superiorPlayer, superiorPlayer,
                IslandUncoopPlayerEvent.UncoopReason.PLAYER)) {
            return;
        }

        coopIsland.removeCoop(superiorPlayer);

        IslandUtils.sendMessage(coopIsland, Message.UNCOOP_LEFT_ANNOUNCEMENT,
                Collections.emptyList(), superiorPlayer.getName());

        if (coopIsland.getName().isEmpty()) {
            SuperiorPlayer owner = coopIsland.getOwner();
            Message.LEFT_ISLAND_COOP.send(superiorPlayer, owner == null ? "N/A" : owner.getName());
        } else {
            Message.LEFT_ISLAND_COOP_NAME.send(superiorPlayer, coopIsland.getName());
        }
    }

    private static Island findCoopIsland(SuperiorPlayer superiorPlayer, String query) {
        for (Island coopIsland : superiorPlayer.getCoopIslands()) {
            if (coopIsland == null)
                continue;
            SuperiorPlayer owner = coopIsland.getOwner();
            if (owner != null && owner.getName() != null && owner.getName().equalsIgnoreCase(query)) {
                return coopIsland;
            }
            if (coopIsland.getName() != null && !coopIsland.getName().isEmpty()) {
                String stripped = Formatters.STRIP_COLOR_FORMATTER.format(coopIsland.getName());
                if (stripped.equalsIgnoreCase(query)) {
                    return coopIsland;
                }
            }
        }
        return null;
    }

    @Override
    public List<String> tabComplete(SuperiorSkyblockPlugin plugin, CommandSender sender, String[] args) {
        if (args.length != 2)
            return Collections.emptyList();

        SuperiorPlayer superiorPlayer = plugin.getPlayers().getSuperiorPlayer(sender);
        Set<String> suggestions = new LinkedHashSet<>();
        for (Island coopIsland : superiorPlayer.getCoopIslands()) {
            if (coopIsland == null)
                continue;
            SuperiorPlayer owner = coopIsland.getOwner();
            if (owner != null && owner.getName() != null && !owner.getName().isEmpty()) {
                suggestions.add(owner.getName());
            }
            if (coopIsland.getName() != null && !coopIsland.getName().isEmpty()) {
                String stripped = Formatters.STRIP_COLOR_FORMATTER.format(coopIsland.getName());
                if (!stripped.isEmpty()) {
                    suggestions.add(stripped);
                }
            }
        }
        return CommandTabCompletes.getCustomComplete(args[1], new ArrayList<>(suggestions));
    }

}
