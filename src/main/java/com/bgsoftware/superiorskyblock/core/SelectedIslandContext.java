package com.bgsoftware.superiorskyblock.core;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.metadata.FixedMetadataValue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-session selected island context for SkyGoat multi-island management.
 * Keeps SuperiorSkyblock2 commands, placeholders, DeluxeMenus and SkyGoatCore aligned
 * on the same island when a player belongs to both an own island and co-op island(s).
 */
public final class SelectedIslandContext {

    public static final String METADATA_KEY = "skygoat_selected_island";

    private static final ConcurrentHashMap<UUID, UUID> SELECTED = new ConcurrentHashMap<UUID, UUID>();

    private SelectedIslandContext() {
    }

    public static void setSelectedIsland(SuperiorSkyblockPlugin plugin, SuperiorPlayer player, Island island) {
        if (player == null)
            return;

        if (island == null) {
            clear(plugin, player);
            return;
        }

        SELECTED.put(player.getUniqueId(), island.getUniqueId());
        player.runIfOnline(bukkitPlayer ->
                bukkitPlayer.setMetadata(METADATA_KEY, new FixedMetadataValue(plugin, island.getUniqueId().toString())));
    }

    public static void clear(SuperiorSkyblockPlugin plugin, SuperiorPlayer player) {
        if (player == null)
            return;

        SELECTED.remove(player.getUniqueId());
        player.runIfOnline(bukkitPlayer -> bukkitPlayer.removeMetadata(METADATA_KEY, plugin));
    }

    public static void clear(UUID uuid) {
        if (uuid != null)
            SELECTED.remove(uuid);
    }

    public static Island getSelectedIsland(SuperiorSkyblockPlugin plugin, SuperiorPlayer player) {
        if (player == null)
            return null;

        UUID islandId = SELECTED.get(player.getUniqueId());
        if (islandId != null) {
            Island selected = plugin.getGrid().getIslandByUUID(islandId);
            if (selected != null && !selected.isSpawn() && (selected.isMember(player) || selected.isCoop(player))) {
                return selected;
            }
            clear(plugin, player);
        }

        Island own = player.getIsland();
        if (own != null)
            return own;

        List<Island> coops = player.getCoopIslands();
        if (coops != null && !coops.isEmpty()) {
            return coops.get(0);
        }

        return null;
    }

    public static int getTotalIslandsCount(SuperiorPlayer player) {
        if (player == null)
            return 0;

        int own = player.getIsland() != null ? 1 : 0;
        List<Island> coops = player.getCoopIslands();
        return own + (coops == null ? 0 : coops.size());
    }

    public static boolean isCoopOnly(Island island, SuperiorPlayer player) {
        return island != null && player != null && island.isCoop(player) && !island.isMember(player);
    }

    public static void openDeluxeIslandMenu(SuperiorSkyblockPlugin plugin, Player player) {
        if (player == null || !player.isOnline())
            return;

        if (Bukkit.getPluginManager().isPluginEnabled("DeluxeMenus")) {
            Bukkit.getScheduler().runTask(plugin, () -> {
                if (player.isOnline()) {
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), "dm open ismenu " + player.getName());
                }
            });
            return;
        }

        SuperiorPlayer sp = plugin.getPlayers().getSuperiorPlayer(player);
        Island selected = getSelectedIsland(plugin, sp);
        if (selected != null) {
            plugin.getMenus().openControlPanel(sp, null, selected);
        }
    }

}
