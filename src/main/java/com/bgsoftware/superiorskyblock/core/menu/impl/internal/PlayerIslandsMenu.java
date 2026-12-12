package com.bgsoftware.superiorskyblock.core.menu.impl.internal;

import com.bgsoftware.superiorskyblock.SuperiorSkyblockPlugin;
import com.bgsoftware.superiorskyblock.api.events.IslandUncoopPlayerEvent;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.persistence.PersistentDataType;
import com.bgsoftware.superiorskyblock.api.player.algorithm.PlayerTeleportAlgorithm;
import com.bgsoftware.superiorskyblock.api.service.placeholders.PlaceholdersService;
import com.bgsoftware.superiorskyblock.api.world.Dimension;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.commands.CommandsManagerImpl;
import com.bgsoftware.superiorskyblock.core.Materials;
import com.bgsoftware.superiorskyblock.core.SelectedIslandContext;
import com.bgsoftware.superiorskyblock.core.events.plugin.PluginEventsFactory;
import com.bgsoftware.superiorskyblock.core.formatting.Formatters;
import com.bgsoftware.superiorskyblock.core.itemstack.ItemBuilder;
import com.bgsoftware.superiorskyblock.core.menu.view.MenuViewWrapper;
import com.bgsoftware.superiorskyblock.core.messages.Message;
import com.bgsoftware.superiorskyblock.island.IslandUtils;
import com.bgsoftware.superiorskyblock.island.privilege.IslandPrivileges;
import com.bgsoftware.superiorskyblock.world.EntityTeleports;
import org.bukkit.Bukkit;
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
 * Self-contained multi-island management & selector GUI (own island + persistent co-op islands).
 */
public class PlayerIslandsMenu implements InventoryHolder {

    private static final String PINNED_ISLAND_KEY = "skygoat_pinned_island";
    private static final int INVENTORY_SIZE = 27;
    private static final int[] BORDER_SLOTS = new int[]{
            0, 1, 2, 3, 4, 5, 6, 7, 8,
            9, 17,
            18, 19, 20, 21, 22, 23, 24, 25, 26
    };
    private static final int[] ISLAND_SLOTS = new int[]{10, 11, 12, 13, 14, 15, 16};
    private static final int PREV_SLOT = 18;
    private static final int CLOSE_SLOT = 22;
    private static final int NEXT_SLOT = 26;

    private static final SuperiorSkyblockPlugin plugin = SuperiorSkyblockPlugin.getPlugin();

    public enum Mode {
        TELEPORT,
        SELECT_ACTION
    }

    private final SuperiorPlayer viewer;
    private final Mode mode;
    private final String pendingAction;
    private final String[] pendingArgs;
    private final Inventory inventory;
    private final Map<Integer, SlotAction> slotActions = new HashMap<>();
    private int page;
    private int totalPages = 1;

    private static final class SlotAction {
        final Island island;
        final boolean isOwnIsland;
        final boolean isCreateButton;
        final boolean isPinned;

        SlotAction(Island island, boolean isOwnIsland, boolean isCreateButton, boolean isPinned) {
            this.island = island;
            this.isOwnIsland = isOwnIsland;
            this.isCreateButton = isCreateButton;
            this.isPinned = isPinned;
        }
    }

    public PlayerIslandsMenu(SuperiorPlayer viewer) {
        this(viewer, 0, Mode.TELEPORT, null, null, "&8Quản lý & Chọn đảo");
    }

    public PlayerIslandsMenu(SuperiorPlayer viewer, int page) {
        this(viewer, page, Mode.TELEPORT, null, null, "&8Quản lý & Chọn đảo");
    }

    public PlayerIslandsMenu(SuperiorPlayer viewer, int page, Mode mode, String pendingAction, String[] pendingArgs, String title) {
        this.viewer = viewer;
        this.page = Math.max(0, page);
        this.mode = mode == null ? Mode.TELEPORT : mode;
        this.pendingAction = pendingAction;
        this.pendingArgs = pendingArgs == null ? null : Arrays.copyOf(pendingArgs, pendingArgs.length);
        this.inventory = plugin.getProviders().getUIProvider().createInventory(
                this, INVENTORY_SIZE, color(title == null ? "&8Quản lý & Chọn đảo" : title));
        populate();
    }

    public static void open(SuperiorPlayer superiorPlayer) {
        open(superiorPlayer, 0);
    }

    public static void open(SuperiorPlayer superiorPlayer, int page) {
        if (superiorPlayer == null)
            return;
        superiorPlayer.runIfOnline(player -> {
            PlayerIslandsMenu menu = new PlayerIslandsMenu(superiorPlayer, page);
            player.openInventory(menu.getInventory());
        });
    }

    public static void openForAction(SuperiorPlayer superiorPlayer, String action, String[] rawArgs, String title) {
        if (superiorPlayer == null)
            return;
        superiorPlayer.runIfOnline(player -> {
            PlayerIslandsMenu menu = new PlayerIslandsMenu(superiorPlayer, 0, Mode.SELECT_ACTION, action, rawArgs, title);
            player.openInventory(menu.getInventory());
        });
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    private String getPinnedIslandId() {
        try {
            if (viewer.isPersistentDataContainerEmpty())
                return null;
            return viewer.getPersistentDataContainer().get(PINNED_ISLAND_KEY, PersistentDataType.STRING);
        } catch (Exception ignored) {
            return null;
        }
    }

    private void togglePin(Player player, Island island) {
        String id = island.getUniqueId().toString();
        String current = getPinnedIslandId();
        if (id.equals(current)) {
            viewer.getPersistentDataContainer().remove(PINNED_ISLAND_KEY);
            player.sendMessage(color("&eĐã bỏ ghim đảo &f" + formatIslandTitle(island) + "&e."));
        } else {
            viewer.getPersistentDataContainer().put(PINNED_ISLAND_KEY, PersistentDataType.STRING, id);
            player.sendMessage(color("&aĐã ghim đảo &e" + formatIslandTitle(island) + " &alên vị trí ưu tiên."));
        }
        populate();
    }

    private void populate() {
        inventory.clear();
        slotActions.clear();

        ItemStack borderGlass = new ItemBuilder(resolveBorderGlass())
                .withName(" ")
                .build();
        for (int borderSlot : BORDER_SLOTS) {
            inventory.setItem(borderSlot, borderGlass);
        }

        String pinnedId = getPinnedIslandId();
        List<SlotAction> entries = new ArrayList<>();
        Island ownIsland = viewer.getIsland();
        if (ownIsland != null) {
            boolean pinned = ownIsland.getUniqueId().toString().equals(pinnedId);
            entries.add(new SlotAction(ownIsland, true, false, pinned));
        } else {
            entries.add(new SlotAction(null, false, true, false));
        }

        List<Island> coopIslands = viewer.getCoopIslands();
        for (Island coopIsland : coopIslands) {
            if (coopIsland != null && !coopIsland.equals(ownIsland)) {
                boolean pinned = coopIsland.getUniqueId().toString().equals(pinnedId);
                entries.add(new SlotAction(coopIsland, false, false, pinned));
            }
        }

        // Put pinned island first so it is always the quickest click
        entries.sort((a, b) -> {
            if (a.isPinned != b.isPinned)
                return a.isPinned ? -1 : 1;
            if (a.isOwnIsland != b.isOwnIsland)
                return a.isOwnIsland ? -1 : 1;
            return 0;
        });

        totalPages = Math.max(1, (entries.size() + ISLAND_SLOTS.length - 1) / ISLAND_SLOTS.length);
        this.page = Math.max(0, Math.min(this.page, totalPages - 1));
        int start = this.page * ISLAND_SLOTS.length;
        int end = Math.min(entries.size(), start + ISLAND_SLOTS.length);

        for (int i = start; i < end; i++) {
            int slot = ISLAND_SLOTS[i - start];
            SlotAction action = entries.get(i);
            slotActions.put(slot, action);
            inventory.setItem(slot, buildEntryIcon(action));
        }

        if (this.page > 0) {
            ItemStack prevItem = new ItemBuilder(Material.ARROW)
                    .withName(color("&e&l◀ Trang trước"))
                    .withLore(Collections.singletonList(color("&7Chuyển về trang " + this.page + "/" + totalPages)))
                    .build();
            inventory.setItem(PREV_SLOT, prevItem);
        }

        ItemStack closeItem = new ItemBuilder(Material.BARRIER)
                .withName(color("&c&lĐóng"))
                .withLore(Collections.singletonList(color("&7Nhấn để đóng menu.")))
                .build();
        inventory.setItem(CLOSE_SLOT, closeItem);

        if (this.page + 1 < totalPages) {
            ItemStack nextItem = new ItemBuilder(Material.ARROW)
                    .withName(color("&e&lTrang sau ▶"))
                    .withLore(Collections.singletonList(color("&7Chuyển sang trang " + (this.page + 2) + "/" + totalPages)))
                    .build();
            inventory.setItem(NEXT_SLOT, nextItem);
        }
    }

    private ItemStack buildEntryIcon(SlotAction action) {
        if (action.isCreateButton) {
            return new ItemBuilder(Material.EMERALD)
                    .withName(color("&a&lTạo đảo riêng"))
                    .withLore(Arrays.asList(
                            color("&7◆ &eTrạng thái: &fChưa có đảo riêng"),
                            color("&7◆ &7Bạn có thể tạo đảo riêng làm Chủ đảo"),
                            color("&7  mà vẫn giữ nguyên các đảo Co-op hiện có."),
                            color(""),
                            color("&a➜ &eChuột trái: &fMở menu tạo đảo")
                    ))
                    .build();
        }

        Island island = action.island;
        SuperiorPlayer owner = island.getOwner();
        String ownerName = owner == null ? "N/A" : owner.getName();
        String islandTitle = formatIslandTitle(island);
        String levelText = resolveIslandLevel(island);

        List<SuperiorPlayer> allMembers = island.getIslandMembers(true);
        int memberCount = allMembers.size();
        int onlineMembers = 0;
        for (SuperiorPlayer m : allMembers) {
            if (m != null && m.isOnline())
                onlineMembers++;
        }

        List<SuperiorPlayer> allCoops = island.getCoopPlayers();
        int coopCount = allCoops.size();
        int onlineCoops = 0;
        for (SuperiorPlayer c : allCoops) {
            if (c != null && c.isOnline())
                onlineCoops++;
        }

        String roleDisplay;
        if (action.isOwnIsland) {
            if (owner != null && owner.equals(viewer)) {
                roleDisplay = "&6Owner &7(Chủ đảo)";
            } else if (viewer.getPlayerRole() != null) {
                roleDisplay = "&b" + viewer.getPlayerRole().getDisplayName();
            } else {
                roleDisplay = "&bThành viên";
            }
        } else {
            roleDisplay = "&aCo-op &7(Cộng tác viên)";
        }

        String status = island.isLocked() ? "&cĐang khóa" : "&aĐang mở";
        String createdAgo = formatCreatedAgo(island.getCreationTime());
        String pinSuffix = action.isPinned ? " &6★" : "";

        List<String> lore = new ArrayList<>();
        lore.add(color("&7◆ &eVai trò của bạn: " + roleDisplay));
        lore.add(color("&7◆ &eChủ đảo: &f" + ownerName));
        lore.add(color("&7◆ &eThành viên: &f" + memberCount + " &7(&a" + onlineMembers + " online&7)"));
        if (coopCount > 0) {
            lore.add(color("&7◆ &eCộng tác viên: &f" + coopCount + " &7(&a" + onlineCoops + " online&7)"));
        }
        lore.add(color("&7◆ &eTạo cách đây: &f" + createdAgo));
        lore.add(color("&7◆ &eTrạng thái: " + status));
        lore.add("");
        if (this.mode == Mode.SELECT_ACTION) {
            String leftLabel = "menu".equalsIgnoreCase(this.pendingAction)
                    ? "Mở quản lý đảo này"
                    : "Chọn đảo này để mở";
            lore.add(color("&a➜ &eChuột trái: &f" + leftLabel));
            lore.add(color("&7➜ &eChuột phải: &fDịch chuyển nhanh"));
        } else {
            lore.add(color("&a➜ &eChuột trái: &fDịch chuyển"));
            lore.add(color("&7➜ &eChuột phải: &fQuản lý"));
        }
        lore.add(color("&7➜ &eShift + Chuột trái: &f" + (action.isPinned ? "Bỏ ghim" : "Ghim")));
        if (!action.isOwnIsland) {
            lore.add(color("&c➜ &eShift + Chuột phải: &fRời đảo Co-op"));
        }

        Material iconMat = resolveGrassMaterial();
        ItemBuilder builder = new ItemBuilder(iconMat)
                .withName(color("&7[Lvl. " + levelText + "] &e" + islandTitle + pinSuffix))
                .withLore(lore);
        if (action.isPinned) {
            builder.makeItemGlow();
        }
        return builder.build(viewer);
    }

    private String resolveIslandLevel(Island island) {
        try {
            PlaceholdersService placeholders = plugin.getServices().getService(PlaceholdersService.class);
            if (placeholders != null) {
                String token = "%skygoat_island_level_id_" + island.getUniqueId() + "%";
                String parsed = placeholders.parsePlaceholders(viewer.asOfflinePlayer(), token);
                if (parsed != null && !parsed.equals(token) && !parsed.isEmpty()) {
                    return parsed;
                }
            }
        } catch (Exception ignored) {
        }
        return Formatters.NUMBER_FORMATTER.format(island.getIslandLevel());
    }

    private static ItemStack resolveBorderGlass() {
        Material grayPane = Material.matchMaterial("GRAY_STAINED_GLASS_PANE");
        if (grayPane != null)
            return new ItemStack(grayPane);
        return Materials.BLACK_STAINED_GLASS_PANE.toBukkitItem();
    }

    private static Material resolveGrassMaterial() {
        Material grassBlock = Material.matchMaterial("GRASS_BLOCK");
        if (grassBlock != null)
            return grassBlock;
        Material legacyGrass = Material.matchMaterial("GRASS");
        return legacyGrass != null ? legacyGrass : Material.STONE;
    }

    private static String formatIslandTitle(Island island) {
        if (island.getName() != null && !island.getName().isEmpty()) {
            String stripped = Formatters.STRIP_COLOR_FORMATTER.format(island.getName());
            if (!stripped.isEmpty())
                return stripped;
        }
        SuperiorPlayer owner = island.getOwner();
        return owner == null ? "Đảo" : "Đảo của " + owner.getName();
    }

    private static String formatCreatedAgo(long creationEpochSeconds) {
        if (creationEpochSeconds <= 0L)
            return "Không rõ";
        long nowSec = System.currentTimeMillis() / 1000L;
        long diff = Math.max(0L, nowSec - creationEpochSeconds);
        if (diff < 60L)
            return "Vừa tạo";
        if (diff < 3600L)
            return (diff / 60L) + " phút trước";
        if (diff < 86400L)
            return (diff / 3600L) + " giờ trước";
        return (diff / 86400L) + " ngày trước";
    }

    public void onClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player))
            return;

        Player player = (Player) event.getWhoClicked();
        int slot = event.getRawSlot();

        if (slot == PREV_SLOT && page > 0) {
            page--;
            populate();
            return;
        }

        if (slot == NEXT_SLOT && page + 1 < totalPages) {
            page++;
            populate();
            return;
        }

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

        ClickType click = event.getClick();

        // Shift + Left Click -> Pin / Unpin island
        if (click == ClickType.SHIFT_LEFT) {
            togglePin(player, targetIsland);
            return;
        }

        // Shift + Right Click -> Leave Co-op island
        if (!action.isOwnIsland && click == ClickType.SHIFT_RIGHT) {
            handleLeaveCoop(player, targetIsland);
            return;
        }

        // Re-verify access before teleporting or managing
        if (!targetIsland.isMember(viewer) && !targetIsland.isCoop(viewer)) {
            player.sendMessage(color("&cBạn không còn quyền truy cập đảo này."));
            populate();
            return;
        }

        if (this.mode == Mode.SELECT_ACTION) {
            // Right Click in SELECT_ACTION mode -> Quick Teleport
            if (click == ClickType.RIGHT) {
                teleportToSelectedIsland(player, targetIsland);
                return;
            }
            // Left Click in SELECT_ACTION mode -> Select island and execute requested action/menu
            SelectedIslandContext.setSelectedIsland(plugin, viewer, targetIsland);
            player.closeInventory();
            if ("menu".equalsIgnoreCase(this.pendingAction) || this.pendingArgs == null || this.pendingArgs.length == 0) {
                SelectedIslandContext.openDeluxeIslandMenu(plugin, player);
            } else {
                final String[] argsToRun = Arrays.copyOf(this.pendingArgs, this.pendingArgs.length);
                Bukkit.getScheduler().runTask(plugin, () -> {
                    if (player.isOnline() && plugin.getCommands() instanceof CommandsManagerImpl) {
                        ((CommandsManagerImpl) plugin.getCommands()).executeSelectedSubCommand(player, argsToRun);
                    }
                });
            }
            return;
        }

        // Right Click in TELEPORT mode -> Select island and open unified DeluxeMenus island menu
        if (click == ClickType.RIGHT) {
            SelectedIslandContext.setSelectedIsland(plugin, viewer, targetIsland);
            player.closeInventory();
            SelectedIslandContext.openDeluxeIslandMenu(plugin, player);
            return;
        }

        // Left Click in TELEPORT mode -> Teleport to island home
        teleportToSelectedIsland(player, targetIsland);
    }

    private void teleportToSelectedIsland(Player player, Island targetIsland) {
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
