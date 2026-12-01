package fr.piko.api.datagen;

import fr.piko.api.codex.CodexChapter;
import java.util.function.Supplier;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.data.LanguageProvider;

/**
 * Un fournisseur de textes pour les deux langues de Piko, a la maniere de Piko : chaque entree porte son texte francais et anglais,
 * et le meme fournisseur est inscrit deux fois ({@code fr_fr} et {@code en_us}). Un addon en herite et ecrit ses entrees dans
 * {@link #addTranslations()}.
 */
public abstract class PikoLanguageProvider extends LanguageProvider {
    private final boolean french;

    protected PikoLanguageProvider(PackOutput output, String modId, String locale) {
        super(output, modId, locale);
        this.french = locale.equals("fr_fr");
    }

    /** Vrai quand ce fournisseur ecrit {@code fr_fr.json}. */
    protected boolean french() {
        return french;
    }

    /** Une cle et son texte dans les deux langues. */
    protected void key(String key, String fr, String en) {
        add(key, french ? fr : en);
    }

    /** Une cle d'un autre mod qui n'a que son anglais : le texte francais seulement, rien dans en_us.json. */
    protected void frenchOnly(String key, String fr) {
        if (french) {
            add(key, fr);
        }
    }

    /** Le nom d'un objet dans les deux langues. */
    protected void item(Supplier<? extends Item> item, String fr, String en) {
        add(item.get(), french ? fr : en);
    }

    /** Le nom d'un bloc dans les deux langues. */
    protected void block(Supplier<? extends Block> block, String fr, String en) {
        add(block.get(), french ? fr : en);
    }

    /** Le titre et le texte d'un chapitre du Codex (cles {@link CodexChapter#titleKey} et {@link CodexChapter#textKey}). */
    protected void codexChapter(ResourceLocation id, String titleFr, String titleEn, String textFr, String textEn) {
        key(CodexChapter.titleKey(id), titleFr, titleEn);
        key(CodexChapter.textKey(id), textFr, textEn);
    }
}
