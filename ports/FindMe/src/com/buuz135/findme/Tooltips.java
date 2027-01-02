package com.buuz135.findme;

import net.minecraftforge.client.event.RenderTooltipEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

/** What is pointed at where there are no slots, as in JEI's list and recipes. */
public class Tooltips {
    @SubscribeEvent
    public void drawn(RenderTooltipEvent.PostText event) {
        Finder.INSTANCE.tooltip(event.getStack(), event.getX() - 4, event.getY() - 4, event.getWidth() + 8, event.getHeight() + 8);
    }
}
