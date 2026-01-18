package com.naqevl.plugin;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.protocol.InteractionType;
import com.hypixel.hytale.protocol.Packet;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChain;
import com.hypixel.hytale.protocol.packets.interaction.SyncInteractionChains;
import com.hypixel.hytale.protocol.packets.inventory.MoveItemStack;
import com.hypixel.hytale.protocol.packets.inventory.SetActiveSlot;
import com.hypixel.hytale.server.core.asset.type.blocktype.config.BlockType;
import com.hypixel.hytale.server.core.auth.PlayerAuthentication;
import com.hypixel.hytale.server.core.entity.entities.Player;
import com.hypixel.hytale.server.core.inventory.Inventory;
import com.hypixel.hytale.server.core.inventory.container.ItemContainer;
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

        LOGGER.atInfo().log("[MiddleClick] Received interaction packet from player: " + playerRef.getUsername());

        world.execute(() -> {
            var player = ref.getStore().getComponent(ref, Player.getComponentType());
            if (player == null) {
                LOGGER.atInfo().log("[MiddleClick] Could not get player component");
                return;
            }

            Gson gson = new GsonBuilder().setPrettyPrinting().serializeNulls().create();

            var interactionBlock = world.getBlockType(position.x, position.y, position.z);

            if(interactionBlock == null)   {
                LOGGER.atInfo().log("[MiddleClick] Received interaction packet with null block type");

                return;
            }

            if (handleSearchToolbar(player, interactionBlock, playerRef)) return;
            if (handleSearchStorage(player, interactionBlock, playerRef)) return;

            if(this.config.isCanPullFromBackpack()) {
                if (handleSearchBackpack(player, interactionBlock, playerRef)) return;
            }
        });
    }

    private boolean handleSearchToolbar(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();

        ItemContainer hotbar = inventory.getHotbar();

        var interactionBlockItem = interactionBlock.getItem();

        if (interactionBlockItem == null) return false;

        return ItemContainerUtils.toStream(hotbar).anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {

                inventory.setActiveHotbarSlot((byte) entry.getKey().byteValue());
                playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, (byte) entry.getKey().byteValue()));

                return true;
            }
            return false;
        });
    }

    private boolean handleSearchStorage(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();

        var storageStream = ItemContainerUtils.toStream(inventory.getStorage());
        var hotBar = inventory.getHotbar();

        var interactionBlockItem = interactionBlock.getItem();

        if (interactionBlockItem == null) return false;

        return storageStream.anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {
                // look for the first empty slot and put the item there
                if (this.config.isUseLeftMostHotbarSlot()) {
                    for (byte i = 0; i < hotBar.getCapacity(); i++) {
                        if (hotBar.getItemStack(i) == null) {
                            inventory.setActiveHotbarSlot(i);
                            playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, i));

                            inventory.moveItem(Inventory.STORAGE_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, i);
                            playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.STORAGE_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, i, entry.getValue().getQuantity()));

                            return true;
                        }
                    }
                } else {
                    for (byte i = (byte) (hotBar.getCapacity() - 1); i >= 0; i--) {
                        if (hotBar.getItemStack(i) == null) {
                            inventory.setActiveHotbarSlot(i);
                            playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, i));

                            inventory.moveItem(Inventory.STORAGE_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, i);
                            playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.STORAGE_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, i, entry.getValue().getQuantity()));

                            return true;
                        }
                    }
                }

                // if there is no empty slot, swap it with the currently active one
                byte activeSlot = inventory.getActiveHotbarSlot();
                inventory.moveItem(Inventory.STORAGE_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, activeSlot);
                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.STORAGE_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, activeSlot, entry.getValue().getQuantity()));

                return true;
            }
            return false;
        });
    }

    private boolean handleSearchBackpack(Player player, BlockType interactionBlock, PlayerRef playerRef) {
        var inventory = player.getInventory();

        var backpack = inventory.getBackpack();
        if (backpack == null) return false;

        var backpackStream = ItemContainerUtils.toStream(backpack);
        var hotBar = inventory.getHotbar();
        var storage = inventory.getStorage();

        var interactionBlockItem = interactionBlock.getItem();

        if (interactionBlockItem == null) return false;

        return backpackStream.anyMatch((entry) -> {
            if (interactionBlockItem.getId().equals(entry.getValue().getItemId())) {
                // look for the first empty slot in the hotbar and put the item there
                if (this.config.isUseLeftMostHotbarSlot()) {
                    for (byte i = 0; i < hotBar.getCapacity(); i++) {
                        if (hotBar.getItemStack(i) == null) {
                            inventory.setActiveHotbarSlot(i);
                            playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, i));

                            inventory.moveItem(Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, i);
                            playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.BACKPACK_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, i, entry.getValue().getQuantity()));

                            return true;
                        }
                    }
                } else {
                    for (byte i = (byte) (hotBar.getCapacity() - 1); i >= 0; i--) {
                        if (hotBar.getItemStack(i) == null) {
                            inventory.setActiveHotbarSlot(i);
                            playerRef.getPacketHandler().writeNoCache(new SetActiveSlot(Inventory.HOTBAR_SECTION_ID, i));

                            inventory.moveItem(Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, i);
                            playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.BACKPACK_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, i, entry.getValue().getQuantity()));

                            return true;
                        }
                    }
                }

                // if there are no empty slots in the hotbar, try to move active item to storage
                byte activeSlot = inventory.getActiveHotbarSlot();
                var activeItem = hotBar.getItemStack(activeSlot);

                if (activeItem != null) {
                    if (this.config.isUseLeftMostHotbarSlot()) {
                        for (short i = 0; i < storage.getCapacity(); i++) {
                            if (storage.getItemStack(i) == null) {
                                // move active item to storage
                                inventory.moveItem(Inventory.HOTBAR_SECTION_ID, activeSlot, activeItem.getQuantity(), Inventory.STORAGE_SECTION_ID, i);
                                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.HOTBAR_SECTION_ID, activeSlot, Inventory.STORAGE_SECTION_ID, i, activeItem.getQuantity()));

                                // move backpack item to the now empty hotbar slot
                                inventory.moveItem(Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, activeSlot);
                                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.BACKPACK_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, activeSlot, entry.getValue().getQuantity()));

                                return true;
                            }
                        }
                    } else {
                        for (short i = (short) (storage.getCapacity() - 1); i >= 0; i--) {
                            if (storage.getItemStack(i) == null) {
                                // move active item to storage
                                inventory.moveItem(Inventory.HOTBAR_SECTION_ID, activeSlot, activeItem.getQuantity(), Inventory.STORAGE_SECTION_ID, i);
                                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.HOTBAR_SECTION_ID, activeSlot, Inventory.STORAGE_SECTION_ID, i, activeItem.getQuantity()));

                                // move backpack item to the now empty hotbar slot
                                inventory.moveItem(Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, activeSlot);
                                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.BACKPACK_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, activeSlot, entry.getValue().getQuantity()));

                                return true;
                            }
                        }
                    }
                }

                // if storage is full or no active item (should not happen if we got here), swap it with the currently active one
                inventory.moveItem(Inventory.BACKPACK_SECTION_ID, entry.getKey(), entry.getValue().getQuantity(), Inventory.HOTBAR_SECTION_ID, activeSlot);
                playerRef.getPacketHandler().writeNoCache(new MoveItemStack(Inventory.BACKPACK_SECTION_ID, entry.getKey(), Inventory.HOTBAR_SECTION_ID, activeSlot, entry.getValue().getQuantity()));

                return true;
            }
            return false;
        });
    }
}
