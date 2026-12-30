package br.oficial1.ultimate;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.util.*;
import java.util.function.IntConsumer;

/** Menu de baú 9x6 só do lado do servidor: nenhum item pode ser retirado dele. */
final class Gui {
    private final SimpleContainer items = new SimpleContainer(54);
    private final Map<Integer, Runnable> actions = new HashMap<>();
    private final String title;
    private IntConsumer inventoryClick;

    Gui(String title) { this.title = title; }

    static ItemStack icon(Item item, String name, String... lore) {
        return decorate(new ItemStack(item), name, lore);
    }
    static ItemStack decorate(ItemStack stack, String name, String... lore) {
        if (name != null) stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        List<Component> lines = new ArrayList<>();
        for (String line : lore) lines.add(Component.literal("§7" + line));
        stack.set(DataComponents.LORE, new ItemLore(lines));
        return stack;
    }

    Gui button(int slot, ItemStack stack, Runnable action) {
        items.setItem(slot, stack);
        if (action != null) actions.put(slot, action);
        return this;
    }
    Gui info(int slot, ItemStack stack) { return button(slot, stack, null); }
    /** Recebe o índice do inventário do jogador quando ele clica em um item próprio. */
    Gui onInventoryClick(IntConsumer handler) { inventoryClick = handler; return this; }

    void open(ServerPlayer viewer) {
        viewer.openMenu(new SimpleMenuProvider((id, inventory, player) -> new View(id, inventory, viewer),
                Component.literal(title)));
    }

    private final class View extends ChestMenu {
        private final ServerPlayer viewer;
        private boolean used;

        View(int id, Inventory inventory, ServerPlayer viewer) {
            super(MenuType.GENERIC_9x6, id, inventory, items, 6);
            this.viewer = viewer;
        }

        @Override public void clicked(int slotId, int button, ContainerInput input, Player player) {
            if (player == viewer && !used && slotId >= 0 && slotId < slots.size()
                    && (input == ContainerInput.PICKUP || input == ContainerInput.QUICK_MOVE)) {
                Runnable action = null;
                Slot slot = slots.get(slotId);
                if (slotId < 54) action = actions.get(slotId);
                else if (inventoryClick != null && slot.hasItem()) {
                    int index = slot.getContainerSlot();
                    action = () -> inventoryClick.accept(index);
                }
                if (action != null) {
                    used = true; // um clique por tela: evita ações repetidas
                    Runnable chosen = action;
                    Oficial1Ultimate.later(() -> {
                        if (viewer.containerMenu != this) return;
                        chosen.run();
                        if (viewer.containerMenu == this) used = false;
                    });
                }
            }
            sendAllDataToRemote(); // desfaz a previsão do cliente
        }
        @Override public ItemStack quickMoveStack(Player player, int index) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player player) { return player == viewer; }
    }
}
