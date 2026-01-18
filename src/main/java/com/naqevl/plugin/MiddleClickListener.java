package com.naqevl.plugin;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.auth.PlayerAuthentication;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.io.PacketHandler;
import com.hypixel.hytale.server.core.universe.PlayerRef;
import com.hypixel.hytale.server.core.universe.Universe;
import com.naqevl.plugin.Extensions.ItemContainerUtils;

public class MiddleClickListener {
    private static final HytaleLogger LOGGER = PickBlockPlugin.LOGGER;
    private final PickBlockConfig config;

    public MiddleClickListener(PickBlockConfig config) {
        this.config = config;
    }

    public void ListenToMiddleClick(PacketHandler handler, Packet packet) {
        if (packet.getId() != MiddleClickConstants.INTERACTION_PACKET_ID) {
            return;
        }

        SyncInteractionChains interactionChains = (SyncInteractionChains) packet;
        for (SyncInteractionChain interaction : interactionChains.updates) {
            handleInteraction(handler, interaction);
        }
    }

    private void handleInteraction(PacketHandler handler, SyncInteractionChain interaction) {
        if (interaction.interactionType != InteractionType.Pick) {
            return;
        }

        var position = interaction.data != null ? interaction.data.blockPosition : null;

        if (position == null) {
            LOGGER.atInfo().log("[MiddleClick] Received interaction packet with null block position");

            return;
        }


        PlayerAuthentication playerAuth = handler.getAuth();
        if (playerAuth == null) {
            LOGGER.atInfo().log("[MiddleClick] Received interaction packet from unknown player");
            return;
        }

        Universe universe = Universe.get();
        PlayerRef playerRef = universe.getPlayer(playerAuth.getUuid());

        if (playerRef == null) {
            LOGGER.atInfo().log("[MiddleClick] Could not get player from universe");
            return;
        }

        var worldUUID = playerRef.getWorldUuid();
        var ref = playerRef.getReference();

        if (worldUUID == null) {
            LOGGER.atInfo().log("[MiddleClick] Could not get world uuid from player");
            return;
        }


        if (ref == null) {
            LOGGER.atInfo().log("[MiddleClick] Could not get player reference");
            return;
        }

        var world = universe.getWorld(worldUUID);

        if (world == null) {
            LOGGER.atInfo().log("[MiddleClick] Could not get world");
            return;
        }

        world.execute(() -> {
            var player = ref.getStore().getComponent(ref, Player.getComponentType());
            if (player == null) {
                LOGGER.atInfo().log("[MiddleClick] Could not get player component");
                return;
            }

            var interactionBlock = world.getBlockType(position.x, position.y, position.z);

            if(interactionBlock == null)   {
                LOGGER.atInfo().log("[MiddleClick] Received interaction packet with null block type");

                return;
            }

            if (handleSearchToolbar(player, interactionBlock, playerRef)) return;
            if (handleSearchStorage(player, interactionBlock, playerRef)) return;

            if (this.config.isCanPullFromBackpack()) {
                handleSearchBackpack(player, interactionBlock, playerRef);
            }
        });
    }

    private boolean handleSearchToolbar(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();
        var hotbar = inventory.getHotbar();
        var interactionBlockItem = interactionBlock.getItem();

        if (interactionBlockItem == null) return false;

        return ItemContainerUtils.toStream(hotbar).anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {
                ItemContainerUtils.setActiveSlot(inventory, playerRef, entry.getKey().byteValue());
                return true;
            }
            return false;
        });
    }

    private boolean handleSearchStorage(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();
        var interactionBlockItem = interactionBlock.getItem();

        if (interactionBlockItem == null) return false;

        return ItemContainerUtils.toStream(inventory.getStorage()).anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {
                ItemContainerUtils.moveToHotbar(inventory, playerRef, this.config.isUseLeftMostHotbarSlot(), Inventory.STORAGE_SECTION_ID, entry.getKey(), entry.getValue().getQuantity());
                return true;
            }
            return false;
        });
    }

    @SuppressWarnings("UnusedReturnValue")
    private boolean handleSearchBackpack(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();
        var backpack = inventory.getBackpack();
        if (backpack == null) return false;

        var interactionBlockItem = interactionBlock.getItem();
        if (interactionBlockItem == null) return false;

        return ItemContainerUtils.toStream(backpack).anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {
                var hotbar = inventory.getHotbar();
                int emptyHotbarSlot = ItemContainerUtils.findEmptySlot(hotbar, this.config.isUseLeftMostHotbarSlot());
                if (emptyHotbarSlot != -1) {
                    ItemContainerUtils.setActiveSlot(inventory, playerRef, (byte) emptyHotbarSlot);
                    ItemContainerUtils.moveItem(inventory, playerRef, Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, emptyHotbarSlot);
                    return true;
                }

                byte activeSlot = inventory.getActiveHotbarSlot();
                var activeItem = hotbar.getItemStack((short) activeSlot);

                if (activeItem != null) {
                    int emptyStorageSlot = ItemContainerUtils.findEmptySlot(inventory.getStorage(), this.config.isUseLeftMostHotbarSlot());
                    if (emptyStorageSlot != -1) {
                        ItemContainerUtils.moveItem(inventory, playerRef, Inventory.HOTBAR_SECTION_ID, activeSlot, activeItem.getQuantity(), Inventory.STORAGE_SECTION_ID, emptyStorageSlot);
                    }
                }

                ItemContainerUtils.moveItem(inventory, playerRef, Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, activeSlot);
                return true;
            }
            return false;
        });
    }
}
