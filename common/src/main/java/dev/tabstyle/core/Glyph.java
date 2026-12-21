package dev.tabstyle.core;

/** One visible character with everything needed to draw it. */
public final class Glyph {
    private final String text;
    private final int rgb;
    private final boolean bold;
    private final boolean italic;
    private final boolean underline;
    private final boolean strikethrough;
    private final boolean obfuscated;
    private final NameStyle.Typeface typeface;

    public Glyph(String text, int rgb, boolean bold, boolean italic, boolean underline, boolean strikethrough,
                 boolean obfuscated, NameStyle.Typeface typeface) {
        this.text = text;
        this.rgb = rgb;
        this.bold = bold;
        this.italic = italic;
        this.underline = underline;
        this.strikethrough = strikethrough;
        this.obfuscated = obfuscated;
        this.typeface = typeface;
    }

    public String text() {
        return text;
    }

    public int rgb() {
        return rgb;
    }

    public boolean bold() {
        return bold;
    }

    public boolean italic() {
        return italic;
    }

    public boolean underline() {
        return underline;
    }

    public boolean strikethrough() {
        return strikethrough;
    }

    public boolean obfuscated() {
        return obfuscated;
    }

    public NameStyle.Typeface typeface() {
        return typeface;
    }

    public boolean sameLook(Glyph o) {
        return rgb == o.rgb && bold == o.bold && italic == o.italic && underline == o.underline
                && strikethrough == o.strikethrough && obfuscated == o.obfuscated && typeface == o.typeface;
    }

    public Glyph withColor(int color) {
        return new Glyph(text, color, bold, italic, underline, strikethrough, obfuscated, typeface);
    }
}
