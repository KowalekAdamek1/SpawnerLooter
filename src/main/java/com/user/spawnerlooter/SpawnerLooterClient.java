package com.user.spawnerlooter;

import com.mojang.blaze3d.platform.InputUtil;
import com.user.spawnerlooter.bot.SpawnerBot;
import com.user.spawnerlooter.config.ModConfig;
import com.user.spawnerlooter.gui.FilterScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil.Type;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

public class SpawnerLooterClient implements ClientModInitializer {

	private KeyBinding openGuiKey;
	private KeyBinding toggleBotKey;
	private final SpawnerBot bot = new SpawnerBot();

	@Override
	public void onInitializeClient() {
		ModConfig.INSTANCE = ModConfig.load();

		openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.spawnerlooter.open_gui",
			InputUtil.Type.KEYSYM,
			InputUtil.GLFW_KEY_O,
			"category.spawnerlooter"
		));

		toggleBotKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.spawnerlooter.toggle_bot",
			InputUtil.Type.KEYSYM,
			InputUtil.GLFW_KEY_P,
			"category.spawnerlooter"
		));

		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(MinecraftClient client) {
		while (openGuiKey.wasPressed()) {
			client.setScreen(new FilterScreen());
		}
		while (toggleBotKey.wasPressed()) {
			bot.toggle();
		}

		if (client.player == null || client.world == null) return;

		bot.tick(client);
		onAutoDropTick(client);
	}

	/**
	 * Co tick sprawdza ekwipunek gracza — jeśli trafi się item spoza whitelisty
	 * (np. śmieci typu patyki, zepsuty łuk itp.), od razu go wyrzuca, żeby
	 * ekwipunek się nie zapychał podczas auto-farmienia dungeonów.
	 */
	public void onAutoDropTick(MinecraftClient client) {
		if (!ModConfig.INSTANCE.autoDropEnabled) return;
		if (client.player == null) return;

		var inventory = client.player.getInventory();
		for (int slot = 0; slot < inventory.size(); slot++) {
			ItemStack stack = inventory.getStack(slot);
			if (stack.isEmpty()) continue;
			if (isAlwaysKept(stack)) continue;

			Identifier id = Registries.ITEM.getId(stack.getItem());
			if (!ModConfig.INSTANCE.whitelist.contains(id.toString())) {
				client.player.dropItem(stack, true, false);
				inventory.setStack(slot, ItemStack.EMPTY);
			}
		}
	}

	// nigdy nie wyrzucaj tego co masz aktualnie w ręku / na sobie (zbroja, narzędzia)
	// — żeby bot nie wywalił sobie kilofa albo miecza, którym kopie
	private boolean isAlwaysKept(ItemStack stack) {
		String name = Registries.ITEM.getId(stack.getItem()).getPath();
		return name.endsWith("_pickaxe")
			|| name.endsWith("_sword")
			|| name.endsWith("_axe")
			|| name.endsWith("_helmet")
			|| name.endsWith("_chestplate")
			|| name.endsWith("_leggings")
			|| name.endsWith("_boots")
			|| stack.getItem() == Items.SHIELD
			|| stack.getItem() == Items.TORCH
			|| stack.getItem() == Items.BREAD
			|| stack.getItem() == Items.COOKED_BEEF;
	}
}
