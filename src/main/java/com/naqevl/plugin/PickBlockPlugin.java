package com.naqevl.plugin;

import com.hypixel.hytale.logger.HytaleLogger;
import com.hypixel.hytale.server.core.io.adapter.PacketAdapters;
import com.hypixel.hytale.server.core.io.adapter.PlayerPacketWatcher;
import com.hypixel.hytale.server.core.plugin.JavaPlugin;
import com.hypixel.hytale.server.core.plugin.JavaPluginInit;
import com.hypixel.hytale.server.core.util.Config;

import javax.annotation.Nonnull;

public class PickBlockPlugin extends JavaPlugin {
    private final Config<PickBlockConfig> config;
    public static final HytaleLogger LOGGER = HytaleLogger.forEnclosingClass();

    public PickBlockPlugin(@Nonnull JavaPluginInit init) {
        super(init);

        this.config = this.withConfig("PickBlockConfig", PickBlockConfig.CODEC);
    }

    @Override
    protected void setup() {
        this.getLogger().atInfo().log("PickBlock loaded!");

        PacketAdapters.registerOutbound(
                (PlayerPacketWatcher) (player, packet)
                        -> (new MiddleClickListener(this.config.get())).ListenToMiddleClick(player.getPacketHandler(), packet)
        );
    }
}