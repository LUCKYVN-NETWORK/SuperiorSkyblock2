package com.bgsoftware.superiorskyblock.commands.player;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.commands.ISuperiorCommand;
import com.bgsoftware.superiorskyblock.core.menu.impl.internal.PlayerIslandsMenu;
import org.bukkit.command.CommandSender;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class CmdIslands implements ISuperiorCommand {

    @Override
    public List<String> getAliases() {
        return Arrays.asList("islands", "profiles", "profile", "myislands", "dao");
    }

    @Override
    public String getPermission() {
        return "superior.island.teleport";
    }

    @Override
    public String getUsage(java.util.Locale locale) {
        return "islands";
    }

    @Override
    public String getDescription(java.util.Locale locale) {
        return "Mở danh sách các đảo bạn sở hữu và tham gia.";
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
        if (args.length == 2 && ("manage".equalsIgnoreCase(args[1]) || "switch".equalsIgnoreCase(args[1]))) {
            PlayerIslandsMenu.openForAction(superiorPlayer, "menu", new String[]{"menu"}, "&8Đổi đảo đang quản lý");
            return;
        }
        PlayerIslandsMenu.open(superiorPlayer);
    }

    @Override
    public List<String> tabComplete(SuperiorSkyblockPlugin plugin, CommandSender sender, String[] args) {
        return Collections.emptyList();
    }

}
