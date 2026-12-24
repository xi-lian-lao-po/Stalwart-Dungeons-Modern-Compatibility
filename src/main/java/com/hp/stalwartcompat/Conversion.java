package com.hp.stalwartcompat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Queue;
import java.util.function.Predicate;

import static com.hp.stalwartcompat.Catalog.NS;

final class Conversion {
    private static final String ASSETS = "assets/" + NS + "/";
    private static final String DATA = "data/" + NS + "/";
    private static final String PREFIX = NS + ":";

    private static JsonObject json(byte[] bytes) {
        return JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
    }

    private static byte[] encode(JsonElement value) {
        return value.toString().getBytes(StandardCharsets.UTF_8);
    }

    static Map<String, Map<String, byte[]>> assets(Map<String, byte[]> original) {
        Map<String, byte[]> files = new HashMap<>();
        Queue<String> pending = new ArrayDeque<>();
        pending.add("lang/en_us.json");
        pending.add("textures/screens/teleporter_gui.png");
        pending.add("textures/particle/ancient_fire_particle.png");
        for (int frame = 1; frame <= 8; frame++) pending.add("textures/particle/spore_particle_" + frame + ".png");
        for (var suit : java.util.List.of("tungsten", "warted_tungsten", "chorundum")) {
            pending.add("textures/entities/" + suit + "_helmet_texture.png");
            var layers = new JsonObject();
            for (var type : java.util.List.of("humanoid", "humanoid_baby", "humanoid_leggings")) {
                int layer = type.equals("humanoid_leggings") ? 2 : 1;
                byte[] texture = original.get(ASSETS + "textures/models/armor/" + suit + "_layer_" + layer + ".png");
                files.put("textures/entity/equipment/" + type + "/" + suit + ".png", Objects.requireNonNull(texture));
                var entry = new JsonObject();
                entry.addProperty("texture", PREFIX + suit);
                var group = new JsonArray();
                group.add(entry);
                layers.add(type, group);
            }
            var equipment = new JsonObject();
            equipment.add("layers", layers);
            files.put("equipment/" + suit + ".json", encode(equipment));
        }
        for (String texture : java.util.List.of("awful_ghast", "giddy_blaze", "renforced_blaze", "incomplete_wither",
                "nether_keeper", "shelterer", "shelterer_glow", "nether_wart_cocoon", "shulker_cannon", "tnt_pr", "propulk"))
            pending.add("textures/entities/" + texture + ".png");
        for (String effect : java.util.List.of("spore", "burning")) {
            String path = "textures/" + (effect.equals("spore") ? "spore_effect" : effect) + ".png";
            files.put("textures/mob_effect/" + effect + ".png", Objects.requireNonNull(original.get(ASSETS + path)));
        }
        Catalog.BLOCKS.forEach(id -> pending.add("blockstates/" + id + ".json"));
        for (String id : Catalog.ITEMS) {
            String path = "models/item/" + id + ".json";
            var model = itemModel(id);
            if (id.endsWith("_spawn_egg")) {
                files.put(path, encode(SpawnEggLayers.model(id, model, files)));
            } else {
                pending.add(path);
                if (id.endsWith("_shield")) {
                    var condition = new JsonObject();
                    condition.addProperty("type", "minecraft:condition");
                    condition.addProperty("property", "minecraft:using_item");
                    condition.add("on_false", model);
                    condition.add("on_true", itemModel(id + "_blocking"));
                    model = condition;
                }
            }
            var definition = new JsonObject();
            definition.add("model", model);
            files.put("items/" + id + ".json", encode(definition));
        }
        while (!pending.isEmpty()) {
            String path = pending.remove();
            if (files.containsKey(path)) continue;
            byte[] bytes = Objects.requireNonNull(original.get(ASSETS + path), "Missing original asset: " + path);
            if (path.startsWith("blockstates/") || path.startsWith("models/")) {
                var model = json(bytes);
                enqueue(model, pending);
                // 三个完整几何模型的父名指向不存在的原版路径，盾牌还引用了未随原包提供的姿态。
                if (path.equals("models/custom/hammer.json") || path.equals("models/custom/awfulgun.json")
                        || path.equals("models/custom/shruster.json")) {
                    model.remove("parent");
                    bytes = encode(model);
                } else if (path.equals("models/custom/tungsten_shield.json")) {
                    model.remove("overrides");
                    bytes = encode(model);
                } else if (path.startsWith("models/item/") && path.endsWith("_shield.json")) {
                    String raised = path.substring("models/".length(), path.length() - 5) + "_blocking";
                    var blocking = model.deepCopy();
                    var display = new JsonObject();
                    for (String side : java.util.List.of("lefthand", "righthand")) {
                        display.add("firstperson_" + side, JsonParser.parseString("""
                                {"rotation":[0,0,0],"translation":[-5,1.5,0.25],"scale":[0.95,0.86,0.95]}"""));
                        display.add("thirdperson_" + side, JsonParser.parseString("""
                                {"rotation":[0,-90,0],"translation":[2.75,-1.25,4]}"""));
                    }
                    blocking.add("display", display);
                    files.put("models/" + raised + ".json", encode(blocking));
                    model.remove("overrides");
                    bytes = encode(model);
                }
            } else if (path.endsWith(".png") && original.containsKey(ASSETS + path + ".mcmeta")) {
                pending.add(path + ".mcmeta");
            }
            files.put(path, bytes);
        }
        return Map.of(NS, Map.copyOf(files));
    }

    private static JsonObject itemModel(String id) {
        var model = new JsonObject();
        model.addProperty("type", "minecraft:model");
        model.addProperty("model", PREFIX + "item/" + id);
        return model;
    }

    private static void enqueue(JsonElement node, Queue<String> pending) {
        if (node.isJsonArray()) node.getAsJsonArray().forEach(child -> enqueue(child, pending));
        if (!node.isJsonObject()) return;
        node.getAsJsonObject().entrySet().forEach(pair -> {
            String key = pair.getKey();
            JsonElement value = pair.getValue();
            if (key.equals("textures") && value.isJsonObject()) {
                value.getAsJsonObject().entrySet().forEach(texture -> {
                    String id = texture.getValue().getAsString();
                    if (id.startsWith(PREFIX)) pending.add("textures/" + id.substring(PREFIX.length()) + ".png");
                });
            } else if ((key.equals("model") || key.equals("parent")) && value.isJsonPrimitive()) {
                String id = value.getAsString();
                if (id.startsWith(PREFIX)) pending.add("models/" + id.substring(PREFIX.length()) + ".json");
            } else enqueue(value, pending);
        });
    }

    static Map<String, Map<String, byte[]>> data(Map<String, byte[]> original) {
        Map<String, byte[]> files = new HashMap<>();
        Map<String, byte[]> vanilla = new HashMap<>();
        for (String template : java.util.List.of("awful_dungeon", "keeping_castle", "shell_globe", "awful_dungeon_spawn", "end_dungeon_spawn", "keeping_castle_spawn", "sheltrerer_dungeons")) {
            String name = template + ".nbt";
            files.put("structure/" + name, Objects.requireNonNull(original.get(DATA + "structures/" + name)));
        }
        original.forEach((path, bytes) -> {
            if (path.startsWith(DATA + "worldgen/")) files.put(path.substring(DATA.length()), bytes);
            else if (path.startsWith(DATA + "recipes/")) {
                JsonObject recipe = json(bytes);
                upgradeRecipe(recipe);
                if (available(recipe)) files.put("recipe/" + path.substring((DATA + "recipes/").length()), encode(recipe));
            } else if (path.startsWith(DATA + "loot_tables/entities/")) {
                JsonObject table = json(bytes);
                table.addProperty("type", "minecraft:entity");
                normalizeCounts(table);
                applyLooting(table, path);
                files.put("loot_table/entities/" + path.substring(path.lastIndexOf('/') + 1), encode(table));
            } else if (path.startsWith(DATA + "loot_tables/blocks/")) {
                String name = path.substring((DATA + "loot_tables/blocks/").length(), path.length() - 5);
                if (Catalog.BLOCKS.contains(name)) {
                    JsonObject table = json(bytes);
                    fixPredicates(table);
                    files.put("loot_table/blocks/" + name + ".json", encode(table));
                }
            }
        });
        for (String block : Catalog.BLOCKS) {
            files.computeIfAbsent("loot_table/blocks/" + block + ".json", ignored -> ownDrop(block.equals("transient_block_open") ? "transient_block_close" : block));
        }
        tag(vanilla, "mineable/pickaxe", id -> true);
        tag(vanilla, "needs_stone_tool", id -> Catalog.MASONRY.contains(id) && !id.endsWith("_ore")
                && !id.startsWith("nether_bricks_and_") && !id.startsWith("purpur_bricks_and_endstone")
                || java.util.Set.of("igniter", "shruster", "pusher", "soul_magma_bricks", "teleporter").contains(id));
        tag(vanilla, "needs_iron_tool", id -> id.equals("tungsten_ore") || id.endsWith("_altar"));
        tag(vanilla, "needs_diamond_tool", id -> id.equals("chorundum_ore") || id.equals("obsidian_striker"));
        tag(vanilla, "soul_speed_blocks", id -> id.startsWith("nether_bricks_and_soul_sand"));
        for (String shape : new String[] {"wall", "stairs", "slab"}) {
            String key = shape.equals("stairs") ? shape : shape + "s";
            tag(vanilla, key, id -> id.endsWith("_" + shape));
            vanilla.put("tags/item/" + key + ".json", vanilla.get("tags/block/" + key + ".json"));
        }
        for (var type : java.util.List.of("sword", "axe", "hoe", "shovel", "pickaxe", "helmet", "chestplate", "leggings", "boots")) {
            String key = switch (type) {
                case "helmet" -> "head_armor";
                case "chestplate" -> "chest_armor";
                case "leggings" -> "leg_armor";
                case "boots" -> "foot_armor";
                default -> type + "s";
            };
            vanilla.put("tags/item/" + key + ".json", values(Catalog.GEAR.stream().filter(id -> id.endsWith("_" + type)
                    || type.equals("sword") && id.equals("awful_dagger")
                    || type.equals("pickaxe") && id.endsWith("_hammer")).toArray(String[]::new)));
        }
        files.put("tags/item/hammers.json", values(Catalog.GEAR.stream().filter(id -> id.endsWith("_hammer")).toArray(String[]::new)));
        var common = new HashMap<String, byte[]>();
        common.put("tags/item/tools/shield.json", values("tungsten_shield", "warted_tungsten_shield", "chorundum_shield"));
        for (String type : new String[]{"block", "item"}) {
            String root = "tags/" + type + "/ores";
            common.put(root + ".json", values("tungsten_ore", "chorundum_ore"));
            common.put(root + "/tungsten.json", values("tungsten_ore"));
            common.put(root + "/chorundum.json", values("chorundum_ore"));
        }
        material(common, "raw_materials", "tungsten", "raw_tungsten");
        material(common, "ingots", "tungsten", "tungsten_ingot");
        material(common, "gems", "chorundum", "chorundum");
        return Map.of(NS, Map.copyOf(files), "minecraft", Map.copyOf(vanilla), "c", Map.copyOf(common));
    }

    private static void material(Map<String, byte[]> tags, String kind, String material, String id) {
        var content = values(id);
        tags.put("tags/item/" + kind + ".json", content);
        tags.put("tags/item/" + kind + "/" + material + ".json", content);
    }

    private static byte[] values(String... ids) {
        var values = new JsonArray();
        for (var id : ids) values.add(PREFIX + id);
        var tag = new JsonObject();
        tag.add("values", values);
        return encode(tag);
    }

    static void upgradeRecipe(JsonObject recipe) {
        JsonElement old = recipe.remove("result");
        var result = old.isJsonObject() ? old.getAsJsonObject() : new JsonObject();
        if (old.isJsonPrimitive()) result.add("id", old);
        if (result.has("item")) result.add("id", result.remove("item"));
        if (recipe.has("count")) result.add("count", recipe.remove("count"));
        recipe.add("result", result);
        if ((PREFIX + "netherite_hammer").equals(result.get("id").getAsString())) {
            recipe.addProperty("template", "minecraft:netherite_upgrade_smithing_template");
        } else if (recipe.has("template") && recipe.get("template").isJsonArray() && recipe.getAsJsonArray("template").isEmpty()) {
            recipe.remove("template");
        }
        if (recipe.has("key")) {
            var keys = recipe.getAsJsonObject("key");
            for (var entry : keys.entrySet()) entry.setValue(ingredient(entry.getValue()));
        }
        for (String key : java.util.List.of("template", "base", "addition", "ingredient", "ingredients")) {
            if (recipe.has(key)) recipe.add(key, ingredient(recipe.get(key)));
        }
    }

    private static JsonElement ingredient(JsonElement old) {
        if (old.isJsonArray()) {
            var entries = new JsonArray();
            old.getAsJsonArray().forEach(child -> entries.add(ingredient(child)));
            return entries;
        }
        if (!old.isJsonObject()) return old;
        var object = old.getAsJsonObject();
        if (object.has("item")) return object.get("item");
        return new com.google.gson.JsonPrimitive("#" + object.get("tag").getAsString());
    }

    // 只启用输入输出均已实现的配方，未完成的资源不交给游戏解析。
    private static boolean available(JsonElement node) {
        if (node.isJsonObject()) {
            for (var key : node.getAsJsonObject().entrySet()) if (!available(key.getValue())) return false;
        } else if (node.isJsonArray()) {
            for (var value : node.getAsJsonArray()) if (!available(value)) return false;
        } else if (node.isJsonPrimitive() && node.getAsJsonPrimitive().isString()) {
            String id = node.getAsString();
            return !id.startsWith(PREFIX) || Catalog.ITEMS.contains(id.substring(PREFIX.length()));
        }
        return true;
    }

    private static void fixPredicates(JsonElement node) {
        if (node.isJsonArray()) node.getAsJsonArray().forEach(Conversion::fixPredicates);
        if (!node.isJsonObject()) return;
        var obj = node.getAsJsonObject();
        if (obj.has("predicate") && obj.getAsJsonObject("predicate").has("enchantments")) {
            var predicate = obj.getAsJsonObject("predicate");
            var enchantments = predicate.remove("enchantments").getAsJsonArray();
            for (var entry : enchantments) {
                var enchant = entry.getAsJsonObject();
                enchant.add("enchantments", enchant.remove("enchantment"));
            }
            var checks = new JsonObject();
            checks.add("minecraft:enchantments", enchantments);
            predicate.add("predicates", checks);
        }
        obj.entrySet().forEach(entry -> fixPredicates(entry.getValue()));
    }

    // 只调整锁定版本的实体掉落，按旧修复工程保留抢夺加成和空掉落概率。
    private static void applyLooting(JsonObject table, String path) {
        for (var value : table.getAsJsonArray("pools")) {
            var pool = value.getAsJsonObject();
            var entries = pool.getAsJsonArray("entries");
            var first = entries.get(0).getAsJsonObject();
            String firstId = first.get("name").getAsString();
            if (firstId.equals("minecraft:wither_skeleton_skull")) {
                pool.add("entries", JsonParser.parseString("""
                        [{"type":"minecraft:item","name":"minecraft:wither_skeleton_skull"}]
                        """));
                pool.add("conditions", JsonParser.parseString("""
                        [{"condition":"minecraft:random_chance_with_enchanted_bonus","enchantment":"minecraft:looting",
                        "unenchanted_chance":0.05,"enchanted_chance":{"type":"minecraft:linear","base":0.06,"per_level_above_first":0.01}}]
                        """));
                continue;
            }
            for (int index = 0; index < entries.size(); index++) {
                var entry = entries.get(index).getAsJsonObject();
                var name = entry.get("name").getAsString();
                if (name.equals(PREFIX + "awful_gun") || name.equals(PREFIX + "ancient_fire")) continue;
                var functions = entry.getAsJsonArray("functions");
                var range = functions.get(0).getAsJsonObject().getAsJsonObject("count");
                if (range.get("max").getAsInt() == 0) {
                    entry.addProperty("type", "minecraft:empty");
                    entry.remove("name");
                    entry.remove("functions");
                    continue;
                }
                if (name.equals("minecraft:ghast_tear")) {
                    range.addProperty("min", 2);
                    range.addProperty("max", 4);
                }
                if (name.equals("minecraft:blaze_rod") && path.endsWith("/reinforced_blaze.json")) {
                    range.addProperty("min", 2);
                    range.addProperty("max", 2);
                }
                functions.add(JsonParser.parseString("""
                        {"function":"minecraft:enchanted_count_increase","enchantment":"minecraft:looting",
                        "count":{"type":"minecraft:uniform","min":0,"max":1}}
                        """));
            }
        }
    }

    private static void normalizeCounts(JsonElement node) {
        if (node.isJsonArray()) node.getAsJsonArray().forEach(Conversion::normalizeCounts);
        if (!node.isJsonObject()) return;
        var obj = node.getAsJsonObject();
        if (obj.has("min") && obj.has("max") && obj.get("min").getAsInt() > obj.get("max").getAsInt()) {
            var low = obj.remove("max");
            obj.add("max", obj.remove("min"));
            obj.add("min", low);
        }
        obj.entrySet().forEach(entry -> normalizeCounts(entry.getValue()));
    }

    private static byte[] ownDrop(String name) {
        var table = JsonParser.parseString("""
                {"type":"minecraft:block","pools":[{"rolls":1,"entries":[{"type":"minecraft:item"}]}]}
                """).getAsJsonObject();
        var entry = table.getAsJsonArray("pools").get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject();
        entry.addProperty("name", PREFIX + name);
        var functions = new JsonArray();
        if (name.endsWith("_slab")) {
            var twice = JsonParser.parseString("""
                    {"function":"minecraft:set_count","count":2,"conditions":[
                      {"condition":"minecraft:block_state_property","properties":{"type":"double"}}]}
                    """).getAsJsonObject();
            twice.getAsJsonArray("conditions").get(0).getAsJsonObject().addProperty("block", PREFIX + name);
            functions.add(twice);
        }
        var decay = new JsonObject();
        decay.addProperty("function", "minecraft:explosion_decay");
        functions.add(decay);
        entry.add("functions", functions);
        return encode(table);
    }

    private static void tag(Map<String, byte[]> files, String name, Predicate<String> include) {
        files.put("tags/block/" + name + ".json", values(Catalog.BLOCKS.stream().filter(include).toArray(String[]::new)));
    }
}
