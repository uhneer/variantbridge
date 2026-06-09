package dev.nonprofit.variantbridge;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.TagKey;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * VariantBridge — a tiny, general "variant compatibility" layer.
 *
 * <p>Problem: mods like <i>More Stick Variants</i> add drop-in equivalents of a vanilla item
 * (oak/birch/… sticks for {@code minecraft:stick}). Other mods' recipes (e.g. Hammers &amp;
 * Excavators) hard-code the stock item, so the variants don't work in them.
 *
 * <p>Solution: a config-driven map of <b>stock item → variant tag(s)</b>. At craft time a mixin on
 * {@link net.minecraft.recipe.Ingredient} consults this map: if a recipe slot accepts the stock
 * item and the item being tested is in one of that stock's variant tags, the slot accepts it too.
 *
 * <p>This is <b>purely additive</b> — it never turns an existing match into a non-match — and it is
 * <b>recipe-agnostic</b>: it works for every recipe (vanilla or modded) that matches through
 * {@code Ingredient}, including recipes added by future mods, with zero per-recipe patching. New
 * variant mods are supported by adding one line to {@code config/variantbridge.json}.
 */
public final class VariantBridge implements ModInitializer {

    public static final String MOD_ID = "variantbridge";
    private static final Logger LOG = LoggerFactory.getLogger("VariantBridge");

    /** A single rule: {@code stockEntry} is the base item; any stack in {@code variantTags} may stand in for it. */
    public record Mapping(RegistryEntry<Item> stockEntry, List<TagKey<Item>> variantTags) {}

    private static volatile List<Mapping> MAPPINGS = List.of();

    /** Read-only view of the active mappings, consulted by the Ingredient mixin. Never null. */
    public static List<Mapping> mappings() {
        return MAPPINGS;
    }

    @Override
    public void onInitialize() {
        try {
            MAPPINGS = parse(loadOrCreateConfig());
            LOG.info("VariantBridge: {} variant mapping(s) active.", MAPPINGS.size());
        } catch (Throwable t) {
            // A bad config must never crash the game — just run with no bridging.
            LOG.error("VariantBridge: failed to load config; continuing with no mappings.", t);
            MAPPINGS = List.of();
        }
    }

    private static JsonObject loadOrCreateConfig() throws Exception {
        Path path = FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
        if (Files.exists(path)) {
            try (var reader = Files.newBufferedReader(path)) {
                return JsonParser.parseReader(reader).getAsJsonObject();
            }
        }
        String def = defaultConfigJson();
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Files.writeString(path, def);
        LOG.info("VariantBridge: wrote default config to {}", path);
        return JsonParser.parseString(def).getAsJsonObject();
    }

    private static List<Mapping> parse(JsonObject root) {
        if (root == null || !root.has("mappings") || !root.get("mappings").isJsonArray()) {
            return List.of();
        }
        List<Mapping> out = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("mappings")) {
            try {
                JsonObject o = el.getAsJsonObject();
                if (o.has("enabled") && !o.get("enabled").getAsBoolean()) continue;

                Identifier stockId = Identifier.of(o.get("stock").getAsString());
                Item item = Registries.ITEM.get(stockId);
                if (item == null || item == Items.AIR) {
                    LOG.warn("VariantBridge: stock item '{}' not found, skipping mapping.", stockId);
                    continue;
                }

                List<TagKey<Item>> tags = new ArrayList<>();
                JsonArray arr = o.getAsJsonArray("variantTags");
                if (arr != null) {
                    for (JsonElement t : arr) {
                        String s = t.getAsString();
                        if (s.startsWith("#")) s = s.substring(1);
                        tags.add(TagKey.of(RegistryKeys.ITEM, Identifier.of(s)));
                    }
                }
                if (tags.isEmpty()) continue;

                out.add(new Mapping(item.getRegistryEntry(), List.copyOf(tags)));
            } catch (Exception e) {
                LOG.warn("VariantBridge: skipping malformed mapping entry: {}", e.toString());
            }
        }
        return List.copyOf(out);
    }

    private static String defaultConfigJson() {
        return """
{
  "_README": [
    "VariantBridge makes 'variant' items count as their stock counterpart in ANY recipe (vanilla or modded, present or future).",
    "Each mapping: 'stock' is a base item id; 'variantTags' is a list of item tags whose members are ALSO accepted wherever that stock item is required.",
    "Purely additive: it never removes an existing recipe match, only adds variant acceptance. Restart the game after editing.",
    "Add support for any future variant mod by appending another { stock, variantTags } entry. Set 'enabled': false to disable one without deleting it.",
    "CAUTION: do NOT map a single tier to a cross-tier tool/weapon tag (e.g. 'mstv-mtoolv:variant_axes' mixes wood..netherite) — that would let a wooden variant satisfy a netherite recipe. Map per-tier tags only."
  ],
  "mappings": [
    { "stock": "minecraft:stick",          "variantTags": ["mstv-base:sticks", "c:rods/wooden"] },
    { "stock": "minecraft:torch",          "variantTags": ["quad-mstv-mtv:fire_torch_variants"] },
    { "stock": "minecraft:soul_torch",     "variantTags": ["quad-mstv-mtv:soul_torch_variants"] },
    { "stock": "minecraft:redstone_torch", "variantTags": ["quad-mstv-mtv:redstone_torches"] }
  ]
}
""";
    }
}
