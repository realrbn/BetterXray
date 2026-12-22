package dev.betterxray.gui;

import dev.betterxray.compat.Mc;
import dev.betterxray.config.MobEspGroup;
import dev.betterxray.config.XRayConfig;
import dev.betterxray.config.XRayConfigManager;
import dev.betterxray.render.MobEspRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * ESP settings of either one {@link MobEspGroup} (defaults for all its mobs), one mob type or one
 * dropped item. A mob's enable switch, style and color can each follow its group
 * ("Group (…)") or override it; an item follows the dropped-item entity ("Item (…)") the same way.
 */
public final class MobEspSettingsScreen extends PanelScreen {
    private final Screen parent;
    private final MobEspGroup group;
    /** Entity (or item) registry ID, or {@code null} when this screen edits the group itself. */
    private final String id;
    /** True when {@link #id} is an item ID; its overrides live in {@code itemEsp}. */
    private final boolean item;
    private int titleY;
    private Button colorButton;
    private Button groupColorButton;
    private boolean sliderChanged;

    public MobEspSettingsScreen(Screen parent, EntityType<?> type) {
        super(Component.translatable("screen.betterxray.esp_mob", type.getDescription()));
        this.parent = parent;
        id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
        group = MobEspRenderer.group(type);
        item = false;
    }

    public MobEspSettingsScreen(Screen parent, Item item) {
        super(Component.translatable("screen.betterxray.esp_mob", Component.translatable(item.getDescriptionId())));
        this.parent = parent;
        id = MobEspRenderer.itemId(item);
        group = MobEspGroup.OBJECTS;
        this.item = true;
    }

    public MobEspSettingsScreen(Screen parent, MobEspGroup group) {
        super(Component.translatable("screen.betterxray.esp_group", Component.translatable(group.translationKey())));
        this.parent = parent;
        this.group = group;
        id = null;
        item = false;
    }

    public boolean editsGroup() { return id == null; }
    public boolean editsItem() { return item; }

    private static XRayConfig config() { return XRayConfigManager.get(); }
    private XRayConfig.MobEspGroupSettings groupSettings() { return config().espGroup(group); }
    private Map<String, XRayConfig.MobEspSettings> overrides() { return item ? config().itemEsp : config().mobEsp; }
    /** The mob's or item's override entry, created on first change and removed again when empty. */
    private XRayConfig.MobEspSettings own() {
        return overrides().computeIfAbsent(id, ignored -> new XRayConfig.MobEspSettings());
    }
    private XRayConfig.MobEspSettings ownOrNull() { return overrides().get(id); }
    private void changed() {
        if (id != null) {
            var own = ownOrNull();
            if (own != null && own.isEmpty()) overrides().remove(id);
        }
        XRayConfigManager.save();
        sliderChanged = false;
    }

    /** The settings shown: the group's own, or the mob's or item's after inheritance. */
    private XRayConfig.EffectiveEsp effective() {
        return id == null ? config().groupEsp(group) : item ? config().effectiveItemEsp(id) : config().effectiveEsp(id, group);
    }
    private boolean enabled() { return effective().enabled(); }
    private XRayConfig.EspStyle style() { return effective().style(); }
    private int color() { return effective().color(); }
    private boolean tracer() { return effective().tracer(); }
    /** What an override falls back to: the group for a mob, the dropped-item entity for an item. */
    private XRayConfig.EffectiveEsp fallback() { return config().inheritedEsp(group, item); }
    /** True when a mob or item has no own value for this setting and follows its fallback. */
    private boolean inherits(Function<XRayConfig.MobEspSettings, Object> setting) {
        if (id == null) return false;
        var own = ownOrNull();
        return own == null || setting.apply(own) == null;
    }

    public static Component enabledLabel(boolean enabled) {
        return Component.translatable("option.betterxray.esp_enabled", yesNo(enabled));
    }
    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "option.betterxray.yes" : "option.betterxray.no");
    }
    private Component inherited(Component value) {
        return Component.translatable(item ? "option.betterxray.esp_inherit_item" : "option.betterxray.esp_inherit", value);
    }
    private static Component styleName(XRayConfig.EspStyle style) {
        return Component.translatable(style == XRayConfig.EspStyle.BOX ? "option.betterxray.esp_box" : "option.betterxray.esp_outline");
    }

    private Component enabledButtonLabel() {
        return Component.translatable("option.betterxray.esp_enabled", inherits(own -> own.enabled) ? inherited(yesNo(enabled())) : yesNo(enabled()));
    }
    private Component styleLabel() {
        return Component.translatable("option.betterxray.esp_style", inherits(own -> own.style) ? inherited(styleName(style())) : styleName(style()));
    }
    private Component tracerLabel() {
        return Component.translatable("option.betterxray.esp_tracer", inherits(own -> own.tracer) ? inherited(yesNo(tracer())) : yesNo(tracer()));
    }
    private static Component nameLabel() {
        return Component.translatable("option.betterxray.esp_player_name", yesNo(config().playerEspName));
    }
    private static Component healthLabel() {
        return Component.translatable("option.betterxray.esp_player_health",
            Component.translatable("option.betterxray.esp_health." + config().playerEspHealth.name().toLowerCase(Locale.ROOT)));
    }
    private Component colorLabel() {
        return Component.translatable("option.betterxray.esp_color", inherits(own -> own.color) ? inherited(Labels.colorName(color())) : Labels.colorName(color()));
    }

    /** Mob overrides of this group's registered mobs (unknown IDs of absent mods are left alone). */
    private Set<String> groupMobIds() {
        Set<String> ids = new HashSet<>();
        for (var type : BuiltInRegistries.ENTITY_TYPE)
            if (MobEspRenderer.isEspType(type) && MobEspRenderer.group(type) == group) ids.add(MobEspRenderer.id(type));
        return ids;
    }
    private int overrideCount() {
        Set<String> ids = groupMobIds();
        int count = 0;
        for (var entry : config().mobEsp.entrySet()) if (ids.contains(entry.getKey()) && !entry.getValue().isEmpty()) count++;
        return count;
    }

    @Override protected void init() { titleY = initColorControls(this::buildControls); }

    private GuiLayout.Panel buildControls(int width, GuiLayout metrics) {
        var panel = new GuiLayout.Panel(width);
        int y = 0;
        if (item) {
            var itemLink = Button.builder(Component.translatable("button.betterxray.esp_item_link"),
                b -> Mc.setScreen(minecraft, new MobEspSettingsScreen(this, Mc.entityType(XRayConfig.ITEM_ENTITY)))).build();
            itemLink.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_item_link")));
            y = GuiLayout.row(0, y, width, itemLink) + metrics.rowGap;
            panel.add(itemLink);
        } else if (id != null) {
            var groupLink = Button.builder(Component.translatable("button.betterxray.esp_group_link", Component.translatable(group.translationKey())),
                b -> Mc.setScreen(minecraft, new MobEspSettingsScreen(this, group))).build();
            groupLink.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_group_link")));
            y = GuiLayout.row(0, y, width, groupLink) + metrics.rowGap;
            panel.add(groupLink);
        }
        String inheritTooltip = item ? "tooltip.betterxray.esp_item_inherit" : "tooltip.betterxray.esp_mob_inherit";
        var enabled = GuiLayout.cycleButton(this::enabledButtonLabel, this::cycleEnabled).build();
        var style = GuiLayout.cycleButton(this::styleLabel, this::cycleStyle).build();
        if (id == null) enabled.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_group_enabled")));
        else {
            enabled.setTooltip(Tooltip.create(Component.translatable(inheritTooltip)));
            style.setTooltip(Tooltip.create(Component.translatable(inheritTooltip)));
        }
        colorButton = Button.builder(colorLabel(), b -> {
            setColor(Labels.nextColor(color()));
            rebuildWidgets();
        }).build();
        colorButton.setTooltip(Tooltip.create(Component.translatable("option.betterxray.esp_color_hint")));
        y = GuiLayout.row(0, y, width, enabled) + metrics.rowGap;
        y = GuiLayout.row(0, y, width, style) + metrics.rowGap;
        panel.add(enabled); panel.add(style);
        var tracer = GuiLayout.cycleButton(this::tracerLabel, this::cycleTracer).build();
        tracer.setTooltip(Tooltip.create(Component.translatable(id == null
            ? "tooltip.betterxray.esp_group_tracer" : inheritTooltip)));
        y = GuiLayout.row(0, y, width, tracer) + metrics.rowGap;
        panel.add(tracer);
        if (group == MobEspGroup.PLAYERS) {
            // Name and health labels apply to all players (group screen and player screen alike).
            var name = GuiLayout.cycleButton(MobEspSettingsScreen::nameLabel, () -> {
                config().playerEspName = !config().playerEspName;
                changed();
            }).build();
            name.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_player_name")));
            var health = GuiLayout.cycleButton(MobEspSettingsScreen::healthLabel, () -> {
                config().playerEspHealth = config().playerEspHealth.next();
                changed();
            }).build();
            health.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_player_health")));
            y = GuiLayout.row(0, y, width, name, health) + metrics.rowGap;
            panel.add(name); panel.add(health);
        }
        if (id != null) {
            groupColorButton = Button.builder(Component.translatable(item
                ? "button.betterxray.esp_use_item_color" : "button.betterxray.esp_use_group_color"), b -> {
                var own = ownOrNull();
                if (own != null) own.color = null;
                changed();
                rebuildWidgets();
            }).build();
            groupColorButton.active = !inherits(own -> own.color);
            y = GuiLayout.row(0, y, width, colorButton, groupColorButton) + metrics.rowGap;
            panel.add(colorButton); panel.add(groupColorButton);
        } else {
            y = GuiLayout.row(0, y, width, colorButton) + metrics.rowGap;
            panel.add(colorButton);
        }
        for (int channel = 0; channel < 3; channel++) {
            var slider = new ColorSlider(width, channel, this::color, value -> {
                putColor(value);
                sliderChanged = true;
                if (colorButton != null) colorButton.setMessage(colorLabel());
                if (groupColorButton != null) groupColorButton.active = !inherits(own -> own.color);
            });
            y = GuiLayout.row(0, y, width, slider) + metrics.rowGap;
            panel.add(slider);
        }
        panel.add(colorPreview(y, width, "option.betterxray.esp_preview", this::color));
        y += 16;
        if (id == null) {
            int overrides = overrideCount();
            var reset = Button.builder(Component.translatable("button.betterxray.esp_reset_overrides", overrides), b -> {
                Set<String> ids = groupMobIds();
                config().clearEspOverrides(ids::contains);
                changed();
                rebuildWidgets();
            }).build();
            reset.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_reset_overrides")));
            reset.active = overrides > 0;
            GuiLayout.row(0, y + metrics.sectionGap, width, reset);
            panel.add(reset);
        } else if (!item && id.equals(XRayConfig.ITEM_ENTITY)) {
            var pick = Button.builder(Component.translatable("button.betterxray.esp_pick_items"),
                b -> Mc.setScreen(minecraft, MobEspScreen.items(this))).build();
            pick.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_pick_items")));
            y = GuiLayout.row(0, y + metrics.sectionGap, width, pick);
            panel.add(pick);
            int overrides = config().itemEsp.size();
            var reset = Button.builder(Component.translatable("button.betterxray.esp_reset_item_overrides", overrides), b -> {
                config().itemEsp.clear();
                XRayConfigManager.save();
                rebuildWidgets();
            }).build();
            reset.setTooltip(Tooltip.create(Component.translatable("tooltip.betterxray.esp_reset_item_overrides")));
            reset.active = overrides > 0;
            GuiLayout.row(0, y + metrics.sectionGap, width, reset);
            panel.add(reset);
        }
        return panel;
    }

    /** Override cycle of a mob or item: Group → opposite of the group → same as the group (explicit) → Group. */
    private static Boolean cycle(Boolean own, boolean fallback) {
        return own == null ? Boolean.valueOf(!fallback) : own != fallback ? Boolean.valueOf(fallback) : null;
    }

    /** Group: on/off. Mob or item: {@link #cycle}. */
    private void cycleEnabled() {
        if (id == null) groupSettings().enabled = !groupSettings().enabled;
        else own().enabled = cycle(own().enabled, fallback().enabled());
        changed();
    }

    private void cycleTracer() {
        if (id == null) groupSettings().tracer = !groupSettings().tracer;
        else own().tracer = cycle(own().tracer, fallback().tracer());
        changed();
    }

    private void cycleStyle() {
        if (id == null) groupSettings().style = other(groupSettings().style);
        else {
            var own = own();
            var groupValue = fallback().style();
            own.style = own.style == null ? other(groupValue) : own.style != groupValue ? groupValue : null;
        }
        changed();
    }

    private static XRayConfig.EspStyle other(XRayConfig.EspStyle style) {
        return style == XRayConfig.EspStyle.BOX ? XRayConfig.EspStyle.OUTLINE : XRayConfig.EspStyle.BOX;
    }

    private void setColor(int color) {
        putColor(color);
        changed();
    }
    /** Without saving, for the sliders; {@link #removed()} saves. */
    private void putColor(int color) {
        if (id == null) groupSettings().color = color | 0xff000000;
        else own().color = color | 0xff000000;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        //? if <1.20.2
        /*renderBackground(g);*/
        super.extractRenderState(g, mx, my, delta);
        GlassTheme.title(g, font, Component.literal(font.plainSubstrByWidth(title.getString(), Math.max(0, width - 16))), width / 2, titleY);
    }
    @Override public void onClose() { Mc.setScreen(minecraft, parent); }
    @Override public void removed() { if (sliderChanged) changed(); }
}
