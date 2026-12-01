package fr.piko.api.datagen;

import fr.piko.api.PikoApi;
import fr.piko.api.machine.MachineTier;
import fr.piko.api.machine.OrientedMachineBlock;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;

/**
 * Les modeles d'une machine orientee ({@link OrientedMachineBlock}), comme ceux de Piko : la facade eteinte ou allumee selon LIT, l'ecran
 * lumineux quand elle travaille, le voyant quand elle a du courant (POWERED), et la bande de metal de son palier. A appeler depuis le
 * {@code registerStatesAndModels} du {@link BlockStateProvider} de l'addon.
 */
public final class PikoMachineModels {
    private PikoMachineModels() {}

    /**
     * L'etat d'une machine orientee a partir de ses quatre modeles, tournes avec sa facade : {@code off} (LIT faux), {@code on} (LIT vrai),
     * {@code screen} (LIT vrai, par-dessus) et {@code led} (POWERED vrai, par-dessus). L'objet prend le modele {@code off}.
     */
    public static void machineStates(BlockStateProvider provider, Block block, ModelFile off, ModelFile on, ModelFile screen, ModelFile led) {
        MultiPartBlockStateBuilder builder = provider.getMultipartBuilder(block);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = ((int) facing.toYRot() + 180) % 360;
            builder.part().modelFile(off).rotationY(y).addModel()
                    .condition(OrientedMachineBlock.FACING, facing).condition(OrientedMachineBlock.LIT, false).end();
            builder.part().modelFile(on).rotationY(y).addModel()
                    .condition(OrientedMachineBlock.FACING, facing).condition(OrientedMachineBlock.LIT, true).end();
            builder.part().modelFile(screen).rotationY(y).addModel()
                    .condition(OrientedMachineBlock.FACING, facing).condition(OrientedMachineBlock.LIT, true).end();
            builder.part().modelFile(led).rotationY(y).addModel()
                    .condition(OrientedMachineBlock.FACING, facing).condition(OrientedMachineBlock.POWERED, true).end();
        }
        provider.simpleBlockItem(block, off);
    }

    /**
     * Une machine au chassis de Piko (gabarit {@code piko:block/template/machine}), avec les textures de facade de l'addon :
     * {@code <ns>:block/<nom>_front} eteinte et {@code <ns>:block/<nom>_front_on} allumee (aussi montree par l'ecran).
     */
    public static void machine(BlockStateProvider provider, Block block) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block);
        String name = id.getPath();
        ResourceLocation front = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "block/" + name + "_front");
        ResourceLocation frontOn = ResourceLocation.fromNamespaceAndPath(id.getNamespace(), "block/" + name + "_front_on");
        ModelFile off = chassis(provider, name, front);
        ModelFile on = chassis(provider, name + "_on", frontOn);
        ModelFile screen = provider.models().withExistingParent(name + "_screen", PikoApi.id("block/machine_screen")).texture("front", frontOn);
        machineStates(provider, block, off, on, screen, new ModelFile.UncheckedModelFile(PikoApi.id("block/machine_led")));
    }

    private static ModelFile chassis(BlockStateProvider provider, String name, ResourceLocation front) {
        return provider.models().withExistingParent(name, PikoApi.id("block/template/machine"))
                .texture("frame", PikoApi.id("block/machine_frame"))
                .texture("side", PikoApi.id("block/machine_side"))
                .texture("front", front)
                .texture("top", PikoApi.id("block/machine_top"))
                .texture("bottom", PikoApi.id("block/machine_bottom"));
    }

    /**
     * La bande de metal qui ceint le socle d'une machine a paliers ({@link MachineTier#PROPERTY}) : acier stellaire, nebulite, astralium
     * au-dessus de la base. Les modeles des bandes sont ceux de Piko ({@code piko:block/machine_tier_band_<palier>}). A appeler apres
     * {@link #machineStates} ou {@link #machine}, sur le meme bloc.
     */
    public static void tierBands(BlockStateProvider provider, Block block) {
        MultiPartBlockStateBuilder builder = provider.getMultipartBuilder(block);
        for (MachineTier tier : MachineTier.values()) {
            if (tier != MachineTier.BASE) {
                builder.part().modelFile(new ModelFile.UncheckedModelFile(PikoApi.id("block/machine_tier_band_" + tier.getSerializedName())))
                        .addModel().condition(MachineTier.PROPERTY, tier).end();
            }
        }
    }
}
