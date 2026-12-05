package com.user.spawnerlooter.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Przechowuje i zapisuje ustawienia moda: promień szukania, whitelistę itemów
 * do zatrzymania (reszta jest automatycznie wyrzucana) oraz stan włącz/wyłącz bota.
 */
public class ModConfig {

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("spawnerlooter.json");

	public static ModConfig INSTANCE = load();

	// identyfikatory itemów w formacie "minecraft:gunpowder"
	public Set<String> whitelist = defaultWhitelist();

	public int searchRadius = 64; // w blokach, ograniczone i tak do załadowanych chunków
	public boolean botEnabled = false;
	public boolean autoDropEnabled = true;

	private static Set<String> defaultWhitelist() {
		Set<String> set = new LinkedHashSet<>();
		set.add("minecraft:name_tag");
		set.add("minecraft:gunpowder");
		set.add("minecraft:rotten_flesh");
		set.add("minecraft:bone");
		set.add("minecraft:string");
		set.add("minecraft:saddle");
		set.add("minecraft:iron_ingot");
		set.add("minecraft:spider_eye");
		set.add("minecraft:enchanted_book");
		set.add("minecraft:golden_apple");
		return set;
	}

	public static ModConfig load() {
		if (Files.exists(FILE)) {
			try (Reader reader = Files.newBufferedReader(FILE)) {
				ModConfig cfg = GSON.fromJson(reader, ModConfig.class);
				if (cfg != null) {
					if (cfg.whitelist == null) cfg.whitelist = defaultWhitelist();
					return cfg;
				}
			} catch (IOException e) {
				e.printStackTrace();
			}
		}
		return new ModConfig();
	}

	public void save() {
		try {
			Files.createDirectories(FILE.getParent());
			try (Writer writer = Files.newBufferedWriter(FILE)) {
				GSON.toJson(this, writer);
			}
		} catch (IOException e) {
			e.printStackTrace();
		}
	}
}
