package com.naqevl.plugin.Extensions;

import com.hypixel.hytale.server.core.inventory.ItemStack;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;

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
}
