package dev.tabstyle.v26;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.tabstyle.common.Log;
import dev.tabstyle.common.VanillaHud;
import dev.tabstyle.core.Glyph;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.font.TextRenderable;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.List;

/**
 * Hands a whole name to the game as three things: what lies behind the letters, all letters, and what lies on top.
 * The game compares everything on the screen with everything drawn before to find out what overlaps. A name can have
 * hundreds of pieces, so one by one a full tab list of designs would take many times longer than the rest of the frame.
 */
final class NameBatch implements ModernCanvas {
    private static final Field STATE = field(GuiGraphicsExtractor.class, GuiRenderState.class);
    private static final Field SCISSORS = scissors();
    private static final Field SCISSOR = SCISSORS == null ? null : field(SCISSORS.getType(), Deque.class);
    private static boolean works = STATE != null && SCISSOR != null;
    private static GuiElementRenderState rectangle;

    /**
     * VanillaHUD reads the texts it records and leaves those in a font it does not know to the game. Any such font will
     * do here, since the letters are ready.
     */
    private static final FormattedCharSequence UNKNOWN_FONT = FormattedCharSequence.forward(" ",
            Style.EMPTY.withFont(new FontDescription.Resource(Identifier.fromNamespaceAndPath("tabstyle", "name"))));
    /** Names that VanillaHUD recorded and nobody asked the letters of since. */
    private static int unanswered;
    private static final int TOO_MANY = 500;

    private final GuiGraphicsExtractor graphics;
    private final Font font;
    private final boolean recorded = VanillaHud.recordsText();
    private final List<Font.PreparedText> texts = new ArrayList<>();
    private Quads behind;
    private Quads front;
    private boolean taken;

    private NameBatch(GuiGraphicsExtractor graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    /**
     * Null if this Minecraft version or another mod works differently inside. Then the pieces have to be drawn one by one.
     */
    static NameBatch of(GuiGraphicsExtractor graphics, Font font) {
        return works && (unanswered < TOO_MANY || !VanillaHud.recordsText()) ? new NameBatch(graphics, font) : null;
    }

    @Override
    public void text(Layer layer, List<Glyph> glyphs, float x, float y, int argb, boolean shadow) {
        text(layer, Texts.toComponent(glyphs), x, y, argb, shadow);
    }

    /** The letters of an outline are looked up only once and then drawn in every direction. */
    @Override
    public void copies(Layer layer, List<Glyph> glyphs, float x, float y, float[] offsets, int argb) {
        Font.PreparedText once = font.prepareText(Texts.toComponent(glyphs).getVisualOrderText(), x, y, argb, false, false, 0);
        texts.add(new Outline(once, offsets));
    }

    @Override
    public void text(Layer layer, Component text, float x, float y, int argb, boolean shadow) {
        texts.add(font.prepareText(text.getVisualOrderText(), x, y, argb, shadow, false, 0));
    }

    @Override
    public void fill(Layer layer, int x0, int y0, int x1, int y1, int argb) {
        if (recorded) {
            graphics.fill(x0, y0, x1, y1, argb);
            return;
        }
        fillGradient(layer, x0, y0, x1, y1, argb, argb);
    }

    @Override
    public void fillGradient(Layer layer, int x0, int y0, int x1, int y1, int top, int bottom) {
        if (recorded) {
            graphics.fillGradient(x0, y0, x1, y1, top, bottom); // recorded in the right order, and quickly
        } else if (layer.compareTo(Layer.TEXT) < 0) {
            behind = behind == null ? new Quads() : behind;
            behind.add(x0, y0, x1, y1, top, bottom);
        } else {
            front = front == null ? new Quads() : front;
            front.add(x0, y0, x1, y1, top, bottom);
        }
    }

    /**
     * Draws everything that was collected, or returns false when this Minecraft version cannot take it. The game is told
     * only the height of the letters, not the pixel around them, so that the rows of a list do not count as lying on
     * top of each other.
     */
    boolean finish(int x, int y, int width) {
        ScreenRectangle area = new ScreenRectangle(x - 1, y, width + 2, 8);
        try {
            add(behind, area);
            // The game asks this font for the letters and gets the ones that are ready.
            graphics.text(new Font(null) {
                @Override
                public PreparedText prepareText(FormattedCharSequence text, float x, float y, int color, boolean shadow,
                                                boolean includeEmpty, int background) {
                    taken = true;
                    unanswered = 0;
                    return new Letters(texts, area);
                }

                @Override
                public int width(FormattedCharSequence text) {
                    return 0;
                }
            }, recorded ? UNKNOWN_FONT : FormattedCharSequence.EMPTY, x, y, 0xFFFFFFFF, false);
            if (recorded) {
                // Asked for at the end of the frame.
                if (!taken && ++unanswered == TOO_MANY) {
                    Log.warn("VanillaHUD does not draw the names. They are drawn piece by piece from now on, which is slower", null);
                }
                return true;
            }
            if (!taken) {
                // Another mod kept the text for itself, and to it the text looks empty.
                Log.warn("Another mod draws the text on the screen. Names are drawn piece by piece from now on, which is slower", null);
                works = false;
                return false;
            }
            add(front, area);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            Log.warn("Names are drawn piece by piece from now on, which is slower", e);
            works = false;
            return false;
        }
    }

    private void add(Quads quads, ScreenRectangle area) throws ReflectiveOperationException {
        if (quads != null) {
            ScreenRectangle scissor = (ScreenRectangle) ((Deque<?>) SCISSOR.get(SCISSORS.get(graphics))).peekLast();
            Matrix3x2f pose = new Matrix3x2f(graphics.pose());
            ScreenRectangle bounds = area.transformMaxBounds(pose);
            ((GuiRenderState) STATE.get(graphics)).addGuiElement(
                    shapes(quads, pose, scissor, scissor == null ? bounds : scissor.intersection(bounds)));
        }
    }

    private record Letters(List<Font.PreparedText> texts, ScreenRectangle bounds) implements Font.PreparedText {
        @Override
        public void visit(Font.GlyphVisitor visitor) {
            for (Font.PreparedText text : texts) {
                text.visit(visitor);
            }
        }
    }

    private record Outline(Font.PreparedText once, float[] offsets) implements Font.PreparedText {
        @Override
        public void visit(Font.GlyphVisitor visitor) {
            once.visit(new Font.GlyphVisitor() {
                @Override
                public void acceptGlyph(TextRenderable.Styled glyph) {
                    visitor.acceptEffect(copies(glyph, offsets));
                }

                @Override
                public void acceptEffect(TextRenderable effect) {
                    visitor.acceptEffect(copies(effect, offsets));
                }
            });
        }

        @Override
        public ScreenRectangle bounds() {
            return once.bounds();
        }
    }

    /**
     * One letter in several places. The game takes it for a single one. Everything but the drawing is answered by the
     * letter itself, without naming the game's classes for that: they change between 26.x versions.
     */
    private static TextRenderable copies(TextRenderable once, float[] offsets) {
        return with(TextRenderable.class, once, (method, args) -> {
            if (!method.equals("render")) {
                return null;
            }
            Matrix4fc pose = (Matrix4fc) args[0];
            Matrix4f moved = new Matrix4f();
            for (int i = 0; i < offsets.length; i += 2) {
                once.render(pose.translate(offsets[i], offsets[i + 1], 0, moved), (VertexConsumer) args[1], (int) args[2],
                        (boolean) args[3]);
            }
            return DONE;
        });
    }

    private static final Object DONE = new Object();

    private interface Answers {
        /** The answer to a call, {@link #DONE} if there is none to give, or null to pass the call on. */
        Object to(String method, Object[] args);
    }

    @SuppressWarnings("unchecked")
    private static <T> T with(Class<T> type, T original, Answers answers) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (method.getDeclaringClass() == Object.class) {
                return switch (method.getName()) {
                    case "equals" -> proxy == args[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    default -> "TabStyle";
                };
            }
            Object answer = answers.to(method.getName(), args);
            return answer == null ? method.invoke(original, args) : answer == DONE ? null : answer;
        });
    }

    /** Rectangles as x0, y0, x1, y1, top colour, bottom colour. */
    private static final class Quads {
        int[] data = new int[6 * 32];
        int size;

        void add(int x0, int y0, int x1, int y1, int top, int bottom) {
            if (size == data.length) {
                data = Arrays.copyOf(data, size * 2);
            }
            data[size++] = x0;
            data[size++] = y0;
            data[size++] = x1;
            data[size++] = y1;
            data[size++] = top;
            data[size++] = bottom;
        }
    }

    /** All rectangles as one element. It passes for one of the game's own, which knows how rectangles are drawn. */
    private static GuiElementRenderState shapes(Quads quads, Matrix3x2fc pose, ScreenRectangle scissor, ScreenRectangle bounds) {
        return with(GuiElementRenderState.class, rectangle(), (method, args) -> switch (method) {
            case "buildVertices" -> {
                build((VertexConsumer) args[0], quads, pose);
                yield DONE;
            }
            case "scissorArea" -> scissor == null ? DONE : scissor;
            case "bounds" -> bounds == null ? DONE : bounds;
            default -> null;
        });
    }

    private static void build(VertexConsumer out, Quads quads, Matrix3x2fc pose) {
        int[] d = quads.data;
        for (int i = 0; i < quads.size; i += 6) {
            out.addVertexWith2DPose(pose, d[i], d[i + 1]).setColor(d[i + 4]);
            out.addVertexWith2DPose(pose, d[i], d[i + 3]).setColor(d[i + 5]);
            out.addVertexWith2DPose(pose, d[i + 2], d[i + 3]).setColor(d[i + 5]);
            out.addVertexWith2DPose(pose, d[i + 2], d[i + 1]).setColor(d[i + 4]);
        }
    }

    /** A rectangle as the game makes it, drawn onto a page that is never shown. */
    private static GuiElementRenderState rectangle() {
        if (rectangle == null) {
            GuiRenderState page = new GuiRenderState();
            new GuiGraphicsExtractor(Minecraft.getInstance(), page, 0, 0).fill(0, 0, 1, 1, 0xFFFFFFFF);
            page.forEachElement(element -> rectangle = element, GuiRenderState.TraverseRange.ALL);
        }
        return rectangle;
    }

    /** Found by its type, since names differ between versions. */
    private static Field field(Class<?> owner, Class<?> type) {
        for (Field field : owner.getDeclaredFields()) {
            if (field.getType() == type && !Modifier.isStatic(field.getModifiers())) {
                try {
                    field.setAccessible(true);
                    return field;
                } catch (RuntimeException e) {
                    Log.debug("No access to " + field, e);
                }
            }
        }
        return null;
    }

    /** The game's list of areas that drawing is limited to. */
    private static Field scissors() {
        for (Field field : GuiGraphicsExtractor.class.getDeclaredFields()) {
            if (field.getType().getDeclaringClass() == GuiGraphicsExtractor.class && field(field.getType(), Deque.class) != null) {
                return field(GuiGraphicsExtractor.class, field.getType());
            }
        }
        return null;
    }
}
