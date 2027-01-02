package com.bruz.factions.core;

import java.util.*;

/** Registry-independent config. Ordered tag rules, exact entity and TaCZ pack IDs. */
public final class RaidRules {
    public int defaultHealth = 60;
    public Map<String,Integer> tags = new LinkedHashMap<>();
    public Map<String,Integer> blocks = new LinkedHashMap<>();
    public Map<String,Integer> damage = new LinkedHashMap<>();
    public Map<String,Integer> entities = new LinkedHashMap<>();
    public Map<String,Integer> guns = new LinkedHashMap<>();
    public Map<String,Integer> ammo = new LinkedHashMap<>();

    public RaidRules() {
        tags.put("bruzfactions:si/indestructible", -1);
        tags.put("bruzfactions:si/anchors", 100);
        tags.put("bruzfactions:si/armour", 300);
        tags.put("bruzfactions:si/obsidian", 300);
        tags.put("bruzfactions:si/fragile", 20);
        tags.put("bruzfactions:si/metal", 100);
        tags.put("bruzfactions:si/wood", 40);
        tags.put("bruzfactions:si/stone", 60);
        damage.put("tnt", 5);
        damage.put("small_explosive", 10);
        damage.put("rocket", 30);
        damage.put("autocannon", 1);
        damage.put("shell", 30);
        damage.put("he_shell", 50);
        damage.put("siege", 70);
        damage.put("small_arms", 0);
        damage.put("unknown_explosion", 10);
    }

    public void validate() {
        checkHealth(defaultHealth);
        tags.forEach((key,v) -> { checkId(key); checkHealth(v); });
        blocks.forEach((key,v) -> { checkId(key); checkHealth(v); });
        for (var map : List.of(entities, guns, ammo))
            map.forEach((key,v) -> { checkId(key); checkDamage(v); });
        if (!damage.keySet().equals(new RaidRules().damage.keySet()))
            throw new IllegalArgumentException("Missing or unknown damage category");
        damage.values().forEach(RaidRules::checkDamage);
    }

    private static void checkId(String key) {
        if (!key.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) throw new IllegalArgumentException("Invalid ID " + key);
    }
    private static void checkHealth(int hp) {
        if (hp != -1 && (hp < 1 || hp > IntegrityLedger.LIMIT)) throw new IllegalArgumentException("Invalid HP " + hp);
    }
    private static void checkDamage(int value) {
        if (value < 0 || value > IntegrityLedger.LIMIT) throw new IllegalArgumentException("Invalid damage " + value);
    }

    public int power(String id, String gun, String round, boolean explosive, boolean cannon) {
        if (round != null && ammo.containsKey(round)) return ammo.get(round);
        if (gun != null && guns.containsKey(gun)) return guns.get(gun);
        if (entities.containsKey(id)) return entities.get(id);
        String category = switch (id) {
            case "minecraft:tnt", "minecraft:tnt_minecart" -> "tnt";
            case "minecraft:creeper", "minecraft:end_crystal", "minecraft:fireball",
                 "minecraft:wither_skull", "createbigcannons:primed_propellant" -> "small_explosive";
            case "createbigcannons:he_shell" -> "he_shell";
            case "createbigcannons:ap_shell", "createbigcannons:ap_shot" -> "siege";
            case "createbigcannons:machine_gun_bullet", "createbigcannons:grapeshot_burst",
                 "createbigcannons:shrapnel_burst", "createbigcannons:flak_burst" -> "small_arms";
            default -> {
                if (id.startsWith("tacz:")) yield explosive ? "rocket" : "small_arms";
                if (cannon || id.startsWith("createbigcannons:") || id.startsWith("cbc_at:")) {
                    if (id.contains("autocannon")) yield "autocannon";
                    if (id.contains("rocket") || id.contains("missile")) yield "rocket";
                    if (id.contains("siege")) yield "siege";
                    if (id.contains("he_shell")) yield "he_shell";
                    yield "shell";
                }
                yield explosive ? "unknown_explosion" : "small_arms";
            }
        };
        return damage.get(category);
    }
}
