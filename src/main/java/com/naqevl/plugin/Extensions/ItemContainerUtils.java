package com.naqevl.plugin.Extensions;

import com.hypixel.hytale.protocol.packets.inventory.MoveItemStack;
import com.hypixel.hytale.protocol.packets.inventory.SetActiveSlot;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
import com.hypixel.hytale.server.core.universe.PlayerRef;

import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;

public class ItemContainerUtils {
    public static Stream<Map.Entry<Short, ItemStack>> toStream(ItemContainer container) {
        return IntStream.range(0, container.getCapacity())
                .mapToObj(i -> {
                    ItemStack stack = container.getItemStack((short) i);
                    return (stack == null || ItemStack.isEmpty(stack))
                            ? Stream.<Map.Entry<Short, ItemStack>>empty()
                            : Stream.of(Map.entry((short) i, stack));
                })
                .flatMap(s -> s);
    }

    public static int findEmptySlot(ItemContainer container, boolean useLeftMost) {
        int capacity = container.getCapacity();
        if (useLeftMost) {
            for (int i = 0; i < capacity; i++) {
                if (container.getItemStack((short) i) == null) return i;
            }
        } else {
            for (int i = capacity - 1; i >= 0; i--) {
                if (container.getItemStack((short) i) == null) return i;
            }
        }
        return -1;
    }

    public static void setActiveSlot(Inventory inventory, PlayerRef playerRef, byte slot) {
        inventory.setActiveHotbarSlot(slot);
        playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, slot));
    }

    public static void moveItem(Inventory inventory, PlayerRef playerRef, int fromSection, int fromSlot, int quantity, int toSection, int toSlot) {
        inventory.moveItem(fromSection, fromSlot, quantity, toSection, toSlot);
        playerRef.getPacketHandler().writeNoCache(new MoveItemStack(fromSection, fromSlot, toSection, toSlot, quantity));
    }

    public static void moveToHotbar(Inventory inventory, PlayerRef playerRef, boolean useLeftMost, int fromSection, int fromSlot, int quantity) {
        var hotbar = inventory.getHotbar();
        int emptySlot = findEmptySlot(hotbar, useLeftMost);
        if (emptySlot != -1) {
            setActiveSlot(inventory, playerRef, (byte) emptySlot);
            moveItem(inventory, playerRef, fromSection, fromSlot, quantity, Inventory.HOTBAR_SECTION_ID, emptySlot);
        } else {
            byte activeSlot = inventory.getActiveHotbarSlot();
            moveItem(inventory, playerRef, fromSection, fromSlot, quantity, Inventory.HOTBAR_SECTION_ID, activeSlot);
        }
    }
}
