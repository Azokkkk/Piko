package fr.pikofarm.datagen;

import fr.piko.api.datagen.PikoMachineModels;
import fr.piko.api.machine.module.MachineModuleBlock;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.FarmModularMachineBlock;
import fr.pikofarm.machine.MachinePort;
import fr.pikofarm.machine.module.ModuleBayBlock;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.machine.module.FarmModuleBlock;
import fr.pikofarm.registry.FarmBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

/**
 * Les etats de bloc de PikoFarm : chaque machine sur ses modeles sculptes (m3d) par
 * {@link PikoMachineModels#machineStates} avec une prise par face ou une baie a modules reliee la touche, et la baie sur six faces
 * (la semelle vers son support), allumee reliee et eteinte seule, ses cartouches par case, comme les extensions d'Oritech.
 */
public final class FarmBlockStates extends BlockStateProvider {
    public FarmBlockStates(PackOutput output, ExistingFileHelper files) {
        super(output, PikoFarm.MOD_ID, files);
    }

    @Override
    protected void registerStatesAndModels() {
        for (Block block : FarmBlocks.all()) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            if (block instanceof ModuleBayBlock) {
                moduleBay(block, name);
            } else if (block instanceof fr.pikofarm.reactor.ReactorStabilizerBlock) {
                // les stabilisateurs : un boitier de reacteur de Piko a l'embleme du Pikoium, la meme texture sur les six faces
                simpleBlockWithItem(block, cubeAll(block));
            } else if (block instanceof fr.pikofarm.machine.chamber.MachineCoreBlock || block instanceof fr.pikofarm.machine.chamber.ContainmentGlassBlock
                    || block instanceof fr.pikofarm.machine.factory.UniversalFactoryCasingBlock) {
                // les coeurs et la vitre de la chambre de fusion, le boitier de l'usine : un cube sans orientation, le modele du script
                ModelFile model = existing(name);
                simpleBlock(block, model);
                simpleBlockItem(block, model);
            } else {
                machine(block, name);
            }
        }
    }

    private void machine(Block block, String name) {
        ResourceLocation sculpted = PikoFarm.id("block/m3d/" + name);
        ResourceLocation front = PikoFarm.id("block/" + name + "_front");
        ResourceLocation frontOn = PikoFarm.id("block/" + name + "_front_on");
        ModelFile off = models().withExistingParent(name, sculpted).texture("front", front);
        ModelFile screen = models().withExistingParent(name + "_screen", PikoFarm.id("block/m3d/" + name + "_screen"))
                .texture("front", frontOn);
        ModelFile led = new ModelFile.ExistingModelFile(PikoFarm.id("block/m3d/" + name + "_led"), models().existingFileHelper);
        if (!(block instanceof FarmModularMachineBlock)) {
            ModelFile on = models().withExistingParent(name + "_on", sculpted).texture("front", frontOn);
            PikoMachineModels.machineStates(this, block, off, on, screen, led);
            return;
        }
        // comme les machines de Piko empilees (MachineBlock.COVERED) : sous une baie reliee, le dessus se cache et le joint monte au bord
        ModelFile body = models().withExistingParent(name + "_body", PikoFarm.id("block/m3d/" + name + "_body")).texture("front", front);
        ModelFile bodyOn = models().withExistingParent(name + "_body_on", PikoFarm.id("block/m3d/" + name + "_body")).texture("front", frontOn);
        ModelFile top = models().withExistingParent(name + "_top", PikoFarm.id("block/m3d/" + name + "_top")).texture("front", front);
        ModelFile dock = models().withExistingParent(name + "_dock", PikoFarm.id("block/m3d/" + name + "_dock")).texture("front", front);
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        var portProperty = FarmModularMachineBlock.PORT;
        MachinePort[] open = java.util.Arrays.stream(MachinePort.values()).filter(p -> p != MachinePort.UP).toArray(MachinePort[]::new);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            int y = ((int) facing.toYRot() + 180) % 360;
            builder.part().modelFile(body).rotationY(y).addModel()
                    .condition(FarmModularMachineBlock.FACING, facing).condition(FarmModularMachineBlock.LIT, false).end();
            builder.part().modelFile(bodyOn).rotationY(y).addModel()
                    .condition(FarmModularMachineBlock.FACING, facing).condition(FarmModularMachineBlock.LIT, true).end();
            builder.part().modelFile(top).rotationY(y).addModel().condition(FarmModularMachineBlock.FACING, facing).condition(portProperty, open).end();
            builder.part().modelFile(dock).rotationY(y).addModel().condition(FarmModularMachineBlock.FACING, facing)
                    .condition(portProperty, MachinePort.UP).end();
            builder.part().modelFile(screen).rotationY(y).addModel()
                    .condition(FarmModularMachineBlock.FACING, facing).condition(FarmModularMachineBlock.LIT, true).end();
            builder.part().modelFile(led).rotationY(y).addModel()
                    .condition(FarmModularMachineBlock.FACING, facing).condition(FarmModularMachineBlock.POWERED, true).end();
        }
        // sur un flanc, la prise : un retrait d'ardoise et le cadre magenta du joint, ou la baie se pose a plat ; dessous, la semelle suffit
        ModelFile port = existing("machine_port");
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            builder.part().modelFile(port).rotationX(rotationX(direction)).rotationY(rotationY(direction)).addModel()
                    .condition(portProperty, MachinePort.of(direction)).end();
        }
        // la bande du palier autour du socle, celle des machines de Piko
        PikoMachineModels.tierBands(this, block);
        simpleBlockItem(block, off);
    }

    /**
     * La baie a modules : le boitier tourne vers son support (FACING), allume reliee, eteint seule (sur un flanc, le boitier de flanc,
     * a la hauteur du corps de la machine). Les cartouches ne sont pas dans l'etat de bloc : le modele client (ModuleBayModel)
     * ajoute la cartouche de chaque case (module_bay_<module>_<case>), tournee comme le boitier, allumee ou eteinte avec lui.
     */
    private void moduleBay(Block block, String name) {
        MultiPartBlockStateBuilder builder = getMultipartBuilder(block);
        for (Direction facing : Direction.values()) {
            for (boolean linked : new boolean[] {true, false}) {
                String suffix = linked ? "" : "_off";
                // sur un flanc, le boitier de flanc : la hauteur du corps de la machine, ses bandes a la meme hauteur
                String housing = facing.getAxis().isHorizontal() ? name + "_side" : name;
                builder.part().modelFile(existing(housing + suffix)).rotationX(rotationX(facing)).rotationY(rotationY(facing)).addModel()
                        .condition(FarmModuleBlock.FACING, facing).condition(MachineModuleBlock.LINKED, linked).end();
            }
        }
        simpleBlockItem(block, existing(name));
    }

    /** Un modele tourne vers le haut, tourne vers {@code direction} : comme le piston, x vers le bas ou l'horizontale. */
    public static int rotationX(Direction direction) {
        return direction == Direction.UP ? 0 : direction == Direction.DOWN ? 180 : 90;
    }

    /** ... et y choisit la direction horizontale. */
    public static int rotationY(Direction direction) {
        return direction.getAxis().isHorizontal() ? ((int) direction.toYRot() + 180) % 360 : 0;
    }

    private ModelFile existing(String name) {
        return new ModelFile.ExistingModelFile(PikoFarm.id("block/m3d/" + name), models().existingFileHelper);
    }

}
