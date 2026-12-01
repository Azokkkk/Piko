package fr.piko.datagen;

import fr.piko.registry.StellariaMonsters;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.data.DataMapProvider;
import net.neoforged.neoforge.registries.datamaps.builtin.FurnaceFuel;
import net.neoforged.neoforge.registries.datamaps.builtin.NeoForgeDataMaps;

/** La carte neoforge:furnace_fuels : la braise d'astre brule 3 200 ticks, le double du charbon. */
public class StellariaFuels extends DataMapProvider {
    public StellariaFuels(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    /** Un nom a part : PikoFluidTraits porte deja « Data Maps », et deux fournisseurs ne partagent pas un nom. */
    @Override
    public String getName() {
        return "Data Maps : combustibles de Stellaria";
    }

    @Override
    protected void gather(HolderLookup.Provider provider) {
        Builder<FurnaceFuel, Item> fuels = builder(NeoForgeDataMaps.FURNACE_FUELS);
        fuels.add(StellariaMonsters.STAR_EMBER.getId(), new FurnaceFuel(3200), false);
    }
}
