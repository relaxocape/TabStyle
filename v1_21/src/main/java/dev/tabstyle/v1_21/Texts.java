package dev.tabstyle.v1_21;

import dev.tabstyle.core.Glyph;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;

import java.util.List;

/** Turns composed characters into Minecraft text. */
final class Texts {
    private static final FontDescription THIN = font("uniform");
    private static final FontDescription ENCHANTED = font("alt");
    private static final FontDescription ILLAGER = font("illageralt");

    private Texts() {
    }

    private static FontDescription font(String path) {
        return new FontDescription.Resource(Identifier.fromNamespaceAndPath("minecraft", path));
    }

    static MutableComponent toComponent(List<Glyph> glyphs) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < glyphs.size(); ) {
            Glyph first = glyphs.get(i);
            StringBuilder text = new StringBuilder();
            while (i < glyphs.size() && glyphs.get(i).sameLook(first)) {
                text.append(glyphs.get(i).text());
                i++;
            }
            out.append(Component.literal(text.toString()).setStyle(style(first)));
        }
        return out;
    }

    private static Style style(Glyph g) {
        Style s = Style.EMPTY.withColor(g.rgb());
        // Set to false on purpose where it is off: the list may wrap the name in a style of its own.
        s = s.withBold(g.bold()).withItalic(g.italic()).withUnderlined(g.underline())
                .withStrikethrough(g.strikethrough()).withObfuscated(g.obfuscated());
        return switch (g.typeface()) {
            case DEFAULT -> s;
            case THIN -> s.withFont(THIN);
            case ENCHANTED -> s.withFont(ENCHANTED);
            case ILLAGER -> s.withFont(ILLAGER);
        };
    }
}
