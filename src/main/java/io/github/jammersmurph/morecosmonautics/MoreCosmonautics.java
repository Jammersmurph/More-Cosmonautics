package io.github.jammersmurph.morecosmonautics;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

@Mod(MoreCosmonautics.MOD_ID)
public final class MoreCosmonautics {
    public static final String MOD_ID = "morecosmonautics";
    public static final Logger LOGGER = LogUtils.getLogger();

    public MoreCosmonautics() {
        LOGGER.info("More Cosmonautics loaded");
    }
}
