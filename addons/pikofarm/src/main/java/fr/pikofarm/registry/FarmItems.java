package fr.pikofarm.registry;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaVialItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class FarmItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(PikoFarm.MOD_ID);

    public static final DeferredItem<DnaVialItem> DNA_VIAL = ITEMS.registerItem("dna_vial", DnaVialItem::new);
    public static final DeferredItem<DnaDiskItem> DNA_DISK_64 = disk(64, Rarity.COMMON);
    public static final DeferredItem<DnaDiskItem> DNA_DISK_256 = disk(256, Rarity.COMMON);
    public static final DeferredItem<DnaDiskItem> DNA_DISK_1024 = disk(1024, Rarity.UNCOMMON);
    public static final DeferredItem<DnaDiskItem> DNA_DISK_4096 = disk(4096, Rarity.RARE);
    public static final DeferredItem<fr.pikofarm.research.ResearchDiskItem> RESEARCH_DISK = ITEMS.registerItem("research_disk",
            fr.pikofarm.research.ResearchDiskItem::new);
    /** La matiere brute du desintegrateur : ce que la synthese met en forme. */
    public static final DeferredItem<Item> RAW_MATTER = ITEMS.registerSimpleItem("raw_matter");
    /** La poudre de carbone, du charbon au broyeur de Piko. */
    public static final DeferredItem<Item> CARBON_DUST = ITEMS.registerSimpleItem("carbon_dust");
    /** Le catalyseur de carbone des matieres de rang I : 16 synthese, puis il casse. */
    public static final DeferredItem<Item> CARBON_CATALYST = ITEMS.registerItem("carbon_catalyst", p -> new Item(p.durability(16)));
    /** Le catalyseur du rang II des gemmes : 16 usages, comme le carbone ; il se fait au generateur de catalyseurs. */
    public static final DeferredItem<Item> CRYSTAL_CATALYST = ITEMS.registerItem("crystal_catalyst", p -> new Item(p.durability(16)));
    /** Le catalyseur du Nether : orichalque, perle de l'Ender, debris antiques, netherite ; 16 usages. */
    public static final DeferredItem<Item> NETHER_CATALYST = ITEMS.registerItem("nether_catalyst", p -> new Item(p.durability(16)));
    /** Le catalyseur stellaire : les ressources de Stellaria du rang III ; 16 usages. */
    public static final DeferredItem<Item> STELLAR_CATALYST = ITEMS.registerItem("stellar_catalyst", p -> new Item(p.durability(16)));
    /** Le catalyseur cryogenique : le supraconducteur ; 16 usages, fait au liquide de refroidissement de Piko. */
    public static final DeferredItem<Item> CRYOGENIC_CATALYST = ITEMS.registerItem("cryogenic_catalyst", p -> new Item(p.durability(16)));
    /** Le catalyseur quantique : le rang IV au fabricateur Piko ; 16 usages. */
    public static final DeferredItem<Item> QUANTUM_CATALYST = ITEMS.registerItem("quantum_catalyst", p -> new Item(p.durability(16)));
    /** Les materiaux synthetiques du rang IV : ils ne s'analysent pas, ils sortent du fabricateur Piko. */
    public static final DeferredItem<Item> SYNTHETIC_CRYSTAL = ITEMS.registerItem("synthetic_crystal", p -> new Item(p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> NANOCARBON = ITEMS.registerItem("nanocarbon", p -> new Item(p.rarity(Rarity.UNCOMMON)));
    public static final DeferredItem<Item> SUPERCONDUCTOR_INGOT = ITEMS.registerItem("superconductor_ingot", p -> new Item(p.rarity(Rarity.RARE)));
    public static final DeferredItem<Item> QUANTUM_ALLOY_INGOT = ITEMS.registerItem("quantum_alloy_ingot", p -> new Item(p.rarity(Rarity.RARE)));
    /** Le Pikoium (spec 9.3) : seulement pour les pieces de fin de jeu (cellule, stabilisateurs, usine) ; ni outil, ni armure. */
    public static final DeferredItem<Item> PIKOIUM_INGOT = ITEMS.registerItem("pikoium_ingot", p -> new Item(p.rarity(Rarity.EPIC)));
    /** la cellule de Pikoium, combustible du Reacteur Stellaire de Piko (x4). */
    public static final DeferredItem<Item> PIKOIUM_CELL = ITEMS.registerItem("pikoium_cell", p -> new Item(p.rarity(Rarity.EPIC)));
    /** Les dechets : une synthese ratee rend un dechet de matiere (de la matiere instable sous 40 de stabilite, qui ne s'empile
     * pas) ; un sequencage rate rend un dechet d'ADN. Le recycleur les reprend. */
    public static final DeferredItem<Item> MATTER_WASTE = ITEMS.registerSimpleItem("matter_waste");
    public static final DeferredItem<Item> DNA_WASTE = ITEMS.registerSimpleItem("dna_waste");
    public static final DeferredItem<Item> UNSTABLE_MATTER = ITEMS.registerItem("unstable_matter", p -> new Item(p.stacksTo(1)));

    /** Les modules : des cartouches rangees dans une baie a modules (ModuleBayBlock). */
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> SPEED_MODULE = module("speed_module",
            fr.pikofarm.machine.module.ModuleKind.SPEED);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> EFFICIENCY_MODULE = module("efficiency_module",
            fr.pikofarm.machine.module.ModuleKind.EFFICIENCY);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> CONDENSER_MODULE = module("condenser_module",
            fr.pikofarm.machine.module.ModuleKind.CONDENSER);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> PRECISION_MODULE = module("precision_module",
            fr.pikofarm.machine.module.ModuleKind.PRECISION);

    private FarmItems() {}

    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> PRESSURE_MODULE = module("pressure_module",
            fr.pikofarm.machine.module.ModuleKind.PRESSURE);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> STABILITY_MODULE = module("stability_module",
            fr.pikofarm.machine.module.ModuleKind.STABILITY);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> REDSTONE_MODULE = module("redstone_module",
            fr.pikofarm.machine.module.ModuleKind.REDSTONE);
    /** Les modules le quantique ouvre le rang III au spectrometre, le rendement donne une ressource de plus au synthetiseur. */
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> QUANTUM_MODULE = module("quantum_module",
            fr.pikofarm.machine.module.ModuleKind.QUANTUM);
    public static final DeferredItem<fr.pikofarm.machine.module.ModuleItem> YIELD_MODULE = module("yield_module",
            fr.pikofarm.machine.module.ModuleKind.YIELD);

    private static DeferredItem<fr.pikofarm.machine.module.ModuleItem> module(String name, fr.pikofarm.machine.module.ModuleKind kind) {
        return ITEMS.registerItem(name, properties -> new fr.pikofarm.machine.module.ModuleItem(kind, properties));
    }

    private static DeferredItem<DnaDiskItem> disk(int capacity, Rarity rarity) {
        return ITEMS.registerItem("dna_disk_" + capacity, properties -> new DnaDiskItem(capacity, properties.rarity(rarity)));
    }
}
