package com.naqevl.plugin;

import com.hypixel.hytale.codec.Codec;
import com.hypixel.hytale.codec.KeyedCodec;
import com.hypixel.hytale.codec.builder.BuilderCodec;

public class PickBlockConfig {

    // 1. Codec definition for serialization/deserialization
    public static final BuilderCodec<PickBlockConfig> CODEC = BuilderCodec.builder(PickBlockConfig.class, PickBlockConfig::new)
            .append(new KeyedCodec<Boolean>("UseLeftMostHotbarSlot", Codec.BOOLEAN),
                    (config, value, info) -> config.useLeftMostHotbarSlot = value, // Setter
                    (config, info) -> config.useLeftMostHotbarSlot)               // Getter
            .add()
            .append(new KeyedCodec<Boolean>("CanPullFromBackpack", Codec.BOOLEAN),
                    (config, value, info) -> config.canPullFromBackpack = value, // Setter
                    (config, info) -> config.canPullFromBackpack)               // Getter
            .add()
            .build();

    // 2. Configuration variables with your specified default values
    private boolean useLeftMostHotbarSlot = true;
    private boolean canPullFromBackpack = true;

    // 3. Constructor
    public PickBlockConfig() {
    }

    // 4. Getter methods
    public boolean isUseLeftMostHotbarSlot() {
        return useLeftMostHotbarSlot;
    }

    public boolean isCanPullFromBackpack() {
        return canPullFromBackpack;
    }
}