package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.machine.module.ModuleKind;
import fr.pikofarm.registry.FarmBlocks;
import fr.pikofarm.registry.FarmItems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Block;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public class ModelGameTests {
    private static boolean exists(String path) {
        Path file = ModList.get().getModFileById(PikoFarm.MOD_ID).getFile().findResource(path.split("/"));
        return Files.exists(file);
    }

    @GameTest(template = "empty")
    public static void everyBlockModelExists(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        for (Block block : FarmBlocks.all()) {
            String name = BuiltInRegistries.BLOCK.getKey(block).getPath();
            if (!exists("assets/pikofarm/blockstates/" + name + ".json")) {
                faults.add("etat " + name);
            }
        }
        FarmItems.ITEMS.getEntries().forEach(item -> {
            String name = item.getId().getPath();
            if (!exists("assets/pikofarm/models/item/" + name + ".json")) {
                faults.add("objet " + name);
            }
        });
        helper.assertTrue(faults.isEmpty(), "modeles manquants : " + faults);
        helper.succeed();
    }
    /** La baie montre chaque module dans chaque case, et s'eteint seule, a la facon des extensions d'Oritech. */
    @GameTest(template = "empty")
    public static void bayShowsEveryModuleInEverySlot(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        Path state = ModList.get().getModFileById(PikoFarm.MOD_ID).getFile().findResource("assets", "pikofarm", "blockstates", "module_bay.json");
        String json;
        try {
            json = Files.readString(state).replace(" ", "");
        } catch (java.io.IOException e) {
            json = "";
        }
        // la baie : allumee reliee, eteinte seule, et une cartouche par case et par module
        if (!json.contains("\"linked\":\"false\"") || !json.contains("pikofarm:block/m3d/module_bay_off")) {
            faults.add("module_bay seule");
        }
        // les cartouches ne sont plus dans l'etat de bloc : le modele client les ajoute, il faut leurs modeles allume et eteint
        if (json.contains("slot_")) {
            faults.add("module_bay garde des cases dans son etat");
        }
        for (ModuleKind module : ModuleKind.MODULES) {
            String kind = module.getSerializedName();
            for (int slot = 0; slot < 4; slot++) {
                for (String suffix : List.of("", "_off")) {
                    String model = "module_bay_" + kind + "_" + slot + suffix;
                    if (!exists("assets/pikofarm/models/block/m3d/" + model + ".json")) {
                        faults.add(model);
                    }
                }
            }
            if (!exists("assets/pikofarm/models/item/" + kind + "_module.json")) {
                faults.add("objet " + kind + "_module");
            }
        }
        helper.assertTrue(faults.isEmpty(), "baie incomplete : " + faults);
        helper.succeed();
    }

    /**
     * Une machine sous une baie reliee fusionne avec elle, comme les machines de Piko empilees (MachineBlock.COVERED) : son dessus se
     * cache et son joint monte jusqu'au bord du bloc (prise du haut, port=up). Les trois pieces existent pour chaque machine a modules.
     */
    @GameTest(template = "empty")
    public static void machineUnderALinkedBayShowsItsJoint(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        for (String name : List.of("disintegrator", "spectrometer", "synthesizer")) {
            boolean top = false;
            boolean dock = false;
            try {
                Path state = ModList.get().getModFileById(PikoFarm.MOD_ID).getFile().findResource("assets", "pikofarm", "blockstates",
                        name + ".json");
                for (var part : com.google.gson.JsonParser.parseString(Files.readString(state)).getAsJsonObject().getAsJsonArray("multipart")) {
                    var object = part.getAsJsonObject();
                    String model = object.getAsJsonObject("apply").get("model").getAsString();
                    var when = object.getAsJsonObject("when");
                    String port = when != null && when.has("port") ? when.get("port").getAsString() : "";
                    top |= model.endsWith(name + "_top") && !port.isEmpty() && !port.contains("up");
                    dock |= model.endsWith(name + "_dock") && port.equals("up");
                }
            } catch (java.io.IOException | RuntimeException e) {
                faults.add(name + " illisible : " + e.getMessage());
            }
            if (!top || !dock) {
                faults.add(name + " : dessus " + top + ", joint " + dock);
            }
            for (String piece : List.of("_body", "_top", "_dock")) {
                if (!exists("assets/pikofarm/models/block/m3d/" + name + piece + ".json")) {
                    faults.add("m3d/" + name + piece);
                }
            }
        }
        helper.assertTrue(faults.isEmpty(), "fusion incomplete : " + faults);
        helper.succeed();
    }

    /** Le haut du chapeau des machines (TOP_DECK de piko_machines.py) : sur un flanc, la baie s'arrete la, comme le corps de la machine. */
    private static final double BODY_TOP = 14.5;

    /**
     * Sur un flanc, la baie a la hauteur du corps de la machine et non d'un bloc plein : son boitier de flanc (module_bay_side, allume et
     * eteint) ne depasse pas le chapeau une fois tourne (z du modele vers le haut du monde), et sa forme non plus.
     */
    @GameTest(template = "empty")
    public static void bayOnAFlankKeepsTheMachineHeight(GameTestHelper helper) {
        List<String> faults = new ArrayList<>();
        try {
            Path state = ModList.get().getModFileById(PikoFarm.MOD_ID).getFile().findResource("assets", "pikofarm", "blockstates", "module_bay.json");
            for (var part : com.google.gson.JsonParser.parseString(Files.readString(state)).getAsJsonObject().getAsJsonArray("multipart")) {
                var object = part.getAsJsonObject();
                String model = object.getAsJsonObject("apply").get("model").getAsString();
                String facing = object.getAsJsonObject("when").get("facing").getAsString();
                boolean flank = !facing.equals("up") && !facing.equals("down");
                boolean housing = model.matches(".*/module_bay(_side)?(_off)?");
                if (housing && flank != model.contains("_side")) {
                    faults.add(facing + " : " + model);
                }
            }
            for (String name : List.of("module_bay_side", "module_bay_side_off")) {
                Path file = ModList.get().getModFileById(PikoFarm.MOD_ID).getFile().findResource("assets", "pikofarm", "models", "block", "m3d",
                        name + ".json");
                if (!Files.exists(file)) {
                    faults.add(name + " manquant");
                    continue;
                }
                for (var element : com.google.gson.JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("elements")) {
                    double to = element.getAsJsonObject().getAsJsonArray("to").get(2).getAsDouble();
                    if (to > BODY_TOP + 1e-6) {
                        faults.add(name + " monte a " + to);
                        break;
                    }
                }
            }
        } catch (java.io.IOException | RuntimeException e) {
            faults.add("baie illisible : " + e.getMessage());
        }
        var level = helper.getLevel();
        var pos = helper.absolutePos(net.minecraft.core.BlockPos.ZERO);
        for (var facing : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var bay = FarmBlocks.MODULE_BAY.get().defaultBlockState().setValue(fr.pikofarm.machine.module.FarmModuleBlock.FACING, facing);
            double top = bay.getShape(level, pos).max(net.minecraft.core.Direction.Axis.Y) * 16;
            if (top > BODY_TOP + 1e-6) {
                faults.add("forme " + facing + " haute de " + top);
            }
        }
        helper.assertTrue(faults.isEmpty(), "baie de flanc trop haute : " + faults);
        helper.succeed();
    }

    /** les cartouches quantique et de rendement ont leurs modeles, dans les quatre cases, allumees et eteintes, et leur objet. */
    @GameTest(template = "empty")
    public static void newCartridgeModelsExist(GameTestHelper helper) {
        List<String> faults = new java.util.ArrayList<>();
        for (String kind : List.of("quantum", "yield")) {
            for (int slot = 0; slot < 4; slot++) {
                for (String suffix : List.of("", "_off")) {
                    String model = "module_bay_" + kind + "_" + slot + suffix;
                    if (!exists("assets/pikofarm/models/block/m3d/" + model + ".json")
                            || !exists("assets/pikofarm/textures/block/machine3d/" + model + ".png")) {
                        faults.add(model);
                    }
                }
            }
            if (!exists("assets/pikofarm/models/block/m3d/module_item_" + kind + ".json") || !exists("assets/pikofarm/models/item/" + kind + "_module.json")) {
                faults.add("objet " + kind + "_module");
            }
        }
        helper.assertTrue(faults.isEmpty(), "cartouches manquantes : " + faults);
        helper.succeed();
    }

    /** R50, R51 et les coeurs, la vitre et le controleur ont leurs etats de bloc, leurs modeles, leurs textures et leurs objets. */
    @GameTest(template = "empty")
    public static void chamberModelsResolve(GameTestHelper helper) {
        List<String> faults = new java.util.ArrayList<>();
        List<String> blocks = List.of("copper_machine_core", "steel_machine_core", "cosmic_machine_core", "stellar_machine_core", "containment_glass",
                "fusion_chamber");
        for (String block : blocks) {
            if (!exists("assets/pikofarm/blockstates/" + block + ".json") || !exists("assets/pikofarm/models/item/" + block + ".json")) {
                faults.add("etat ou objet " + block);
            }
        }
        for (String model : List.of("copper_machine_core", "steel_machine_core", "cosmic_machine_core", "stellar_machine_core", "containment_glass",
                "fusion_chamber", "fusion_chamber_body", "fusion_chamber_top", "fusion_chamber_dock", "fusion_chamber_screen", "fusion_chamber_led")) {
            if (!exists("assets/pikofarm/models/block/m3d/" + model + ".json")) {
                faults.add("modele " + model);
            }
        }
        for (String texture : List.of("machine3d/copper_machine_core", "machine3d/steel_machine_core", "machine3d/cosmic_machine_core",
                "machine3d/stellar_machine_core", "machine3d/containment_glass", "machine3d/fusion_chamber", "fusion_chamber_front", "fusion_chamber_front_on")) {
            if (!exists("assets/pikofarm/textures/block/" + texture + ".png")) {
                faults.add("texture " + texture);
            }
        }
        helper.assertTrue(faults.isEmpty(), "la chambre : " + faults);
        helper.succeed();
    }
}
