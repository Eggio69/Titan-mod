package dev.eggio.titan.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Compact VR control screen with selectable abilities and avatar size controls. */
public final class TitanMenuScreen extends Screen {
    private static final String[] ABILITIES = {"cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer"};
    private static final String[] LABELS = {
            "Клив — взмах вниз", "Разделение — взмах вбок", "Паучья сеть — резкий взмах", "Разрез мира — выпад вперёд", "Снайперская винтовка — нажать триггер", "Тяжёлый молот — удар вниз"
    };
    private double scale = TitanClientSettings.getHeadScale();

    public TitanMenuScreen() { super(Text.literal("Titan control")); }

    @Override
    protected void init() {
        int center = width / 2;
        int top = Math.max(8, height / 2 - 155);
        addDrawableChild(ButtonWidget.builder(Text.literal("Режим: " + modeLabel(TitanClientSettings.getGameMode())),
                b -> {
                    String mode = switch (TitanClientSettings.getGameMode()) {
                        case "normal" -> "classic";
                        case "classic" -> "sukuna";
                        default -> "normal";
                    };
                    TitanClientSettings.setGameMode(mode);
                    sendCommand("titan mode " + mode);
                    clearAndInit();
                }).dimensions(center - 105, top - 25, 210, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Размер −"), b -> changeScale(-0.25))
                .dimensions(center - 105, top, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Размер +"), b -> changeScale(0.25))
                .dimensions(center + 5, top, 100, 20).build());

        for (int i = 0; i < ABILITIES.length; i++) {
            final int index = i;
            final String ability = ABILITIES[i];
            addDrawableChild(ButtonWidget.builder(abilityLabel(index), b -> chooseAbility(ability))
                    .dimensions(center - 215 + (i % 2) * 220, top + 27 + (i / 2) * 22, 210, 20).build());
        }
        addDrawableChild(ButtonWidget.builder(Text.literal(
                        TitanClientSettings.arePlayerHighlightsEnabled() ? "Аура игроков: ВКЛ" : "Аура игроков: ВЫКЛ"),
                b -> {
                    TitanClientSettings.setPlayerHighlightsEnabled(!TitanClientSettings.arePlayerHighlightsEnabled());
                    clearAndInit();
                }).dimensions(center - 105, top + 110, 210, 20).build());
        String shieldMode = currentShieldModeLabel();
        addDrawableChild(ButtonWidget.builder(Text.literal("Щит: " + shieldMode), b -> {
            String next = switch (TitanClientSettings.getShieldMode()) {
                case "off" -> "all";
                case "all" -> "mace";
                default -> "off";
            };
            TitanClientSettings.setShieldMode(next);
            sendCommand("titan shield " + next);
            clearAndInit();
        }).dimensions(center - 105, top + 137, 210, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Полёт: ВКЛ/ВЫКЛ"), b -> {
            sendCommand("titan flight true");
        }).dimensions(center - 105, top + 162, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Выключить полёт"), b -> {
            sendCommand("titan flight false");
        }).dimensions(center + 5, top + 162, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Подсказки"), b -> {
            if (client != null) client.setScreen(new TitanTutorialScreen());
        }).dimensions(center - 105, top + 187, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(
                        TitanClientSettings.areHintsEnabled() ? "Скрыть подсказки" : "Включить подсказки"),
                b -> {
                    TitanClientSettings.setHintsEnabled(!TitanClientSettings.areHintsEnabled());
                    clearAndInit();
                }).dimensions(center + 5, top + 187, 100, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
                .dimensions(center - 45, top + 212, 90, 20).build());
    }

    private String modeLabel(String mode) {
        return switch (mode) {
            case "classic" -> "Титан — классика";
            case "sukuna" -> "Титан — техники";
            default -> "Обычный";
        };
    }

    private String currentShieldModeLabel() {
        return switch (TitanClientSettings.getShieldMode()) {
            case "all" -> "От всего урона";
            case "mace" -> "От булавы игроков";
            default -> "Выключен";
        };
    }

    private Text abilityLabel(int index) {
        String prefix = ABILITIES[index].equals(TitanClientSettings.getActiveAbility()) ? "▶ " : "";
        return Text.literal(prefix + LABELS[index]);
    }

    private void changeScale(double amount) {
        scale = Math.max(0.5, Math.min(8.0, scale + amount));
        TitanClientSettings.setAvatarScale((float) scale);
        sendCommand("titan scale " + scale);
    }

    private void chooseAbility(String ability) {
        TitanClientSettings.setActiveAbility(ability);
        sendCommand("titan ability " + ability);
        clearAndInit();
    }

    private void sendCommand(String command) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().sendChatCommand(command);
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int center = width / 2;
        int top = Math.max(8, height / 2 - 155);
        int left = center - 230;
        int right = center + 230;

        // Vivecraft presents this Minecraft screen as a floating panel in VR.
        context.fill(left, top - 34, right, top + 248, 0xE5101726);
        context.fill(left, top - 34, right, top - 32, 0xFF91B8FF);
        context.fill(left, top + 246, right, top + 248, 0xFF91B8FF);
        context.fill(left, top - 34, left + 2, top + 248, 0xFF91B8FF);
        context.fill(right - 2, top - 34, right, top + 248, 0xFF91B8FF);

        context.drawCenteredTextWithShadow(textRenderer, "TITAN • VR CONTROL", center, top - 27, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
                "Сведи руки и нажми любой триггер — закрыть можно тем же жестом",
                center, top + 13, 0xA8D8FF);
        context.drawCenteredTextWithShadow(textRenderer,
                switch (TitanClientSettings.getGameMode()) {
                    case "normal" -> "Обычный режим: способности титана выключены";
                    case "classic" -> "Режим Titan Classic";
                    default -> "Режим Titan Techniques";
                }, center, top + 26, 0xB8C8FF);
        context.drawCenteredTextWithShadow(textRenderer, "Аура игроков видна только на твоём клиенте", center, top + 38, 0xC8B8FF);
        context.drawCenteredTextWithShadow(textRenderer, "Щит: выкл. → весь урон → булава обычных игроков", center, top + 50, 0xA8E8C8);
        context.drawCenteredTextWithShadow(textRenderer, "Полёт: управление через Vivecraft/PICO bindings", center, top + 62, 0xA8D8FF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}