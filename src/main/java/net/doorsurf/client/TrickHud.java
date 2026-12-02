package net.doorsurf.client;

import net.doorsurf.entity.DoorBoardEntity;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
//? if <26.1 {
import net.minecraft.client.gui.GuiGraphics;
//?} else
/*import net.minecraft.client.gui.GuiGraphicsExtractor;*/

/** Barra de manobras (enche com pontos; cheia = super turbo), calor na lava, carga do ollie e combo. */
public final class TrickHud {
    private static final int WIDTH = 102;

    private TrickHud() {
    }

    //? if <26.1 {
    public static void render(GuiGraphics gfx, DeltaTracker deltaTracker) {
    //?} else
    /*public static void render(GuiGraphicsExtractor gfx, DeltaTracker deltaTracker) {*/
        Minecraft client = Minecraft.getInstance();
        //? if <26.2 {
        boolean hidden = client.options.hideGui;
        //?} else
        /*boolean hidden = false; // 26.2+: o próprio HUD já não é desenhado com a interface escondida*/
        if (client.player == null || hidden
                || !(client.player.getVehicle() instanceof DoorBoardEntity board)) {
            return;
        }
        Font font = client.font;
        int x = (gfx.guiWidth() - WIDTH) / 2;
        int y = gfx.guiHeight() - 54;
        int age = client.player.tickCount;

        // Barra de manobras
        int turbo = board.getSuperTurboTicks();
        float fill = turbo > 0 ? turbo / 140f : board.getMeter();
        int color = turbo > 0 ? ((age / 2) % 2 == 0 ? 0xFFFF55FF : 0xFFFFAA00) : 0xFF55FFFF;
        gfx.fill(x - 1, y - 1, x + WIDTH + 1, y + 4, 0xAA000000);
        gfx.fill(x, y, x + Math.round(WIDTH * Math.min(fill, 1f)), y + 3, color);

        Component label = turbo > 0
                ? Component.translatable("message.doorsurf.super_turbo")
                : Component.translatable("hud.doorsurf.trick_meter");
        //? if <26.1 {
        gfx.drawString(font, label, x, y - 10, 0xFFFFFFFF);
        //?} else
        /*gfx.text(font, label, x, y - 10, 0xFFFFFFFF, true);*/

        int combo = board.getComboCount();
        if (combo > 1) {
            Component c = Component.literal("x" + combo);
            //? if <26.1 {
            gfx.drawString(font, c, x + WIDTH - font.width(c), y - 10, 0xFF55FFFF);
            //?} else
            /*gfx.text(font, c, x + WIDTH - font.width(c), y - 10, 0xFF55FFFF, true);*/
        }

        // Calor da prancha de ferro na lava (cheia = derrete)
        int heat = board.getHeat();
        if (board.isIron() && heat > 0) {
            float h = heat / (float) DoorBoardEntity.LAVA_MAX_HEAT;
            int hy = y - 22;
            boolean danger = h > 0.75f;
            int heatColor = danger && (age / 3) % 2 == 0 ? 0xFFFFFF55 : (h > 0.5f ? 0xFFFF3322 : 0xFFFF8800);
            gfx.fill(x - 1, hy - 1, x + WIDTH + 1, hy + 4, 0xAA000000);
            gfx.fill(x, hy, x + Math.round(WIDTH * Math.min(h, 1f)), hy + 3, heatColor);
            Component heatLabel = Component.translatable("hud.doorsurf.heat");
            //? if <26.1 {
            gfx.drawString(font, heatLabel, x, hy - 10, danger ? 0xFFFF5555 : 0xFFFFAA00);
            //?} else
            /*gfx.text(font, heatLabel, x, hy - 10, danger ? 0xFFFF5555 : 0xFFFFAA00, true);*/
        }

        // Carga do ollie (enquanto segura Espaço)
        float charge = board.getCharge();
        if (charge > 0f) {
            int cy = y + 6;
            gfx.fill(x - 1, cy - 1, x + WIDTH + 1, cy + 3, 0xAA000000);
            gfx.fill(x, cy, x + Math.round(WIDTH * charge), cy + 2, charge >= 1f ? 0xFF55FF55 : 0xFFFFFF55);
        }
    }
}
