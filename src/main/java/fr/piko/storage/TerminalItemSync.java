package fr.piko.storage;

import fr.piko.api.storage.StoredItem;

import fr.piko.api.storage.StackKey;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * Ce que le client d'un terminal sait du reseau, cote serveur : on ne lui envoie que ce qui a change, en paquets de
 * taille bornee. Un reseau de dizaines de milliers de types arrive ainsi en quelques envois au lieu d'un paquet geant
 * qui deconnecterait le joueur.
 */
public final class TerminalItemSync {
    private final Map<StackKey, Long> sent = new HashMap<>();
    private boolean pending;

    /** Reste-t-il des changements que la limite du dernier envoi a laisses pour le suivant ? */
    public boolean pending() {
        return pending;
    }

    /**
     * Les changements depuis le dernier envoi, en au plus {@code maxChunks} paquets d'au plus {@code maxBytes} octets
     * (un objet seul plus gros part quand meme, seul dans son paquet). Une quantite 0 veut dire « retire ».
     */
    public List<List<StoredItem>> next(Map<StackKey, Long> current, ToIntFunction<StoredItem> size, int maxBytes, int maxChunks) {
        List<StoredItem> changes = new ArrayList<>();
        current.forEach((key, count) -> {
            if (!count.equals(sent.get(key))) {
                changes.add(new StoredItem(key.stack(), count));
            }
        });
        for (StackKey key : sent.keySet()) {
            if (!current.containsKey(key)) {
                changes.add(new StoredItem(key.stack(), 0));
            }
        }
        List<List<StoredItem>> chunks = new ArrayList<>();
        List<StoredItem> chunk = new ArrayList<>();
        int bytes = 0;
        int index = 0;
        for (; index < changes.size(); index++) {
            StoredItem change = changes.get(index);
            int cost = size.applyAsInt(change);
            if (!chunk.isEmpty() && bytes + cost > maxBytes) {
                chunks.add(chunk);
                chunk = new ArrayList<>();
                bytes = 0;
                if (chunks.size() == maxChunks) {
                    break;
                }
            }
            chunk.add(change);
            bytes += cost;
        }
        if (!chunk.isEmpty() && chunks.size() < maxChunks) {
            chunks.add(chunk);
        }
        for (List<StoredItem> part : chunks) {
            for (StoredItem change : part) {
                apply(sent, change);
            }
        }
        pending = chunks.stream().mapToInt(List::size).sum() < changes.size();
        return chunks;
    }

    /** Applique des changements a une vue du reseau (celle du client, ou ce que le serveur lui a envoye). */
    public static void apply(Map<StackKey, Long> view, List<StoredItem> changes) {
        for (StoredItem change : changes) {
            apply(view, change);
        }
    }

    private static void apply(Map<StackKey, Long> view, StoredItem change) {
        StackKey key = new StackKey(change.template());
        if (change.count() <= 0) {
            view.remove(key);
        } else {
            view.put(key, change.count());
        }
    }
}
