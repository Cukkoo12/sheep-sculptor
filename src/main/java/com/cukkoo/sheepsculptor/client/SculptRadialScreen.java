package com.cukkoo.sheepsculptor.client;

import com.cukkoo.sheepsculptor.voxel.SculptBrush;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.BuiltBuffer;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;

public class SculptRadialScreen extends Screen {
    private static final float INNER_RADIUS = 50.0F;
    private static final float OUTER_RADIUS = 128.0F;
    private static final float HOVER_OUTER_RADIUS = 136.0F;
    private static final float DEADZONE_RADIUS = 26.0F;
    private static final int SEGMENTS_PER_SLICE = 14;

    private int hoveredIndex = -1;

    public SculptRadialScreen() {
        super(Text.translatable("screen.sheepsculptor.radial.title"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
    }

    @Override
    public void tick() {
        if (this.client == null || this.client.player == null
                || ClientSculptHandler.getActionForStack(this.client.player.getMainHandStack()) == -1) {
            this.close();
            return;
        }
        long window = this.client.getWindow().getHandle();
        if (GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) != GLFW.GLFW_PRESS) {
            confirmAndClose();
        }
    }

    private void confirmAndClose() {
        SculptBrush.SculptShape[] shapes = SculptBrush.SculptShape.values();
        if (this.hoveredIndex >= 0 && this.hoveredIndex < shapes.length) {
            ClientSculptHandler.setShape(shapes[this.hoveredIndex]);
        }
        if (this.client != null && this.client.player != null) {
            SculptBrush.SculptShape s = ClientSculptHandler.getShape();
            this.client.player.sendMessage(
                    Text.translatable(
                            "hud.sheepsculptor.selected",
                            s.getDisplayName().copy().formatted(Formatting.YELLOW),
                            Text.literal(String.valueOf(ClientSculptHandler.getBrushSize())).formatted(Formatting.GREEN),
                            Text.literal(String.valueOf(ClientSculptHandler.getBrushLength())).formatted(Formatting.AQUA)
                    ),
                    true
            );
            this.client.player.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 0.25F, 1.5F);
        }
        this.close();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        int dir = verticalAmount > 0 ? 1 : (verticalAmount < 0 ? -1 : 0);
        if (dir == 0) return false;
        if (Screen.hasShiftDown()) {
            ClientSculptHandler.setBrushLength(ClientSculptHandler.getBrushLength() + dir);
        } else {
            ClientSculptHandler.setBrushSize(ClientSculptHandler.getBrushSize() + dir);
        }
        if (this.client != null && this.client.player != null) {
            this.client.player.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 0.15F, 1.8F);
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            int next = ClientSculptHandler.getBrushSize() + 1;
            if (next > SculptBrush.MAX_SIZE) next = SculptBrush.MIN_SIZE;
            ClientSculptHandler.setBrushSize(next);
            if (this.client != null && this.client.player != null) {
                this.client.player.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 0.15F, 1.7F);
            }
            return true;
        } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) {
            int next = ClientSculptHandler.getBrushLength() + 1;
            if (next > SculptBrush.MAX_LENGTH) next = SculptBrush.MIN_LENGTH;
            ClientSculptHandler.setBrushLength(next);
            if (this.client != null && this.client.player != null) {
                this.client.player.playSound(SoundEvents.ENTITY_SHEEP_SHEAR, 0.15F, 1.9F);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (this.client == null) return;
        long window = this.client.getWindow().getHandle();
        if (GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_MIDDLE) != GLFW.GLFW_PRESS) {
            confirmAndClose();
            return;
        }

        int cx = this.width / 2;
        int cy = this.height / 2;
        SculptBrush.SculptShape[] shapes = SculptBrush.SculptShape.values();
        int count = shapes.length;
        double sliceAngle = (Math.PI * 2.0) / count;

        double dx = mouseX - cx;
        double dy = mouseY - cy;
        double dist = Math.hypot(dx, dy);

        if (dist >= DEADZONE_RADIUS) {
            double angle = Math.atan2(dy, dx) + Math.PI / 2.0 + sliceAngle / 2.0;
            while (angle < 0) angle += Math.PI * 2.0;
            while (angle >= Math.PI * 2.0) angle -= Math.PI * 2.0;
            this.hoveredIndex = (int) (angle / sliceAngle) % count;
        } else {
            this.hoveredIndex = -1;
        }

        Matrix4f matrix = context.getMatrices().peek().getPositionMatrix();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.setShader(GameRenderer::getPositionColorProgram);

        BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLES, VertexFormats.POSITION_COLOR);

        // Center hub
        drawDisc(buffer, matrix, cx, cy, INNER_RADIUS - 3.0F, 36, 18, 20, 26, 220);

        // Radial slices
        SculptBrush.SculptShape activeShape = ClientSculptHandler.getShape();
        double gap = 0.032;
        for (int i = 0; i < count; i++) {
            double start = -Math.PI / 2.0 - sliceAngle / 2.0 + i * sliceAngle + gap;
            double end = start + sliceAngle - gap * 2.0;
            boolean hovered = (i == this.hoveredIndex);
            boolean active = (shapes[i] == activeShape);

            float outR = hovered ? HOVER_OUTER_RADIUS : OUTER_RADIUS;
            int r, g, b, a;
            if (hovered) {
                r = 168; g = 108; b = 18; a = 235;
            } else if (active) {
                r = 76; g = 148; b = 104; a = 210;
            } else {
                r = 26; g = 29; b = 38; a = 195;
            }
            drawArcRing(buffer, matrix, cx, cy, INNER_RADIUS, outR, start, end, SEGMENTS_PER_SLICE, r, g, b, a);
        }

        BuiltBuffer built = buffer.endNullable();
        if (built != null) {
            BufferRenderer.drawWithGlobalProgram(built);
        }

        RenderSystem.enableCull();
        RenderSystem.disableBlend();

        // Slice icons and labels
        for (int i = 0; i < count; i++) {
            double mid = -Math.PI / 2.0 + i * sliceAngle;
            boolean hovered = (i == this.hoveredIndex);
            float midR = (INNER_RADIUS + (hovered ? HOVER_OUTER_RADIUS : OUTER_RADIUS)) * 0.52F;
            int ix = cx + (int) Math.round(Math.cos(mid) * midR);
            int iy = cy + (int) Math.round(Math.sin(mid) * midR);

            drawShapeIcon(context, shapes[i], ix, iy - 6, hovered ? 0xFFFFFFFF : 0xFFD8DCE6);
            drawFittedText(context, shapes[i].getDisplayName(), ix, iy + 6, hovered ? 0xFFFFFFFF : 0xFFD8DCE6, 54.0F, 0.90F);
        }

        // Center hub info
        SculptBrush.SculptShape shown = (this.hoveredIndex >= 0) ? shapes[this.hoveredIndex] : activeShape;
        drawFittedText(context, shown.getDisplayName().copy().formatted(Formatting.YELLOW), cx, cy - 16, 0xFFFFFF, 74.0F, 0.92F);
        drawFittedText(
                context,
                Text.translatable("hud.sheepsculptor.size",
                        Text.literal(String.valueOf(ClientSculptHandler.getBrushSize())).formatted(Formatting.GREEN)),
                cx, cy - 3, 0xFFFFFF, 78.0F, 0.90F
        );
        drawFittedText(
                context,
                Text.translatable("hud.sheepsculptor.length",
                        Text.literal(String.valueOf(ClientSculptHandler.getBrushLength())).formatted(Formatting.AQUA)),
                cx, cy + 9, 0xFFFFFF, 78.0F, 0.90F
        );

        // Bottom hint bar
        Text hint = Text.translatable("hud.sheepsculptor.hint");
        float maxHintW = Math.max(120.0F, this.width - 24.0F);
        int rawHintW = this.textRenderer.getWidth(hint);
        float hintScale = Math.min(1.0F, rawHintW > 0 ? maxHintW / rawHintW : 1.0F);
        int pillW = (int) Math.ceil(rawHintW * hintScale) + 16;
        int hintY = Math.min(this.height - 18, cy + (int) HOVER_OUTER_RADIUS + 14);
        context.fill(cx - pillW / 2, hintY - 4, cx + pillW / 2, hintY + 12, 0xC012141A);
        drawFittedText(context, hint, cx, hintY, 0xFFDADADA, maxHintW, 1.0F);
    }

    private void drawFittedText(DrawContext context, Text text, int centerX, int y, int color, float maxWidth, float baseScale) {
        int rawW = this.textRenderer.getWidth(text);
        float scale = Math.min(baseScale, rawW > 0 ? (maxWidth / rawW) : baseScale);
        context.getMatrices().push();
        context.getMatrices().translate(centerX, y, 0.0F);
        context.getMatrices().scale(scale, scale, 1.0F);
        context.drawCenteredTextWithShadow(this.textRenderer, text, 0, 0, color);
        context.getMatrices().pop();
    }

    private static void drawDisc(
            BufferBuilder buffer, Matrix4f m, float cx, float cy, float radius,
            int segments, int r, int g, int b, int a
    ) {
        double step = (Math.PI * 2.0) / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = i * step;
            double a1 = (i + 1) * step;
            buffer.vertex(m, cx, cy, 0.0F).color(r, g, b, a);
            buffer.vertex(m, cx + (float) Math.cos(a0) * radius, cy + (float) Math.sin(a0) * radius, 0.0F).color(r, g, b, a);
            buffer.vertex(m, cx + (float) Math.cos(a1) * radius, cy + (float) Math.sin(a1) * radius, 0.0F).color(r, g, b, a);
        }
    }

    private static void drawArcRing(
            BufferBuilder buffer, Matrix4f m, float cx, float cy,
            float rIn, float rOut, double startAngle, double endAngle,
            int segments, int r, int g, int b, int a
    ) {
        double step = (endAngle - startAngle) / segments;
        for (int i = 0; i < segments; i++) {
            double a0 = startAngle + i * step;
            double a1 = a0 + step;
            float cos0 = (float) Math.cos(a0), sin0 = (float) Math.sin(a0);
            float cos1 = (float) Math.cos(a1), sin1 = (float) Math.sin(a1);

            float ix0 = cx + cos0 * rIn, iy0 = cy + sin0 * rIn;
            float ox0 = cx + cos0 * rOut, oy0 = cy + sin0 * rOut;
            float ix1 = cx + cos1 * rIn, iy1 = cy + sin1 * rIn;
            float ox1 = cx + cos1 * rOut, oy1 = cy + sin1 * rOut;

            buffer.vertex(m, ix0, iy0, 0.0F).color(r, g, b, a);
            buffer.vertex(m, ox0, oy0, 0.0F).color(r, g, b, a);
            buffer.vertex(m, ox1, oy1, 0.0F).color(r, g, b, a);

            buffer.vertex(m, ix0, iy0, 0.0F).color(r, g, b, a);
            buffer.vertex(m, ox1, oy1, 0.0F).color(r, g, b, a);
            buffer.vertex(m, ix1, iy1, 0.0F).color(r, g, b, a);
        }
    }

    private static void drawShapeIcon(DrawContext ctx, SculptBrush.SculptShape shape, int cx, int cy, int col) {
        switch (shape) {
            case SINGLE -> ctx.fill(cx - 2, cy - 2, cx + 3, cy + 3, col);
            case CUBE -> {
                ctx.fill(cx - 5, cy - 5, cx + 5, cy + 5, col);
                ctx.fill(cx - 3, cy - 3, cx + 3, cy + 3, 0x44000000);
            }
            case SPHERE -> {
                ctx.fill(cx - 3, cy - 5, cx + 4, cy + 6, col);
                ctx.fill(cx - 5, cy - 3, cx + 6, cy + 4, col);
            }
            case LINE_H -> ctx.fill(cx - 7, cy - 2, cx + 8, cy + 2, col);
            case LINE_V -> ctx.fill(cx - 2, cy - 6, cx + 2, cy + 7, col);
            case PLANE -> {
                ctx.fill(cx - 6, cy - 4, cx + 6, cy + 4, col);
                ctx.fill(cx - 4, cy - 2, cx + 4, cy + 2, 0x55000000);
            }
            case TUNNEL -> {
                ctx.fill(cx - 6, cy - 5, cx + 6, cy + 5, col);
                ctx.fill(cx - 3, cy - 2, cx + 3, cy + 2, 0xDD181A20);
            }
            case CROSS -> {
                ctx.fill(cx - 6, cy - 1, cx + 7, cy + 2, col);
                ctx.fill(cx - 1, cy - 6, cx + 2, cy + 7, col);
            }
        }
    }
}