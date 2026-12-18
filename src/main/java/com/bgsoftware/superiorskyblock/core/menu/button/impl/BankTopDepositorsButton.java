package com.bgsoftware.superiorskyblock.core.menu.button.impl;

import com.bgsoftware.superiorskyblock.api.enums.BankAction;
import com.bgsoftware.superiorskyblock.api.island.Island;
import com.bgsoftware.superiorskyblock.api.island.bank.BankTransaction;
import com.bgsoftware.superiorskyblock.api.menu.button.MenuTemplateButton;
import com.bgsoftware.superiorskyblock.api.wrappers.SuperiorPlayer;
import com.bgsoftware.superiorskyblock.core.formatting.Formatters;
import com.bgsoftware.superiorskyblock.core.itemstack.ItemBuilder;
import com.bgsoftware.superiorskyblock.core.menu.button.AbstractMenuTemplateButton;
import com.bgsoftware.superiorskyblock.core.menu.button.AbstractMenuViewButton;
import com.bgsoftware.superiorskyblock.core.menu.button.MenuTemplateButtonImpl;
import com.bgsoftware.superiorskyblock.core.menu.view.impl.IslandMenuView;
import org.bukkit.inventory.ItemStack;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class BankTopDepositorsButton extends AbstractMenuViewButton<IslandMenuView> {

    private static final int TOP_SIZE = 10;

    private BankTopDepositorsButton(AbstractMenuTemplateButton<IslandMenuView> templateButton, IslandMenuView menuView) {
        super(templateButton, menuView);
    }

    @Override
    public ItemStack createViewItem() {
        Island island = menuView.getIsland();
        SuperiorPlayer viewer = menuView.getInventoryViewer();

        // Tổng tiền đã gửi thành công của từng người (chỉ tính giao dịch DEPOSIT_COMPLETED có người gửi).
        Map<UUID, BigDecimal> totals = new HashMap<>();
        for (BankTransaction transaction : island.getIslandBank().getAllTransactions()) {
            if (transaction.getAction() != BankAction.DEPOSIT_COMPLETED || transaction.getPlayer() == null)
                continue;
            totals.merge(transaction.getPlayer(), transaction.getAmount(), BigDecimal::add);
        }

        List<Map.Entry<UUID, BigDecimal>> sorted = new ArrayList<>(totals.entrySet());
        sorted.sort((a, b) -> b.getValue().compareTo(a.getValue()));

        List<String> lines = new ArrayList<>();
        if (sorted.isEmpty()) {
            lines.add("&7Chưa có ai gửi tiền.");
        } else {
            for (int i = 0; i < Math.min(TOP_SIZE, sorted.size()); ++i) {
                Map.Entry<UUID, BigDecimal> entry = sorted.get(i);
                SuperiorPlayer player = plugin.getPlayers().getSuperiorPlayer(entry.getKey());
                String name = player == null ? "???" : player.getName();
                lines.add("&e#" + (i + 1) + " &f" + name + " &8- &a$" +
                        Formatters.FANCY_NUMBER_FORMATTER.format(entry.getValue(), viewer.getUserLocale()));
            }
        }

        ItemBuilder itemBuilder = super.getButtonTemplateItem().getBuilder();
        return itemBuilder.replaceLoreWithLines("{top}", lines).build();
    }

    public static class Builder extends AbstractMenuTemplateButton.AbstractBuilder<IslandMenuView> {

        @Override
        public MenuTemplateButton<IslandMenuView> build() {
            return new MenuTemplateButtonImpl<>(this, BankTopDepositorsButton.class, BankTopDepositorsButton::new);
        }

    }

}
