package fr.piko.api.datagen;

import fr.piko.api.PikoApi;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DirectionalBlock;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.neoforged.neoforge.client.model.generators.BlockStateProvider;
import net.neoforged.neoforge.client.model.generators.ConfiguredModel;
import net.neoforged.neoforge.client.model.generators.ModelFile;
import net.neoforged.neoforge.client.model.generators.MultiPartBlockStateBuilder;

/**
 * Les modeles des cables, batteries, panneaux solaires et tuyaux faits par {@code fr.piko.api.energy.PikoEnergyBlocks}, comme ceux de Piko. A
 * appeler depuis le {@code registerStatesAndModels} du {@link BlockStateProvider} de l'addon. Les modeles parents sont ceux de Piko
 * ({@code piko:block/cable_core}, {@code piko:block/template/solar_panel}...) : la datagen de l'addon les trouve si elle connait les
 * ressources de Piko ({@code --existing-mod piko}). Les modeles produits sont dans l'espace de l'addon, nommes comme ceux de Piko.
 */
public final class PikoEnergyModels {
    private static final int[][] ROTATIONS = {{0, 0}, {0, 90}, {0, 180}, {0, 270}, {270, 0}, {90, 0}};
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.UP, Direction.DOWN};

    private PikoEnergyModels() {}

    /**
     * Un cable multipart : un noyau et un bras par direction reliee, en version eteinte ({@code texture}) ou sous tension
     * ({@code poweredTexture}, selon POWERED). Les modeles portent le nom du bloc ({@code <nom>_core}, {@code <nom>_arm_on}...).
     */
    public static void cable(BlockStateProvider provider, Block block, ResourceLocation texture, ResourceLocation poweredTexture) {
        String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
        MultiPartBlockStateBuilder builder = provider.getMultipartBuilder(block);
        for (boolean powered : new boolean[] {false, true}) {
            String suffix = powered ? "_on" : "";
            ResourceLocation skin = powered ? poweredTexture : texture;
            ModelFile core = provider.models().withExistingParent(name + "_core" + suffix, PikoApi.id("block/cable_core" + suffix)).texture("cable", skin);
            ModelFile arm = provider.models().withExistingParent(name + "_arm" + suffix, PikoApi.id("block/cable_arm" + suffix)).texture("cable", skin);
            builder.part().modelFile(core).addModel().condition(BlockStateProperties.POWERED, powered).end();
            for (int i = 0; i < SIDES.length; i++) {
                builder.part().modelFile(arm).rotationX(ROTATIONS[i][0]).rotationY(ROTATIONS[i][1]).uvLock(false).addModel()
                        .condition(PipeBlock.PROPERTY_BY_DIRECTION.get(SIDES[i]), true).condition(BlockStateProperties.POWERED, powered).end();
            }
        }
        provider.itemModels().withExistingParent(name, PikoApi.id("block/cable_inventory")).texture("cable", texture);
    }

    /**
     * Une batterie : la fenetre de charge vide ({@code sideEmpty}) sur le bloc, une jauge lumineuse par barre de charge ({@code side}), et
     * la fenetre pleine ({@code side}) sur l'objet. Les modeles s'appellent {@code name}, {@code name_full} et {@code name_gauge_<barres>}.
     */
    public static void battery(BlockStateProvider provider, Block block, String name, ResourceLocation front, ResourceLocation side,
                               ResourceLocation sideEmpty) {
        ModelFile model = machineTemplate(provider, name, "battery", front).texture("side", sideEmpty);
        ModelFile item = machineTemplate(provider, name + "_full", "battery", front).texture("side", side);
        IntegerProperty charge = (IntegerProperty) block.getStateDefinition().getProperty("charge");
        int bars = charge.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(0);
        MultiPartBlockStateBuilder builder = provider.getMultipartBuilder(block);
        for (Direction facing : Direction.values()) {
            int x = facing == Direction.UP ? 270 : facing == Direction.DOWN ? 90 : 0;
            int y = facing.getAxis().isHorizontal() ? ((int) facing.toYRot() + 180) % 360 : 0;
            builder.part().modelFile(model).rotationX(x).rotationY(y).addModel().condition(DirectionalBlock.FACING, facing).end();
            for (int bar = 1; bar <= bars; bar++) {
                ModelFile gauge = provider.models().withExistingParent(name + "_gauge_" + bar, PikoApi.id("block/battery_gauge_" + bar))
                        .texture("bar", side);
                builder.part().modelFile(gauge).rotationX(x).rotationY(y).addModel()
                        .condition(DirectionalBlock.FACING, facing).condition(charge, bar).end();
            }
        }
        provider.simpleBlockItem(block, item);
    }

    /** Un panneau solaire : le modele {@code name}, sur le gabarit de Piko, avec le dessus {@code top} et les flancs de Piko. */
    public static void solarPanel(BlockStateProvider provider, Block block, String name, ResourceLocation top) {
        ModelFile model = provider.models().withExistingParent(name, PikoApi.id("block/template/solar_panel"))
                .texture("top", top)
                .texture("side", PikoApi.id("block/solar_panel_side"))
                .texture("frame", PikoApi.id("block/machine_frame"));
        provider.getVariantBuilder(block).partialState().setModels(new ConfiguredModel(model));
        provider.simpleBlockItem(block, model);
    }

    /**
     * Un tuyau multipart en verre translucide : le centre, un bras par cote relie, et la bride de Piko sur les cotes en extraction. {@code
     * radius} : la demi-epaisseur en pixels (4 pour les tuyaux d'objets, 3 pour les tuyaux de liquide et de gaz).
     */
    public static void pipe(BlockStateProvider provider, Block block, String name, ResourceLocation texture, int radius) {
        float lo = 8 - radius;
        float hi = 8 + radius;
        ModelFile core = provider.models().withExistingParent(name + "_core", ResourceLocation.withDefaultNamespace("block/block"))
                .renderType("translucent").texture("pipe", texture).texture("particle", texture)
                .element().from(lo, lo, lo).to(hi, hi, hi).allFaces((d, f) -> f.uvs(lo, lo, hi, hi).texture("#pipe")).end();
        ModelFile arm = provider.models().withExistingParent(name + "_arm", ResourceLocation.withDefaultNamespace("block/block"))
                .renderType("translucent").texture("pipe", texture).texture("particle", texture)
                .element().from(lo, lo, 0).to(hi, hi, lo)
                .face(Direction.NORTH).uvs(lo, lo, hi, hi).texture("#pipe").cullface(Direction.NORTH).end()
                .face(Direction.EAST).uvs(0, lo, lo, hi).texture("#pipe").end()
                .face(Direction.WEST).uvs(0, lo, lo, hi).texture("#pipe").end()
                .face(Direction.UP).uvs(lo, 0, hi, lo).texture("#pipe").end()
                .face(Direction.DOWN).uvs(lo, 0, hi, lo).texture("#pipe").end().end();
        float flo = lo - 1;
        float fhi = hi + 1;
        ModelFile flange = provider.models().withExistingParent(name + "_flange", ResourceLocation.withDefaultNamespace("block/block"))
                .texture("flange", PikoApi.id("block/pipe_flange")).texture("particle", PikoApi.id("block/pipe_flange"))
                .element().from(flo, flo, 0).to(fhi, fhi, 1.5f)
                .allFaces((d, f) -> f.uvs(flo, flo, fhi, fhi).texture("#flange")).end();
        MultiPartBlockStateBuilder builder = provider.getMultipartBuilder(block);
        builder.part().modelFile(core).addModel().end();
        for (int i = 0; i < SIDES.length; i++) {
            Property<?> side = block.getStateDefinition().getProperty(SIDES[i].getName());
            condition(builder.part().modelFile(arm).rotationX(ROTATIONS[i][0]).rotationY(ROTATIONS[i][1]).addModel(), side, "connected", "extract")
                    .end();
            condition(builder.part().modelFile(flange).rotationX(ROTATIONS[i][0]).rotationY(ROTATIONS[i][1]).addModel(), side, "extract").end();
        }
        provider.itemModels().withExistingParent(name, ResourceLocation.withDefaultNamespace("block/block")).renderType("translucent")
                .texture("pipe", texture).texture("particle", texture)
                .element().from(0, lo, lo).to(16, hi, hi)
                .face(Direction.EAST).uvs(lo, lo, hi, hi).texture("#pipe").end()
                .face(Direction.WEST).uvs(lo, lo, hi, hi).texture("#pipe").end()
                .face(Direction.NORTH).uvs(0, lo, 16, hi).texture("#pipe").end()
                .face(Direction.SOUTH).uvs(0, lo, 16, hi).texture("#pipe").end()
                .face(Direction.UP).uvs(0, lo, 16, hi).texture("#pipe").end()
                .face(Direction.DOWN).uvs(0, lo, 16, hi).texture("#pipe").end().end();
    }

    /** Le cote d'un tuyau ({@code none}, {@code connected} ou {@code extract}), lu par son nom serialise. */
    @SuppressWarnings("unchecked")
    private static <T extends Comparable<T>> MultiPartBlockStateBuilder.PartBuilder condition(MultiPartBlockStateBuilder.PartBuilder part,
            Property<?> property, String... names) {
        Property<T> typed = (Property<T>) property;
        T[] values = (T[]) java.util.Arrays.stream(names).map(n -> typed.getValue(n).orElseThrow()).toArray(Comparable[]::new);
        return part.condition(typed, values);
    }

    private static net.neoforged.neoforge.client.model.generators.BlockModelBuilder machineTemplate(BlockStateProvider provider, String name,
            String template, ResourceLocation front) {
        return provider.models().withExistingParent(name, PikoApi.id("block/template/" + template))
                .texture("frame", PikoApi.id("block/machine_frame"))
                .texture("side", PikoApi.id("block/machine_side"))
                .texture("front", front)
                .texture("top", PikoApi.id("block/machine_top"))
                .texture("bottom", PikoApi.id("block/machine_bottom"));
    }
}
