package fr.zenkaismputilities;

import com.mojang.logging.LogUtils;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

@Mod(ZenkaiSMPUtilities.ID)
public final class ZenkaiSMPUtilities {
    public static final String ID = "zenkaismp_utilities", NAME = "ZenkaiSMP Utilities (Unofficial)";
    public static final Logger LOGGER = LogUtils.getLogger();

    public ZenkaiSMPUtilities() {
        if (FMLEnvironment.dist == Dist.CLIENT) {
            ClientEvents.init(FMLJavaModLoadingContext.get().getModEventBus());
        }
    }
}
