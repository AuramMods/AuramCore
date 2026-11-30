package art.arcane.auram.client.menu;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;
import net.joefoxe.hexerei.data.books.BookEntries;
import net.joefoxe.hexerei.data.books.BookManager;
import net.joefoxe.hexerei.data.books.BookPage;
import net.joefoxe.hexerei.data.books.HexereiBookItem;
import net.joefoxe.hexerei.item.custom.HexereiBookItemRenderer;
import net.joefoxe.hexerei.tileentity.BookOfShadowsAltarTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

/** Displays Hexerei's altar-only guide from a local copy of the carried book. */
final class HexereiBookScreen extends Screen {
    private final ItemStack book;
    private final BookEntries entries;
    private final ReaderRenderer renderer;
    private int chapter;
    private int page;
    private Button previous;
    private Button next;

    static boolean open(Minecraft client, ItemStack stack) {
        if (!(stack.getItem() instanceof HexereiBookItem)) return false;
        var entries = BookManager.getBookEntries();
        if (entries == null || entries.chapterList.isEmpty()) return false;
        client.setScreen(new HexereiBookScreen(stack, entries));
        return true;
    }

    private HexereiBookScreen(ItemStack stack, BookEntries entries) {
        super(stack.getHoverName());
        this.entries = entries;
        book = stack.copy();
        renderer = new ReaderRenderer();
        var tag = book.getOrCreateTag();
        chapter = Mth.clamp(tag.getInt("chapter"), 0, entries.chapterList.size() - 1);
        page = Mth.clamp(tag.getInt("page"), 0, lastPage(chapter));
        page -= page % 2;
        tag.putBoolean("opened", true);
    }

    @Override
    protected void init() {
        int chapters = entries.chapterList.size();
        int buttonWidth = Math.min(90, (width - 20) / chapters);
        int start = (width - chapters * buttonWidth) / 2;
        for (int index = 0; index < chapters; index++) {
            int destination = index;
            var name = Component.translatable(entries.chapterList.get(index).name);
            addRenderableWidget(Button.builder(name, button -> show(destination, 0))
                    .bounds(start + index * buttonWidth, 31, buttonWidth - 2, 20).build());
        }
        previous = addRenderableWidget(Button.builder(Component.translatable("gui.auram.menu.book_previous"),
                button -> turn(-1)).bounds(width / 2 - 142, height - 30, 88, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), button -> onClose())
                .bounds(width / 2 - 44, height - 30, 88, 20).build());
        next = addRenderableWidget(Button.builder(Component.translatable("gui.auram.menu.book_next"),
                button -> turn(1)).bounds(width / 2 + 54, height - 30, 88, 20).build());
        show(chapter, page);
    }

    private void show(int chapter, int page) {
        this.chapter = chapter;
        this.page = page;
        var tag = book.getOrCreateTag();
        tag.putInt("chapter", chapter);
        tag.putInt("page", page);
        previous.active = chapter > 0 || page > 0;
        next.active = chapter + 1 < entries.chapterList.size() || page < lastPage(chapter);
    }

    private int lastPage(int chapter) {
        return Math.max(0, (entries.chapterList.get(chapter).pages.size() - 1) / 2 * 2);
    }

    private void turn(int direction) {
        if (direction < 0 && previous.active) {
            if (page > 0) show(chapter, page - 2);
            else show(chapter - 1, lastPage(chapter - 1));
        } else if (direction > 0 && next.active) {
            if (page < lastPage(chapter)) show(chapter, page + 2);
            else show(chapter + 1, 0);
        }
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) {
            turn(-1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            turn(1);
            return true;
        }
        return super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 13, 0xFFFFFF);
        graphics.flush();
        var pose = graphics.pose();
        float scale = Math.min((width - 48) / 1.22F, (height - 120) / 0.82F);
        Lighting.setupFor3DItems();
        pose.pushPose();
        pose.translate(width * 0.5, height * 0.5 + 9, 260);
        pose.scale(scale, scale, scale);
        // The native item renderer lays the open book along Minecraft's world axes.
        pose.mulPose(Axis.YP.rotationDegrees(180));
        pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.translate(-0.48, -1.125, -0.5);
        renderer.renderBook(book, pose, graphics.bufferSource());
        pose.popPose();
        super.render(graphics, mouseX, mouseY, delta);
    }

    private static final class ReaderRenderer extends HexereiBookItemRenderer {
        private BookOfShadowsAltarTile openBook;
        private boolean loggedError;

        @Override
        public void drawPages(BookOfShadowsAltarTile tile, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay, boolean isItem, ItemDisplayContext context, float partialTick) {
            openBook = tile;
        }

        @Override
        public void drawPage(BookPage page, BookOfShadowsAltarTile tile, PoseStack pose, MultiBufferSource buffers,
                             int light, int overlay, PageOn side, boolean isItem, ItemDisplayContext context,
                             int pageNumber) throws CommandSyntaxException {
            // Draw the active content on the outward faces of the flat preview.
            if (side == PageOn.LEFT_PAGE) {
                super.drawPage(page, tile, pose, buffers, light, overlay, PageOn.RIGHT_PAGE_UNDER, isItem, context, pageNumber);
            } else if (side == PageOn.RIGHT_PAGE) {
                super.drawPage(page, tile, pose, buffers, light, overlay, PageOn.LEFT_PAGE_UNDER, isItem, context, pageNumber);
            }
        }

        void renderBook(ItemStack book, PoseStack pose, MultiBufferSource.BufferSource buffers) {
            openBook = null;
            renderByItem(book, ItemDisplayContext.NONE, pose, buffers,
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            buffers.endBatch();
            if (openBook == null) return;

            // Ink and illustrations sit above the book model in the orthographic view.
            pose.pushPose();
            pose.translate(0, 0.3, 0);
            try {
                super.drawPages(openBook, pose, buffers, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY,
                        true, ItemDisplayContext.NONE, 0);
            } catch (CommandSyntaxException error) {
                if (!loggedError) {
                    LogUtils.getLogger().warn("Could not draw the Hexerei guide page", error);
                    loggedError = true;
                }
            } finally {
                buffers.endBatch();
                pose.popPose();
                openBook = null;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
