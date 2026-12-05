package io.github.jammersmurph.morecosmonautics.client;

import net.minecraft.client.gui.GuiGraphics;

/** High-contrast recessed 18px frame around the untouched 16px item area. */
public final class ChartSlotStyle {
    private ChartSlotStyle() {}

    public static void draw(GuiGraphics graphics, int x, int y, boolean medium) {
        int light = medium ? 0xff90cbd4 : 0xff637b90;
        int shadow = medium ? 0xff385a68 : 0xff2b4052;
        graphics.fill(x - 1, y - 1, x + 17, y + 17, shadow);
        graphics.fill(x - 1, y - 1, x + 17, y, light);
        graphics.fill(x - 1, y, x, y + 16, light);
        graphics.fill(x, y, x + 16, y + 16, 0xff182735);
    }
}
