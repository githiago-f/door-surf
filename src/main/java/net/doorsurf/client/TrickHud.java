package net.doorsurf.client;

import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;

/** Barra de manobras (enche com pontos; cheia = super turbo), carga do ollie e combo atual. */
public final class TrickHud {
    private static final int WIDTH = 102;

    private TrickHud() {
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null || client.options.hudHidden
                || !(client.player.getVehicle() instanceof DoorBoardEntity board)) {
            return;
        }
        TextRenderer font = client.textRenderer;
        int x = (ctx.getScaledWindowWidth() - WIDTH) / 2;
        int y = ctx.getScaledWindowHeight() - 54;

        // Barra de manobras
        int turbo = board.getSuperTurboTicks();
        float fill = turbo > 0 ? turbo / 140f : board.getMeter();
        int color;
        if (turbo > 0) {
            color = (client.player.age / 2) % 2 == 0 ? 0xFFFF55FF : 0xFFFFAA00; // pisca no super turbo
        } else {
            color = 0xFF55FFFF;
        }
        ctx.fill(x - 1, y - 1, x + WIDTH + 1, y + 4, 0xAA000000);
        ctx.fill(x, y, x + Math.round(WIDTH * Math.min(fill, 1f)), y + 3, color);

        Text label = turbo > 0
                ? Text.translatable("message.doorsurf.super_turbo")
                : Text.translatable("hud.doorsurf.trick_meter");
        ctx.drawTextWithShadow(font, label, x, y - 10, 0xFFFFFF);

        int combo = board.getComboCount();
        if (combo > 1) {
            String c = "x" + combo;
            ctx.drawTextWithShadow(font, c, x + WIDTH - font.getWidth(c), y - 10, 0x55FFFF);
        }

        // Calor da prancha de ferro na lava (cheia = derrete)
        int heat = board.getHeat();
        if (board.isIron() && heat > 0) {
            float h = heat / (float) DoorBoardEntity.LAVA_MAX_HEAT;
            int hy = y - 22;
            boolean danger = h > 0.75f;
            int heatColor = danger && (client.player.age / 3) % 2 == 0 ? 0xFFFFFF55 : (h > 0.5f ? 0xFFFF3322 : 0xFFFF8800);
            ctx.fill(x - 1, hy - 1, x + WIDTH + 1, hy + 4, 0xAA000000);
            ctx.fill(x, hy, x + Math.round(WIDTH * Math.min(h, 1f)), hy + 3, heatColor);
            ctx.drawTextWithShadow(font, Text.translatable("hud.doorsurf.heat"), x, hy - 10, danger ? 0xFF5555 : 0xFFAA00);
        }

        // Carga do ollie (enquanto segura Espaço)
        float charge = board.getCharge();
        if (charge > 0f) {
            int cy = y + 6;
            ctx.fill(x - 1, cy - 1, x + WIDTH + 1, cy + 3, 0xAA000000);
            ctx.fill(x, cy, x + Math.round(WIDTH * charge), cy + 2, charge >= 1f ? 0xFF55FF55 : 0xFFFFFF55);
        }
    }
}
