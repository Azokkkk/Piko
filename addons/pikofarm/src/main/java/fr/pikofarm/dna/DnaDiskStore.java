package fr.pikofarm.dna;

import fr.piko.api.storage.ResourceKind;
import fr.piko.api.storage.ResourceStore;
import fr.pikofarm.PikoFarm;
import fr.pikofarm.registry.FarmComponents;
import fr.pikofarm.registry.FarmKinds;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * Le stockage du reseau pour un disque ADN pose dans un serveur : une entree par matiere, en un exemplaire. Une copie meilleure
 * remplace l'ancienne, qui ressort en fiole par {@code eject} ; une copie qui n'est pas meilleure est refusee. Le contenu vit dans le
 * composant du disque : {@code write} rend la pile changee a l'hote. Sans {@code shared} (la recherche d'extraction manque), le
 * disque ne montre ni ne prend rien. Une matiere deja sur un autre disque du meme serveur ({@code heldElsewhere}) est laissee a ce
 * disque-la : une seule entree par matiere et par serveur. Rien ne leve : une erreur rend 0 ou vide.
 */
public final class DnaDiskStore implements ResourceStore<Dna> {
    private static final AtomicBoolean WARNED = new AtomicBoolean();

    private final Supplier<ItemStack> disk;
    private final Consumer<ItemStack> write;
    private final Consumer<Dna> eject;
    private final BooleanSupplier shared;
    private final Predicate<ResourceLocation> heldElsewhere;
    private final BooleanSupplier ejectRoom;

    public DnaDiskStore(Supplier<ItemStack> disk, Consumer<ItemStack> write, Consumer<Dna> eject, BooleanSupplier ejectRoom,
                        BooleanSupplier shared, Predicate<ResourceLocation> heldElsewhere) {
        this.ejectRoom = ejectRoom;
        this.disk = disk;
        this.write = write;
        this.eject = eject;
        this.shared = shared;
        this.heldElsewhere = heldElsewhere;
    }

    @Override
    public ResourceKind<Dna> kind() {
        return FarmKinds.DNA.get();
    }

    @Override
    public long insert(Dna value, long amount, boolean simulate) {
        try {
            if (value == null || amount <= 0 || !shared.getAsBoolean()) {
                return 0;
            }
            ItemStack stack = disk.get();
            int slots = slots(stack);
            DnaDiskContents contents = DnaDiskItem.contents(stack);
            Optional<Dna> held = contents.find(value.resource());
            if (held.isEmpty() && heldElsewhere.test(value.resource())) {
                return 0;
            }
            if (held.isPresent() ? Dna.better(held.get(), value).equals(held.get()) : contents.size() >= slots) {
                return 0;
            }
            // l'ancienne copie ressort en fiole : sans place pour elle, la meilleure attend (rien ne tombe au sol)
            if (held.isPresent() && !ejectRoom.getAsBoolean()) {
                return 0;
            }
            if (!simulate) {
                ItemStack changed = stack.copy();
                changed.set(FarmComponents.DNA_DISK.get(), contents.with(value));
                write.accept(changed);
                held.ifPresent(eject);
            }
            return 1;
        } catch (RuntimeException e) {
            warn(e);
            return 0;
        }
    }

    @Override
    public long extract(Dna value, long amount, boolean simulate) {
        try {
            if (value == null || amount <= 0 || !shared.getAsBoolean()) {
                return 0;
            }
            ItemStack stack = disk.get();
            DnaDiskContents contents = DnaDiskItem.contents(stack);
            if (slots(stack) == 0 || !contents.entries().contains(value)) {
                return 0;
            }
            if (!simulate) {
                ItemStack changed = stack.copy();
                changed.set(FarmComponents.DNA_DISK.get(), contents.without(value));
                write.accept(changed);
            }
            return 1;
        } catch (RuntimeException e) {
            warn(e);
            return 0;
        }
    }

    @Override
    public Map<Dna, Long> contents() {
        try {
            Map<Dna, Long> out = new LinkedHashMap<>();
            if (shared.getAsBoolean()) {
                ItemStack stack = disk.get();
                if (slots(stack) > 0) {
                    DnaDiskItem.contents(stack).entries().forEach(dna -> out.put(dna, 1L));
                }
            }
            return out;
        } catch (RuntimeException e) {
            warn(e);
            return Map.of();
        }
    }

    @Override
    public long used() {
        return contents().size();
    }

    @Override
    public long capacity() {
        try {
            return shared.getAsBoolean() ? slots(disk.get()) : 0;
        } catch (RuntimeException e) {
            warn(e);
            return 0;
        }
    }

    private static int slots(ItemStack stack) {
        return stack != null && stack.getItem() instanceof DnaDiskItem item ? item.capacity() : 0;
    }

    private static void warn(RuntimeException e) {
        if (WARNED.compareAndSet(false, true)) {
            PikoFarm.LOGGER.warn("PikoFarm : un disque ADN illisible est ignore", e);
        }
    }
}
