package local.mcmod.rules.client;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import vazkii.patchouli.client.book.BookEntry;
import vazkii.patchouli.client.book.gui.GuiBookEntry;

public interface HandbookPageLookup {
    ResourceLocation FIELD_GUIDE = ResourceLocation.fromNamespaceAndPath("tfc", "field_guide");

    List<Target> mcmod$exactTargets(String query);

    record Target(ResourceLocation id, Component name, int page) {
        public boolean matches(String query) {
            return id.toString().contains(query) || plainName().toLowerCase(Locale.ROOT).contains(query);
        }

        public boolean matchesAlias(String query) {
            return id.getPath().equalsIgnoreCase(query) || plainName().equalsIgnoreCase(query);
        }

        public int spread() {
            return page / 2;
        }

        public void open(BookEntry entry) {
            var book = entry.getBook();
            book.getContents().openLexiconGui(new GuiBookEntry(book, entry, spread()), true);
        }

        private String plainName() {
            return ChatFormatting.stripFormatting(name.getString());
        }
    }
}
