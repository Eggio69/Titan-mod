package dev.eggio.titan.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

/** Pixel-styled VR control panel. */
public final class TitanMenuScreen extends Screen {
    private static final String[] ABILITIES = {"cleave", "dismantle", "spiderweb", "world_cut", "sniper", "hammer"};
    private static final String[] ICONS = {"✦", "◇", "▦", "⌁", "◎", "▣"};
    private static final String[] LABELS = {
            "Клив", "Разделение", "Паучья сеть", "Разрез мира", "Снайперский режим", "Молот"
    };
    private static final String[] DESCRIPTIONS = {
            "Короткая ближняя техника с отдельным визуальным эффектом.",
            "Направленная техника с визуальным эффектом.",
            "Областной эффект с сетчатой визуализацией.",
            "Особый пространственный визуальный эффект.",
            "Режим прицела; действие Sprint переключает приближение.",
            "Сильный визуальный эффект при движении руки."
    };

    private static final int GRID_COLUMNS = 3;
    private static final int BASE_BUTTON_W = 132;
    private static final int BASE_BUTTON_H = 25;
    private static final int BASE_GAP = 7;

    public TitanMenuScreen() { super(Text.literal("Titan control")); }

    private float effectiveScale() {
        float requested = TitanClientSettings.getMenuScalePercent() / 100.0F;
        // VR can expose a smaller logical viewport than the desktop window.
        // Fit the whole panel to the available viewport to avoid clipped rows.
        float fitWidth = Math.max(0.10F, (width - 24.0F) / (3 * BASE_BUTTON_W + 2 * BASE_GAP + 28));
        float fitHeight = Math.max(0.10F, (height - 24.0F) / 320.0F);
        return Math.min(requested, Math.min(fitWidth, fitHeight));
    }

    private int scaled(int value) {
        return Math.max(1, Math.round(value * effectiveScale()));
    }

    private int panelWidth() { return scaled(3 * BASE_BUTTON_W + 2 * BASE_GAP + 28); }
    private int panelHeight() { return scaled(320); }
    private int left() { return (width - panelWidth()) / 2; }
    private int top() { return (height - panelHeight()) / 2; }

    @Override
    protected void init() {
        int x0 = left() + scaled(14);
        int y0 = top() + scaled(52);
        int bw = scaled(BASE_BUTTON_W);
        int bh = scaled(BASE_BUTTON_H);
        int gap = scaled(BASE_GAP);
        int row = 0;

        addDrawableChild(ButtonWidget.builder(Text.literal("◈"),
                b -> {
                    String mode = switch (TitanClientSettings.getGameMode()) {
                        case "normal" -> "classic";
                        case "classic" -> "sukuna";
                        default -> "normal";
                    };
                    TitanClientSettings.setGameMode(mode);
                    sendCommand("titan mode " + mode);
                    clearAndInit();
                }).dimensions(left() + scaled(14), top() + scaled(22), panelWidth() - scaled(28), bh).build());

        for (int i = 0; i < ABILITIES.length; i++) {
            final int index = i;
            final String ability = ABILITIES[i];
            int col = i % GRID_COLUMNS;
            row = i / GRID_COLUMNS;
            String selected = ability.equals(TitanClientSettings.getActiveAbility()) ? "• " : "";
            addDrawableChild(ButtonWidget.builder(Text.literal(selected + ICONS[i]),
                    b -> chooseAbility(ability))
                    .dimensions(x0 + col * (bw + gap), y0 + row * (bh + gap), bw, bh).build());
        }

        int controlsY = y0 + 2 * (bh + gap) + scaled(5);
        addDrawableChild(ButtonWidget.builder(Text.literal("−"),
                b -> changeAvatarScale(0.90F))
                .dimensions(x0, controlsY, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"),
                b -> changeAvatarScale(1.10F))
                .dimensions(x0 + bw + gap, controlsY, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("☼"),
                b -> {
                    TitanClientSettings.setPlayerHighlightsEnabled(!TitanClientSettings.arePlayerHighlightsEnabled());
                    clearAndInit();
                }).dimensions(x0 + 2 * (bw + gap), controlsY, bw, bh).build());

        int controlsY2 = controlsY + bh + gap;
        addDrawableChild(ButtonWidget.builder(Text.literal("⬡"), b -> {
            String next = switch (TitanClientSettings.getShieldMode()) {
                case "off" -> "all";
                case "all" -> "mace";
                default -> "off";
            };
            TitanClientSettings.setShieldMode(next);
            sendCommand("titan shield " + next);
            clearAndInit();
        }).dimensions(x0, controlsY2, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("↟"),
                b -> sendCommand("titan flight true"))
                .dimensions(x0 + bw + gap, controlsY2, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("↡"),
                b -> sendCommand("titan flight false"))
                .dimensions(x0 + 2 * (bw + gap), controlsY2, bw, bh).build());

        int controlsY3 = controlsY2 + bh + gap;
        addDrawableChild(ButtonWidget.builder(Text.literal("?"),
                b -> { if (client != null) client.setScreen(new TitanTutorialScreen()); })
                .dimensions(x0, controlsY3, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(
                        (TitanClientSettings.areHintsEnabled() ? "◉" : "○")),
                b -> {
                    TitanClientSettings.setHintsEnabled(!TitanClientSettings.areHintsEnabled());
                    clearAndInit();
                }).dimensions(x0 + bw + gap, controlsY3, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("×"), b -> close())
                .dimensions(x0 + 2 * (bw + gap), controlsY3, bw, bh).build());

        int controlsY4 = controlsY3 + bh + gap;
        addDrawableChild(ButtonWidget.builder(Text.literal("−"),
                b -> changeMenuScale(-10))
                .dimensions(x0, controlsY4, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(TitanClientSettings.getMenuScalePercent() + "%"),
                b -> { }).dimensions(x0 + bw + gap, controlsY4, bw, bh).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("+"),
                b -> changeMenuScale(10))
                .dimensions(x0 + 2 * (bw + gap), controlsY4, bw, bh).build());
    }

    private String modeLabel(String mode) {
        return switch (mode) {
            case "classic" -> "ТИТАН • КЛАССИКА";
            case "sukuna" -> "ТИТАН • ТЕХНИКИ";
            default -> "ОБЫЧНЫЙ РЕЖИМ";
        };
    }

    private String shieldShortLabel() {
        return switch (TitanClientSettings.getShieldMode()) {
            case "all" -> "ВСЁ";
            case "mace" -> "БУЛАВА";
            default -> "ВЫКЛ.";
        };
    }

    private void changeAvatarScale(float multiplier) {
        float current = TitanClientSettings.getHeadScale();
        float next = Math.max(0.5F, Math.min(8.0F, current * multiplier));
        TitanClientSettings.setAvatarScale(next);
        sendCommand("titan scale " + next);
    }

    private void changeMenuScale(int delta) {
        TitanClientSettings.setMenuScalePercent(TitanClientSettings.getMenuScalePercent() + delta);
        clearAndInit();
    }

    private void chooseAbility(String ability) {
        TitanClientSettings.setActiveAbility(ability);
        // Selecting a Titan technique must also leave normal mode; otherwise
        // the server intentionally ignores every hand movement.
        TitanClientSettings.setGameMode("sukuna");
        sendCommand("titan mode sukuna");
        sendCommand("titan ability " + ability);
        clearAndInit();
    }

    private void sendCommand(String command) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null && mc.getNetworkHandler() != null) {
            mc.getNetworkHandler().sendChatCommand(command);
        }
    }

    private String hoverDescription(double mouseX, double mouseY) {
        int x0 = left() + scaled(14);
        int y0 = top() + scaled(52);
        int bw = scaled(BASE_BUTTON_W);
        int bh = scaled(BASE_BUTTON_H);
        int gap = scaled(BASE_GAP);

        int modeY = top() + scaled(22);
        if (mouseX >= left() + scaled(14) && mouseX < left() + panelWidth() - scaled(14)
                && mouseY >= modeY && mouseY < modeY + bh) {
            return "Режим: " + modeLabel(TitanClientSettings.getGameMode()) + ". Переключает обычный режим и режимы Titan.";
        }

        if (mouseY >= y0 && mouseY < y0 + 2 * bh + gap) {
            int col = (int) ((mouseX - x0) / (bw + gap));
            int row = (int) ((mouseY - y0) / (bh + gap));
            if (col >= 0 && col < GRID_COLUMNS && row >= 0 && row < 2) {
                int index = row * GRID_COLUMNS + col;
                if (index < ABILITIES.length) return LABELS[index] + ": " + DESCRIPTIONS[index];
            }
        }

        int controlsY = y0 + 2 * (bh + gap) + scaled(5);
        int controlsY2 = controlsY + bh + gap;
        int controlsY3 = controlsY2 + bh + gap;
        int controlsY4 = controlsY3 + bh + gap;
        if (mouseY >= controlsY && mouseY < controlsY + bh) {
            int col = (int) ((mouseX - x0) / (bw + gap));
            return switch (col) {
                case 0 -> "Аватар −10%: уменьшить размер головы и рук относительно текущего значения.";
                case 1 -> "Аватар +10%: увеличить размер головы и рук относительно текущего значения.";
                case 2 -> "Аура игроков: локальная подсветка, видна только на твоём клиенте.";
                default -> "";
            };
        }
        if (mouseY >= controlsY2 && mouseY < controlsY2 + bh) {
            int col = (int) ((mouseX - x0) / (bw + gap));
            return switch (col) {
                case 0 -> "Щит: переключить режим защиты. Текущее значение: " + shieldShortLabel() + ".";
                case 1 -> "Включить полёт Minecraft.";
                case 2 -> "Выключить полёт Minecraft.";
                default -> "";
            };
        }
        if (mouseY >= controlsY3 && mouseY < controlsY3 + bh) {
            int col = (int) ((mouseX - x0) / (bw + gap));
            return switch (col) {
                case 0 -> "Обучение: открыть инструкцию по управлению.";
                case 1 -> "Подсказки: включить или отключить автоматическое обучение.";
                case 2 -> "Закрыть панель.";
                default -> "";
            };
        }
        if (mouseY >= controlsY4 && mouseY < controlsY4 + bh) {
            int col = (int) ((mouseX - x0) / (bw + gap));
            return switch (col) {
                case 0 -> "Масштаб интерфейса: уменьшить желаемый размер на 10%.";
                case 1 -> "Размер: " + TitanClientSettings.getMenuScalePercent()
                        + "%. Если панель не помещается в VR-окно, она автоматически подгоняется под экран.";
                case 2 -> "Масштаб интерфейса: увеличить желаемый размер на 10%.";
                default -> "";
            };
        }
        return "Наведи на значок: появятся его название и описание.";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int l = left();
        int t = top();
        int r = l + panelWidth();
        int b = t + panelHeight();

        // Pixel-like double border and dark panel backing.
        context.fill(l, t, r, b, 0xF0101726);
        context.fill(l, t, r, t + scaled(3), 0xFF91B8FF);
        context.fill(l, b - scaled(3), r, b, 0xFF91B8FF);
        context.fill(l, t, l + scaled(3), b, 0xFF91B8FF);
        context.fill(r - scaled(3), t, r, b, 0xFF91B8FF);
        context.fill(l + scaled(6), t + scaled(6), r - scaled(6), t + scaled(8), 0xFF344A6A);

        context.drawCenteredTextWithShadow(textRenderer, "TITAN  /  VR PANEL", width / 2, t + scaled(10), 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
                "Сведи контроллеры и нажми триггер • повтори жест для закрытия",
                width / 2, t + scaled(38), 0xFFA8D8FF);
        context.drawCenteredTextWithShadow(textRenderer,
                hoverDescription(mouseX, mouseY), width / 2, b - scaled(18), 0xFFFFD98A);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() { return false; }
}
