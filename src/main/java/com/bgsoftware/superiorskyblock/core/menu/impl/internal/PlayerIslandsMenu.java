package com.bgsoftware.superiorskyblock.core.menu.impl.internal;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.events.IslandUncoopPlayerEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.player.algorithm.PlayerTeleportAlgorithm;
import com.bgsoftware.superiorskyblock.api.world.Dimension;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.core.Materials;
import com.bgsoftware.superiorskyblock.core.events.plugin.PluginEventsFactory;
import com.bgsoftware.superiorskyblock.core.formatting.Formatters;
import com.bgsoftware.superiorskyblock.core.itemstack.ItemBuilder;
import com.bgsoftware.superiorskyblock.core.messages.Message;
import com.bgsoftware.superiorskyblock.island.IslandUtils;
import com.bgsoftware.superiorskyblock.island.privilege.IslandPrivileges;
import com.bgsoftware.superiorskyblock.world.EntityTeleports;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Self-contained multi-island selector GUI (own island + persistent co-op islands).
 */
public class PlayerIslandsMenu implements InventoryHolder {

    private static final int INVENTORY_SIZE = 27;
    private static final int CLOSE_SLOT = 22;
    private static final int[] SINGLE_SLOTS = new int[]{13};
    private static final int[] TWO_SLOTS = new int[]{11, 15};
    private static final int[] THREE_SLOTS = new int[]{11, 13, 15};
    private static final int[] MULTI_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16};

    private static final SuperiorSkyblockPlugin plugin = SuperiorSkyblockPlugin.getPlugin();

    private final SuperiorPlayer viewer;
    private final Inventory inventory;
    private final Map<Integer, SlotAction> slotActions = new HashMap<>();

    private static final class SlotAction {
        final Island island;
        final boolean isOwnIsland;
        final boolean isCreateButton;

        SlotAction(Island island, boolean isOwnIsland, boolean isCreateButton) {
            this.island = island;
            this.isOwnIsland = isOwnIsland;
            this.isCreateButton = isCreateButton;
        }
    }

    public PlayerIslandsMenu(SuperiorPlayer viewer) {
        this.viewer = viewer;
        this.inventory = plugin.getProviders().getUIProvider().createInventory(
                this, INVENTORY_SIZE, color("&8Danh sách đảo của bạn"));
        populate();
    }

    public static void open(SuperiorPlayer superiorPlayer) {
        if (superiorPlayer == null)
            return;
        superiorPlayer.runIfOnline(player -> {
            PlayerIslandsMenu menu = new PlayerIslandsMenu(superiorPlayer);
            player.openInventory(menu.getInventory());
        });
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    private void populate() {
        inventory.clear();
        slotActions.clear();

        ItemStack filler = new ItemBuilder(Materials.BLACK_STAINED_GLASS_PANE.toBukkitItem())
                .withName(" ")
                .build();
        for (int i = 0; i < INVENTORY_SIZE; i++) {
            inventory.setItem(i, filler);
        }

        List<SlotAction> entries = new ArrayList<>();
        Island ownIsland = viewer.getIsland();
        if (ownIsland != null) {
            entries.add(new SlotAction(ownIsland, true, false));
        } else {
            entries.add(new SlotAction(null, false, true));
        }

        List<Island> coopIslands = viewer.getCoopIslands();
        for (Island coopIsland : coopIslands) {
            if (coopIsland != null && !coopIsland.equals(ownIsland)) {
                entries.add(new SlotAction(coopIsland, false, false));
            }
        }

        int[] layout = chooseLayout(entries.size());
        int count = Math.min(entries.size(), layout.length);
        for (int i = 0; i < count; i++) {
            int slot = layout[i];
            SlotAction action = entries.get(i);
            slotActions.put(slot, action);
            inventory.setItem(slot, buildEntryIcon(action));
        }

        ItemStack closeItem = new ItemBuilder(Material.BARRIER)
                .withName(color("&c&lĐóng"))
                .withLore(Collections.singletonList(color("&7Nhấn để đóng menu.")))
                .build();
        inventory.setItem(CLOSE_SLOT, closeItem);
    }

    private static int[] chooseLayout(int size) {
        if (size <= 1) return SINGLE_SLOTS;
        if (size == 2) return TWO_SLOTS;
        if (size == 3) return THREE_SLOTS;
        return MULTI_SLOTS;
    }

    private ItemStack buildEntryIcon(SlotAction action) {
        if (action.isCreateButton) {
            return new ItemBuilder(Material.EMERALD)
                    .withName(color("&a&lTạo đảo riêng"))
                    .withLore(Arrays.asList(
                            color("&7Bạn chưa có đảo riêng với vai trò Chủ đảo."),
                            color("&7Bạn vẫn có thể tạo đảo riêng mà không"),
                            color("&7mất quyền truy cập các đảo Co-op."),
                            color(""),
                            color("&a▸ Nhấn để mở menu tạo đảo")
                    ))
                    .build();
        }

        Island island = action.island;
        SuperiorPlayer owner = island.getOwner();
        String ownerName = owner == null ? "N/A" : owner.getName();
        String islandName = island.getName().isEmpty() ? ownerName : Formatters.STRIP_COLOR_FORMATTER.format(island.getName());
        int memberCount = island.getIslandMembers(true).size();
        int teamLimit = island.getTeamLimit();
        int coopCount = island.getCoopPlayers().size();
        int coopLimit = island.getCoopLimit();

        if (action.isOwnIsland) {
            String roleName = viewer.getPlayerRole() != null ? viewer.getPlayerRole().getDisplayName() : "Owner";
            return new ItemBuilder(Materials.PLAYER_HEAD.toBukkitItem())
                    .asSkullOf(owner)
                    .withName(color("&a&lĐảo của bạn &7(Chính)"))
                    .withLore(Arrays.asList(
                            color("&7Tên đảo: &e" + islandName),
                            color("&7Chủ đảo: &f" + ownerName),
                            color("&7Vai trò: &b" + roleName),
                            color("&7Thành viên: &f" + memberCount + (teamLimit >= 0 ? "/" + teamLimit : "")),
                            color("&7Cộng tác viên: &f" + coopCount + (coopLimit >= 0 ? "/" + coopLimit : "")),
                            color(""),
                            color("&a▸ Chuột trái: &fDịch chuyển về đảo")
                    ))
                    .build(viewer);
        } else {
            String status = island.isLocked() ? "&cĐang khóa" : "&aĐang mở";
            return new ItemBuilder(Materials.PLAYER_HEAD.toBukkitItem())
                    .asSkullOf(owner)
                    .withName(color("&e&lĐảo của " + ownerName + " &7(Co-op)"))
                    .withLore(Arrays.asList(
                            color("&7Tên đảo: &e" + islandName),
                            color("&7Chủ đảo: &f" + ownerName),
                            color("&7Vai trò: &6Cộng tác viên"),
                            color("&7Thành viên: &f" + memberCount + (teamLimit >= 0 ? "/" + teamLimit : "")),
                            color("&7Trạng thái: " + status),
                            color(""),
                            color("&a▸ Chuột trái: &fDịch chuyển về đảo này"),
                            color("&c▸ Shift + Chuột phải: &fRời khỏi đảo này")
                    ))
                    .build(viewer);
        }
    }

    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player))
            return;

        Player player = (Player) event.getWhoClicked();
        int slot = event.getRawSlot();

        if (slot == CLOSE_SLOT) {
            player.closeInventory();
            return;
        }

        SlotAction action = slotActions.get(slot);
        if (action == null)
            return;

        if (action.isCreateButton) {
            player.closeInventory();
            plugin.getCommands().dispatchSubCommand(player, "create");
            return;
        }

        Island targetIsland = action.island;
        if (targetIsland == null)
            return;

        if (!action.isOwnIsland && event.getClick() == ClickType.SHIFT_RIGHT) {
            handleLeaveCoop(player, targetIsland);
            return;
        }

        // Re-verify access before teleporting
        if (!targetIsland.isMember(viewer) && !targetIsland.isCoop(viewer)) {
            player.sendMessage(color("&cBạn không còn quyền truy cập đảo này."));
            populate();
            return;
        }

        if (targetIsland.isLocked() && !targetIsland.hasPermission(viewer, IslandPrivileges.CLOSE_BYPASS)) {
            player.closeInventory();
            Message.NO_CLOSE_BYPASS.send(viewer);
            return;
        }

        Dimension dimension = plugin.getSettings().getWorlds().getDefaultWorldDimension();
        if (!PluginEventsFactory.callIslandHomeTeleportEvent(targetIsland, viewer, dimension))
            return;

        player.closeInventory();
        EntityTeleports.warmupTeleport(viewer, plugin.getSettings().getHomeWarmup(), unused -> {
            viewer.setTeleportTask(null);
            viewer.teleportWithResult(targetIsland, result -> {
                if (result == PlayerTeleportAlgorithm.TeleportResult.SUCCESS)
                    Message.TELEPORTED_SUCCESS.send(viewer);
                else if (result != PlayerTeleportAlgorithm.TeleportResult.CUSTOM)
                    Message.TELEPORTED_FAILED.send(viewer);
            });
        });
    }

    private void handleLeaveCoop(Player player, Island coopIsland) {
        if (!coopIsland.isCoop(viewer)) {
            populate();
            return;
        }

        if (!PluginEventsFactory.callIslandUncoopPlayerEvent(coopIsland, viewer, viewer,
                IslandUncoopPlayerEvent.UncoopReason.PLAYER)) {
            return;
        }

        coopIsland.removeCoop(viewer);

        IslandUtils.sendMessage(coopIsland, Message.UNCOOP_LEFT_ANNOUNCEMENT,
                Collections.emptyList(), viewer.getName());

        if (coopIsland.getName().isEmpty()) {
            SuperiorPlayer owner = coopIsland.getOwner();
            Message.LEFT_ISLAND_COOP.send(viewer, owner == null ? "N/A" : owner.getName());
        } else {
            Message.LEFT_ISLAND_COOP_NAME.send(viewer, coopIsland.getName());
        }

        populate();
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

}
