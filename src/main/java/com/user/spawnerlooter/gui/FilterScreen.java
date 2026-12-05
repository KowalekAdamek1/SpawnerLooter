package com.user.spawnerlooter.gui;

import com.user.spawnerlooter.config.ModConfig;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Ładne GUI do ustawiania, które itemy ze spawnerów/dungeonów mają być
 * zatrzymywane (whitelist) - reszta jest automatycznie wyrzucana z ekwipunku.
 * Zawiera też przełącznik bota i suwak promienia szukania.
 */
public class FilterScreen extends Screen {

	// najczęstszy "dungeon loot" pokazywany jako gotowe przełączniki
	private static final Item[] QUICK_ITEMS = new Item[] {
		Items.NAME_TAG,
		Items.GUNPOWDER,
		Items.ROTTEN_FLESH,
		Items.BONE,
		Items.STRING,
		Items.SADDLE,
		Items.IRON_INGOT,
		Items.SPIDER_EYE,
		Items.ENCHANTED_BOOK,
		Items.GOLDEN_APPLE,
		Items.EMERALD,
		Items.DIAMOND
	};

	private final Map<Item, ButtonWidget> toggles = new LinkedHashMap<>();
	private ButtonWidget botToggle;
	private ButtonWidget autoDropToggle;

	public FilterScreen() {
		super(Text.literal("Spawner Looter — ustawienia"));
	}

	@Override
	protected void init() {
		int columns = 3;
		int cellW = 110;
		int cellH = 24;
		int startX = this.width / 2 - (columns * cellW) / 2;
		int startY = 40;

		for (int i = 0; i < QUICK_ITEMS.length; i++) {
			Item item = QUICK_ITEMS[i];
			Identifier id = Registries.ITEM.getId(item);
			int col = i % columns;
			int row = i / columns;
			int x = startX + col * cellW;
			int y = startY + row * cellH;

			ButtonWidget button = ButtonWidget.builder(
				itemLabel(item, id),
				btn -> toggleItem(item, btn)
			).dimensions(x, y, cellW - 4, cellH - 4).build();

			toggles.put(item, button);
			this.addDrawableChild(button);
		}

		int bottomY = startY + ((QUICK_ITEMS.length / columns) + 2) * cellH;

		botToggle = ButtonWidget.builder(
			botLabel(),
			btn -> {
				ModConfig.INSTANCE.botEnabled = !ModConfig.INSTANCE.botEnabled;
				ModConfig.INSTANCE.save();
				btn.setMessage(botLabel());
			}
		).dimensions(this.width / 2 - 100, bottomY, 200, 20).build();
		this.addDrawableChild(botToggle);

		autoDropToggle = ButtonWidget.builder(
			autoDropLabel(),
			btn -> {
				ModConfig.INSTANCE.autoDropEnabled = !ModConfig.INSTANCE.autoDropEnabled;
				ModConfig.INSTANCE.save();
				btn.setMessage(autoDropLabel());
			}
		).dimensions(this.width / 2 - 100, bottomY + 24, 200, 20).build();
		this.addDrawableChild(autoDropToggle);

		this.addDrawableChild(new SliderWidget(
			this.width / 2 - 100, bottomY + 48, 200, 20,
			Text.literal("Promień: " + ModConfig.INSTANCE.searchRadius + " bloków"),
			normalize(ModConfig.INSTANCE.searchRadius)
		) {
			@Override
			protected void updateMessage() {
				setMessage(Text.literal("Promień: " + denormalize(this.value) + " bloków"));
			}

			@Override
			protected void applyValue() {
				ModConfig.INSTANCE.searchRadius = denormalize(this.value);
				ModConfig.INSTANCE.save();
			}
		});

		this.addDrawableChild(ButtonWidget.builder(
			Text.literal("Zamknij"),
			btn -> this.close()
		).dimensions(this.width / 2 - 50, bottomY + 76, 100, 20).build());
	}

	private static double normalize(int radius) {
		// suwak 8..200 bloków
		return (radius - 8) / (200.0 - 8.0);
	}

	private static int denormalize(double value) {
		return (int) Math.round(8 + value * (200 - 8));
	}

	private void toggleItem(Item item, ButtonWidget button) {
		Identifier id = Registries.ITEM.getId(item);
		String key = id.toString();
		if (ModConfig.INSTANCE.whitelist.contains(key)) {
			ModConfig.INSTANCE.whitelist.remove(key);
		} else {
			ModConfig.INSTANCE.whitelist.add(key);
		}
		ModConfig.INSTANCE.save();
		button.setMessage(itemLabel(item, id));
	}

	private Text itemLabel(Item item, Identifier id) {
		boolean on = ModConfig.INSTANCE.whitelist.contains(id.toString());
		String prefix = on ? "§a✔ " : "§7✘ ";
		return Text.literal(prefix + item.getName().getString());
	}

	private Text botLabel() {
		return Text.literal(ModConfig.INSTANCE.botEnabled
			? "§aBot: WŁĄCZONY"
			: "§7Bot: wyłączony");
	}

	private Text autoDropLabel() {
		return Text.literal(ModConfig.INSTANCE.autoDropEnabled
			? "§aAuto-wyrzucanie: WŁĄCZONE"
			: "§7Auto-wyrzucanie: wyłączone");
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		this.renderBackground(context, mouseX, mouseY, delta);
		super.render(context, mouseX, mouseY, delta);
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, this.width / 2, 15, 0xFFFFFF);
		context.drawCenteredTextWithShadow(
			this.textRenderer,
			Text.literal("§7Zielone = zatrzymywane, szare = auto-wyrzucane"),
			this.width / 2, 27, 0xFFFFFF
		);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
