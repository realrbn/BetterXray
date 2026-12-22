package dev.betterxray.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
//? if >=1.21.11 {
import net.minecraft.client.gui.components.ScrollableLayout;
//?}
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.function.BiFunction;
import java.util.function.IntSupplier;

/** Base of the screens that place a {@link GuiLayout.Panel} and scroll it when it does not fit. */
abstract class PanelScreen extends Screen {
    /** Position and size of a scroll container. */
    record Area(int x, int width, int height) {}

    PanelScreen(Component title) { super(title); }

    /** Adds {@code content} in a scroll container of at most {@code viewport} pixels, centered at {@code top}. */
    final Area addScrolling(GuiLayout.Panel content, int viewport, int top) {
        //? if >=1.21.11 {
        var scroll = new ScrollableLayout(minecraft, content, viewport);
        // 1.21.11's constructor does not keep the max height; arrangeElements() would collapse the viewport to 0.
        //? if <26.1
        /*scroll.setMaxHeight(viewport);*/
        scroll.arrangeElements();
        //?} else {
        /*var scroll = new ScrollArea(content, viewport);
        *///?}
        scroll.setPosition((width - scroll.getWidth()) / 2, top);
        //? if >=1.21.11 {
        scroll.visitWidgets(this::addRenderableWidget);
        //?} else {
        /*addRenderableWidget(scroll);
        *///?}
        return new Area(scroll.getX(), scroll.getWidth(), scroll.getHeight());
    }

    /**
     * Init of the two color screens: the controls below the title, scrolled when they do not fit,
     * and Done. {@code controls} builds them for a width. Returns the title position.
     */
    final int initColorControls(BiFunction<Integer, GuiLayout, GuiLayout.Panel> controls) {
        int panelWidth = GuiLayout.contentWidth(width, 310);
        var metrics = GuiLayout.COMPACT;
        var panel = controls.apply(panelWidth, metrics);
        int top = ListScreens.controlsTop(metrics, font);
        int doneY = ListScreens.footerY(metrics, height);
        int space = Math.max(GuiLayout.BUTTON_HEIGHT, doneY - metrics.sectionGap - top);
        if (panel.getHeight() <= space) {
            panel.setPosition((width - panelWidth) / 2, top);
            panel.visitWidgets(this::addRenderableWidget);
        } else {
            addScrolling(controls.apply(Math.max(40, panelWidth - 2 * GuiLayout.SCROLLBAR_RESERVE), metrics), space, top);
        }
        addRenderableWidget(GuiLayout.doneButton(this, doneY, panelWidth));
        return ListScreens.titleY(metrics);
    }

    /** A 16 px bar filled with the current color. */
    static AbstractWidget colorPreview(int y, int width, String key, IntSupplier color) {
        return new AbstractWidget(0, y, width, 16, Component.translatable(key)) {
            @Override protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
                g.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), color.getAsInt());
            }
            @Override protected void updateWidgetNarration(NarrationElementOutput output) { defaultButtonNarrationText(output); }
        };
    }
}
