package dev.eggio.titan.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** First-session onboarding. The player can disable future hints or reopen this screen later. */
public final class TitanTutorialScreen extends Screen {
    public TitanTutorialScreen() {
        super(Text.literal("Titan — обучение"));
    }

    @Override
    protected void init() {
        int center = width / 2;
        int top = height / 2 + 38;
        addDrawableChild(ButtonWidget.builder(Text.literal("Понятно"), b -> close())
                .dimensions(center - 104, top, 98, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(
                        TitanClientSettings.areHintsEnabled() ? "Отключить подсказки" : "Включить подсказки"),
                b -> {
                    TitanClientSettings.setHintsEnabled(!TitanClientSettings.areHintsEnabled());
                    clearAndInit();
                }).dimensions(center + 4, top, 130, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Открыть меню Titan"), b -> {
            close();
            if (client != null) client.setScreen(new TitanMenuScreen());
        }).dimensions(center - 75, top + 26, 150, 20).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int c = width / 2;
        int y = Math.max(20, height / 2 - 84);
        context.drawCenteredTextWithShadow(textRenderer, "TITAN • ПЕРВЫЙ ЗАПУСК В VR", c, y, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, "Контроллеры двигают левую и правую руку отдельно", c, y + 24, 0xE8E8E8);
        context.drawCenteredTextWithShadow(textRenderer, "Коснись левой ладони правой рукой + VR Interact", c, y + 40, 0xE8E8E8);
        context.drawCenteredTextWithShadow(textRenderer, "Так открывается меню размера и способностей", c, y + 56, 0xE8E8E8);
        context.drawCenteredTextWithShadow(textRenderer, "В меню выбери способность и настрой размер", c, y + 72, 0xE8E8E8);
        context.drawCenteredTextWithShadow(textRenderer, "PICO 4 Ultra: назначь Sprint на нажатие стика", c, y + 94, 0xB8C8FF);
        context.drawCenteredTextWithShadow(textRenderer, "со снайперкой стик переключает приближение прицела", c, y + 108, 0xB8C8FF);
        context.drawCenteredTextWithShadow(textRenderer, "Ауру игроков можно включить отдельно в меню Titan", c, y + 122, 0xD4B8FF);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}