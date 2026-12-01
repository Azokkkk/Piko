package fr.pikofarm.test;

import fr.pikofarm.PikoFarm;
import fr.pikofarm.dna.Dna;
import fr.pikofarm.dna.DnaDiskContents;
import fr.pikofarm.dna.DnaDiskItem;
import fr.pikofarm.dna.DnaVialItem;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PikoFarm.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DnaGameTests {
    private DnaGameTests() {}

    @GameTest(template = "empty")
    public static void dnaDiskSurvivesSaveAndLoad(GameTestHelper helper) {
        ItemStack disk = new ItemStack(FarmItems.DNA_DISK_256.get());
        List<Dna> entries = List.of(new Dna(PikoFarm.id("iron"), 62), new Dna(PikoFarm.id("diamond"), 97));
        disk.set(FarmComponents.DNA_DISK.get(), new DnaDiskContents(entries));
        var ops = helper.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE);
        Tag saved = ItemStack.CODEC.encodeStart(ops, disk).getOrThrow();
        ItemStack loaded = ItemStack.CODEC.parse(ops, saved).getOrThrow();
        helper.assertTrue(loaded.is(FarmItems.DNA_DISK_256.get()), "le disque doit revenir");
        helper.assertValueEqual(DnaDiskItem.contents(loaded).entries(), entries, "les signatures du disque");
        helper.assertValueEqual(((DnaDiskItem) loaded.getItem()).capacity(), 256, "la capacite du disque");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void vialTooltipNamesResourceAndQuality(GameTestHelper helper) {
        ItemStack vial = DnaVialItem.of(new Dna(PikoFarm.id("iron"), 62));
        helper.assertValueEqual(DnaVialItem.dna(vial).orElseThrow(), new Dna(PikoFarm.id("iron"), 62), "l'ADN de la fiole");
        helper.assertValueEqual(vial.getMaxStackSize(), 1, "une fiole par case");
        List<Component> lines = new ArrayList<>();
        vial.getItem().appendHoverText(vial, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
        helper.assertFalse(lines.isEmpty(), "la fiole doit avoir une infobulle");
        if (!(lines.get(0).getContents() instanceof TranslatableContents info) || !info.getKey().equals("item.pikofarm.dna_vial.info")) {
            helper.fail("premiere ligne inattendue : " + lines.get(0));
            return;
        }
        String name = info.getArgs()[0] instanceof Component c ? c.getString() : String.valueOf(info.getArgs()[0]);
        helper.assertTrue(name.contains("Iron") || name.contains("Fer") || name.contains("iron"), "la ligne doit nommer le fer : " + name);
        helper.assertValueEqual(info.getArgs()[1], 62, "la qualite");
        helper.assertTrue(DnaVialItem.dna(new ItemStack(FarmItems.DNA_VIAL.get())).isEmpty(), "une fiole sans composant n'a pas d'ADN");
        helper.succeed();
    }

    /** un ADN (sans drapeaux) se relit non stabilise et non optimise, et un ADN sans drapeau s'ecrit comme au lot 1. */
    @GameTest(template = "empty")
    public static void lotOneDnaReadsWithoutFlags(GameTestHelper helper) {
        CompoundTag old = new CompoundTag();
        old.putString("resource", "pikofarm:iron");
        old.putInt("quality", 62);
        Dna read = Dna.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertValueEqual(read, new Dna(PikoFarm.id("iron"), 62), "l'ADN du lot 1");
        helper.assertFalse(read.stabilised() || read.optimised(), "sans drapeaux");
        Tag written = Dna.CODEC.encodeStart(NbtOps.INSTANCE, new Dna(PikoFarm.id("iron"), 62)).getOrThrow();
        helper.assertValueEqual(written, old, "un ADN sans drapeau s'ecrit comme au lot 1");
        Dna flagged = new Dna(PikoFarm.id("iron"), 62, true, true);
        Dna back = Dna.CODEC.parse(NbtOps.INSTANCE, Dna.CODEC.encodeStart(NbtOps.INSTANCE, flagged).getOrThrow()).getOrThrow();
        helper.assertValueEqual(back, flagged, "les drapeaux relus");
        helper.assertFalse(flagged.equals(new Dna(PikoFarm.id("iron"), 62)), "un drapeau fait une autre signature");
        helper.succeed();
    }

    /** la meilleure copie se classe par qualite, puis stabilise, puis optimise. */
    @GameTest(template = "empty")
    public static void betterRanksQualityThenFlags(GameTestHelper helper) {
        Dna plain = new Dna(PikoFarm.id("iron"), 80);
        Dna optimised = new Dna(PikoFarm.id("iron"), 80, false, true);
        Dna stabilised = new Dna(PikoFarm.id("iron"), 80, true, false);
        Dna higher = new Dna(PikoFarm.id("iron"), 81);
        helper.assertValueEqual(Dna.better(plain, optimised), optimised, "optimise bat rien");
        helper.assertValueEqual(Dna.better(optimised, stabilised), stabilised, "stabilise bat optimise");
        helper.assertValueEqual(Dna.better(new Dna(PikoFarm.id("iron"), 80, true, true), stabilised), new Dna(PikoFarm.id("iron"), 80, true, true),
                "les deux battent un seul");
        helper.assertValueEqual(Dna.better(stabilised, higher), higher, "la qualite d'abord");
        helper.succeed();
    }

    /** L'infobulle de la fiole dit ses drapeaux. */
    @GameTest(template = "empty")
    public static void vialTooltipShowsFlags(GameTestHelper helper) {
        ItemStack vial = DnaVialItem.of(new Dna(PikoFarm.id("iron"), 62, true, true));
        List<Component> lines = new ArrayList<>();
        vial.getItem().appendHoverText(vial, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
        List<String> keys = lines.stream().map(Component::getContents).filter(c -> c instanceof TranslatableContents)
                .map(c -> ((TranslatableContents) c).getKey()).toList();
        helper.assertTrue(keys.contains("item.pikofarm.dna_vial.stabilised") && keys.contains("item.pikofarm.dna_vial.optimised"),
                "les deux drapeaux dans l'infobulle : " + keys);
        helper.succeed();
    }

    /** les variantes ont leur definition (sans entrees), mais aucun objet ne les donne au spectrometre. */
    @GameTest(template = "empty")
    public static void variantsAreNotAnalysable(GameTestHelper helper) {
        fr.pikofarm.resource.ResourceCatalog catalog = fr.pikofarm.resource.ResourceCatalog.get();
        var reinforced = catalog.definition(fr.pikofarm.datagen.FarmResources.REINFORCED_IRON).orElse(null);
        helper.assertTrue(reinforced != null && reinforced.inputs().isEmpty() && reinforced.bonusEvery().equals(java.util.Optional.of(2))
                && reinforced.rank() == 1 && reinforced.stability() == 95, "le fer renforce : " + reinforced);
        helper.assertTrue(catalog.product(fr.pikofarm.datagen.FarmResources.REINFORCED_IRON).is(net.minecraft.world.item.Items.IRON_INGOT),
                "il rend du fer");
        var synthetic = catalog.definition(fr.pikofarm.datagen.FarmResources.SYNTHETIC_DIAMOND).orElse(null);
        helper.assertTrue(synthetic != null && synthetic.inputs().isEmpty() && synthetic.rank() == 2 && synthetic.stability() == 85
                && synthetic.requiredModule().equals(java.util.Optional.of(fr.pikofarm.datagen.FarmResources.PRESSURE)), "le diamant synthetique : " + synthetic);
        for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            var id = catalog.forItem(new ItemStack(item)).orElse(null);
            helper.assertFalse(fr.pikofarm.datagen.FarmResources.REINFORCED_IRON.equals(id) || fr.pikofarm.datagen.FarmResources.SYNTHETIC_DIAMOND.equals(id),
                    "un objet donne une variante : " + item);
        }
        helper.succeed();
    }

    /** R54 et l'infobulle et le nom au terminal disent « fusionne » ; une variante a son propre nom, pas celui du fer. */
    @GameTest(template = "empty")
    public static void fusedAndVariantNames(GameTestHelper helper) {
        Dna fused = new Dna(PikoFarm.id("steel"), 70).withFused();
        ItemStack vial = DnaVialItem.of(fused);
        List<Component> lines = new ArrayList<>();
        vial.getItem().appendHoverText(vial, Item.TooltipContext.of(helper.getLevel()), lines, TooltipFlag.NORMAL);
        helper.assertTrue(keys(lines).contains("item.pikofarm.dna_vial.fused"), "le drapeau dans l'infobulle : " + keys(lines));
        Component name = fr.pikofarm.registry.FarmKinds.DNA.get().name(fused);
        helper.assertTrue(keys(name.getSiblings()).contains("resource.pikofarm.dna.fused"), "le suffixe au terminal : " + name.getSiblings());
        Component variant = fr.pikofarm.dna.DnaKind.resourceName(fr.pikofarm.datagen.FarmResources.REINFORCED_IRON);
        helper.assertValueEqual(keys(List.of(variant)), List.of("resource.pikofarm.reinforced_iron"), "le nom du fer renforce");
        helper.assertFalse(keys(List.of(fr.pikofarm.dna.DnaKind.resourceName(PikoFarm.id("iron")))).contains("resource.pikofarm.iron"),
                "le fer garde le nom de son lingot");
        helper.succeed();
    }

    private static List<String> keys(List<Component> lines) {
        return lines.stream().map(Component::getContents).filter(c -> c instanceof TranslatableContents)
                .map(c -> ((TranslatableContents) c).getKey()).toList();
    }
}
