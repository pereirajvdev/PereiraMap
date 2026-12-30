package pereirajvdev.pereiramap;

import cn.net.rms.confluxmap.ConfluxMapMod;
import kaptainwutax.seedcrackerX.SeedCracker;
import net.fabricmc.api.ModInitializer;

/** Single Fabric entrypoint for PereiraMap. */
public final class PereiraMap implements ModInitializer {
    @Override
    public void onInitialize() {
        new SeedCracker().onInitialize();
        new ConfluxMapMod().onInitialize();
    }
}
