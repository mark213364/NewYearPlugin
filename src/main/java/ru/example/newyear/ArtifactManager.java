package ru.example.newyear;

import com.destroystokyo.paper.profile.PlayerProfile;
import com.destroystokyo.paper.profile.ProfileProperty;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class ArtifactManager implements Listener {
    public enum Kind { SPHERE, TALISMAN }

    public record Bonus(String attribute, double amount, String operation) {}
    public record Artifact(String id, String name, String rarity, String slot, String description,
                           Material material, String texture, List<Bonus> bonuses,
                           PotionEffectType effect, int amplifier) {}

    private final NewYearPlugin plugin;
    private final NamespacedKey artifactKey;
    private final Map<String, Artifact> artifacts = new LinkedHashMap<>();
    private BukkitTask task;

    public ArtifactManager(NewYearPlugin plugin) {
        this.plugin = plugin;
        this.artifactKey = new NamespacedKey(plugin, "winter_artifact");
        registerDefaults();
        loadOverrides();
        startEffects();
    }

    private void registerDefaults() {
        addSphere("frost", "Сфера вечной стужи", "Легендарная", "Любая рука",
                "Холод древних времён застыл внутри этой сферы.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzU1N2M0YzYyYzYyYWEwZmU0NTg5ZTZiNDFjMDA0NzgzMmY1MDA4MzgyY2YyODIzZGQ5MGQzZTZiZmM5NDJhZiJ9fX0=",
                List.of(b("MOVEMENT_SPEED", .04), b("ARMOR", 1), b("KNOCKBACK_RESISTANCE", .05)), PotionEffectType.SLOW_FALLING, 0);
        addSphere("snow_spirit", "Сфера снежного духа", "Эпическая", "Любая рука",
                "Лёгкая, как первый снег, и полная зимней энергии.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMjk5MmMyZWNmZTI4MTk2MWM3Mjc2NzRjNjM0NjUwYzIxM2U4Zjc0NGI0ZThmNDMxNzQ3OTU4Yjg2NjMyODBlMiJ9fX0=",
                List.of(b("MOVEMENT_SPEED", .06), b("MAX_HEALTH", 2)), PotionEffectType.NIGHT_VISION, 0);
        addSphere("wind", "Сфера ветрового странника", "Эпическая", "Любая рука",
                "Ветер помогает своему владельцу двигаться быстрее.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWIyNGQ1NzhkYWYxZTg2MjRiNjJjZDY0Nzg2NDUyMmEyNmJmY2RjMDJiYWMxMTAyZjljMWQ5ZDgyZDdiMjVkMiJ9fX0=",
                List.of(b("MOVEMENT_SPEED", .08), b("JUMP_STRENGTH", .05), b("ATTACK_SPEED", 1.0), b("ATTACK_DAMAGE", 1.5)), PotionEffectType.SPEED, 0);
        addSphere("quartz", "Сфера кварцевой стойкости", "Редкая", "Любая рука",
                "Кварцевая оболочка укрепляет защиту владельца.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMWQ5ZDJiNWEwNjQxZjNhN2Q3YWFhYmNhYmYyOTRkNmVlMGY5ZDY2MjE2M2Y1MTYyNmFiODIzNTA5NGMyM2NlYyJ9fX0=",
                List.of(b("ARMOR", 2), b("ARMOR_TOUGHNESS", 1)), PotionEffectType.RESISTANCE, 0);
        addSphere("moon", "Сфера лунного света", "Редкая", "Любая рука",
                "Свет луны помогает видеть даже в глубокой темноте.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTdlZmY3Zjc5YjFkNzQxMzJhNWYzY2U4NjE3MmUwMzdiNGY2MjM3NDliMDc2M2RlYjZmNjdhZjIzN2M3N2Q0MyJ9fX0=",
                List.of(b("MOVEMENT_SPEED", .03), b("ARMOR", 1), b("MAX_HEALTH", 1)), PotionEffectType.NIGHT_VISION, 0);
        addSphere("pure_energy", "Сфера чистой энергии", "Эпическая", "Любая рука",
                "Чистая энергия поддерживает жизненные силы.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNzc4MmRhMjI0MzUxZjYzNWZkODYzMWY2NWM2YzBjZjg0N2M2NGFmYjkzMWY1YzdjMWQ5NWJjMjg2NjVkNzUzIn19fQ==",
                List.of(b("MAX_HEALTH", 2), b("MOVEMENT_SPEED", .03)), PotionEffectType.REGENERATION, 0);
        addSphere("pearl", "Сфера древней жемчужины", "Легендарная", "Любая рука",
                "Древняя жемчужина хранит силу глубин.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTliZjA2MWM1NmVhYWYxMmNjOGE0OTA5OWM3NWI2Y2QwNTRjOWIyYWFkMDgwNDIyZDY2YWY3MjlhZTQ3N2ZmZiJ9fX0=",
                List.of(b("ARMOR", 1), b("ARMOR_TOUGHNESS", 1), b("KNOCKBACK_RESISTANCE", .05)), PotionEffectType.WATER_BREATHING, 0);
        addSphere("ice_heart", "Сфера ледяного сердца", "Легендарная", "Любая рука",
                "Непоколебимое ледяное сердце защищает от опасностей.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZTExNWM3OTY4ZWMzNzcxZWU5ZmY2YWU2YmNhMmQ1YmEzOTYyYWE3MjdhNGZhOGQzNzYwOGU0YzliZjE1MTJiYiJ9fX0=",
                List.of(b("MAX_HEALTH", 2), b("ARMOR", 1)), PotionEffectType.RESISTANCE, 0);
        addSphere("golem", "Сфера каменного голема", "Легендарная", "Любая рука",
                "Тяжёлая сила камня делает владельца почти незыблемым.",
                "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvN2JlNmRkOGQ0NTY4YjVjZGY4ZjA1YzM1ODE0OTFkNDFiNDA5OWI4ZjBkNGIxZjUyYzUxNzkwOGE4MzA0YzY2MyJ9fX0=",
                List.of(b("ARMOR", 3), b("ARMOR_TOUGHNESS", 2), b("KNOCKBACK_RESISTANCE", .10), b("MOVEMENT_SPEED", -.03), b("ATTACK_DAMAGE", 2.5)), PotionEffectType.SLOWNESS, 0);

        addTalisman("ember_talisman", "Талисман тлеющего угля", "Редкий",
                "Тёплый оберег защищает от пламени.", List.of(b("MAX_HEALTH", 1), b("ARMOR", 1)), PotionEffectType.FIRE_RESISTANCE);
        addTalisman("swift_talisman", "Талисман быстрого шага", "Эпический",
                "Оберег ветра ускоряет движения.", List.of(b("MOVEMENT_SPEED", .05), b("JUMP_STRENGTH", .03)), PotionEffectType.SPEED);
        addTalisman("guardian_talisman", "Талисман хранителя", "Легендарный",
                "Древний знак усиливает защиту.", List.of(b("ARMOR", 2), b("KNOCKBACK_RESISTANCE", .08), b("ATTACK_DAMAGE", 2.0)), PotionEffectType.RESISTANCE);
        addTalisman("fortune_talisman", "Талисман удачи", "Редкий",
                "Небольшой оберег, наполненный удачей.", List.of(b("LUCK", 1), b("MAX_HEALTH", 1)), PotionEffectType.LUCK);
    }


    private void loadOverrides() {
        var settings = plugin.getConfigManager().getSettings();
        for (Map.Entry<String, Artifact> entry : new ArrayList<>(artifacts.entrySet())) {
            String path = "artifacts.definitions." + entry.getKey();
            if (!settings.isConfigurationSection(path)) continue;
            Artifact base = entry.getValue();
            String name = settings.getString(path + ".name", base.name());
            String rarity = settings.getString(path + ".rarity", base.rarity());
            String slot = settings.getString(path + ".slot", base.slot());
            String description = settings.getString(path + ".description", base.description());
            List<Bonus> bonuses = new ArrayList<>();
            var section = settings.getConfigurationSection(path + ".attributes");
            if (section != null) {
                for (String attribute : section.getKeys(false)) {
                    bonuses.add(new Bonus(attribute.toUpperCase(Locale.ROOT),
                            section.getDouble(attribute), "ADD_NUMBER"));
                }
            } else {
                bonuses.addAll(base.bonuses());
            }
            PotionEffectType effect = base.effect();
            String effectName = settings.getString(path + ".effect");
            if (effectName != null) {
                PotionEffectType configured = PotionEffectType.getByName(effectName.toUpperCase(Locale.ROOT));
                if (configured != null) effect = configured;
            }
            int amplifier = Math.max(0, settings.getInt(path + ".amplifier", base.amplifier()));
            artifacts.put(entry.getKey(), new Artifact(base.id(), name, rarity, slot, description,
                    base.material(), base.texture(), List.copyOf(bonuses), effect, amplifier));
        }
    }

    private Bonus b(String attribute, double amount) { return new Bonus(attribute, amount, "ADD_NUMBER"); }
    private void addSphere(String id, String name, String rarity, String slot, String description,
                           String texture, List<Bonus> bonuses, PotionEffectType effect, int amplifier) {
        artifacts.put(id, new Artifact(id, name, rarity, slot, description, Material.PLAYER_HEAD, texture, bonuses, effect, amplifier));
    }
    private void addTalisman(String id, String name, String rarity, String description,
                             List<Bonus> bonuses, PotionEffectType effect) {
        artifacts.put(id, new Artifact(id, name, rarity, "Любая рука", description,
                Material.TOTEM_OF_UNDYING, null, bonuses, effect, 0));
    }

    public Collection<Artifact> all() { return Collections.unmodifiableCollection(artifacts.values()); }
    public Artifact get(String id) { return artifacts.get(id); }
    @EventHandler(ignoreCancelled = true)
    public void onArtifactPlace(BlockPlaceEvent event) {
        if (isArtifact(event.getItemInHand())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cАртефакты нельзя ставить на землю. Держи их в руке.");
        }
    }

    public boolean isArtifact(ItemStack item) { return getId(item) != null; }
    public String getId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        return item.getItemMeta().getPersistentDataContainer().get(artifactKey, PersistentDataType.STRING);
    }
    public Kind kind(Artifact artifact) { return artifact.material() == Material.PLAYER_HEAD ? Kind.SPHERE : Kind.TALISMAN; }

    public ItemStack createItem(String id) {
        Artifact artifact = artifacts.get(id);
        if (artifact == null) return new ItemStack(Material.BARRIER);
        ItemStack item = new ItemStack(artifact.material());
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        if (artifact.texture() != null && meta instanceof SkullMeta skull) {
            PlayerProfile profile = Bukkit.createProfile(UUID.nameUUIDFromBytes(("newyear:" + id).getBytes()));
            profile.setProperty(new ProfileProperty("textures", artifact.texture()));
            skull.setPlayerProfile(profile);
            meta = skull;
        }
        meta.getPersistentDataContainer().set(artifactKey, PersistentDataType.STRING, id);
        meta.setDisplayName("§l✦ " + artifact.name() + " ✦");
        List<String> lore = new ArrayList<>();
        lore.add("§8━━━━━━━━━━━━━━━━━━━━");
        lore.add("§6✧ " + artifact.rarity().toUpperCase(Locale.ROOT) + " АРТЕФАКТ");
        lore.add("§7Тип: " + (kind(artifact) == Kind.SPHERE ? "Сфера" : "Талисман"));
        lore.add("§7Слот: " + artifact.slot());
        lore.add("§8");
        lore.add("§b✦ АТРИБУТЫ");
        for (Bonus bonus : artifact.bonuses()) lore.add("§a+ " + attributeLabel(bonus.attribute()) + ": " + format(bonus.amount(), bonus.attribute()));
        lore.add("§8");
        lore.add("§d✧ МАГИЧЕСКИЙ ЭФФЕКТ");
        lore.add("§e" + effectLabel(artifact.effect()));
        lore.add("§8");
        lore.add("§7" + artifact.description());
        lore.add("§8━━━━━━━━━━━━━━━━━━━━");
        lore.add("§6Получение: Золотая рулетка");
        meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private String format(double value, String attribute) {
        if (attribute.equals("MOVEMENT_SPEED") || attribute.equals("KNOCKBACK_RESISTANCE")
                || attribute.equals("JUMP_STRENGTH") || attribute.equals("SNEAKING_SPEED")) return String.format(Locale.US, "%.0f%%", value * 100);
        return String.format(Locale.US, "%+.1f", value);
    }
    private String attributeLabel(String key) {
        return switch (key) {
            case "MOVEMENT_SPEED" -> "Скорость движения";
            case "MAX_HEALTH" -> "Максимальное здоровье";
            case "ARMOR" -> "Броня";
            case "ARMOR_TOUGHNESS" -> "Твёрдость брони";
            case "KNOCKBACK_RESISTANCE" -> "Сопротивление отбрасыванию";
            case "JUMP_STRENGTH" -> "Сила прыжка";
            case "ATTACK_SPEED" -> "Скорость атаки";
            case "ATTACK_DAMAGE" -> "Урон атаки";
            case "MINING_EFFICIENCY" -> "Эффективность копания";
            case "BLOCK_INTERACTION_RANGE" -> "Дальность взаимодействия с блоками";
            case "ENTITY_INTERACTION_RANGE" -> "Дальность атаки";
            case "LUCK" -> "Удача";
            default -> key;
        };
    }
    private String effectLabel(PotionEffectType effect) {
        if (effect == null) return "Нет";
        return switch (effect.getKey().getKey()) {
            case "slow_falling" -> "Замедление падения I";
            case "night_vision" -> "Ночное зрение";
            case "speed" -> "Скорость I";
            case "resistance" -> "Сопротивление I";
            case "regeneration" -> "Регенерация I";
            case "water_breathing" -> "Подводное дыхание";
            case "slowness" -> "Медлительность I";
            case "fire_resistance" -> "Огнестойкость";
            case "luck" -> "Удача";
            default -> effect.getKey().getKey();
        };
    }

    private void startEffects() {
        task = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player player : Bukkit.getOnlinePlayers()) {
                removeOurModifiers(player);
                Artifact mainHand = artifactIn(player.getInventory().getItemInMainHand());
                Artifact offHand = artifactIn(player.getInventory().getItemInOffHand());
                apply(player, mainHand, "main_hand");
                apply(player, offHand, "off_hand");
                if (mainHand != null) plugin.getProgressManager().recordArtifactUse(player, mainHand.id());
                if (offHand != null) plugin.getProgressManager().recordArtifactUse(player, offHand.id());
            }
        }, 1L, 20L);
    }

    private Artifact artifactIn(ItemStack item) {
        return artifacts.get(getId(item));
    }
    private void removeOurModifiers(Player player) {
        for (Attribute attribute : Attribute.values()) {
            AttributeInstance instance = player.getAttribute(attribute);
            if (instance == null) continue;
            for (AttributeModifier modifier : new ArrayList<>(instance.getModifiers())) {
                if (modifier.getKey().getNamespace().equals(plugin.getName().toLowerCase(Locale.ROOT))) {
                    instance.removeModifier(modifier);
                }
            }
        }
    }
    private void apply(Player player, Artifact artifact, String hand) {
        if (artifact == null) return;
        for (Bonus bonus : artifact.bonuses()) {
            try {
                Attribute attribute = Attribute.valueOf(bonus.attribute());
                AttributeInstance instance = player.getAttribute(attribute);
                if (instance == null) continue;
                AttributeModifier.Operation operation = AttributeModifier.Operation.valueOf(bonus.operation());
                instance.addModifier(new AttributeModifier(new NamespacedKey(plugin, "artifact_" + hand + "_" + artifact.id() + "_" + bonus.attribute().toLowerCase(Locale.ROOT)),
                        bonus.amount(), operation));
            } catch (IllegalArgumentException ignored) {
                plugin.getLogger().warning("Unsupported artifact attribute: " + bonus.attribute());
            }
        }
        PotionEffectType effect = artifact.effect();
        if (effect != null) {
            PotionEffect current = player.getPotionEffect(effect);
            if (current == null || current.getAmplifier() <= artifact.amplifier()) {
                player.addPotionEffect(new PotionEffect(effect, 45, artifact.amplifier(), true, false, true), true);
            }
        }
    }

    public void stop() {
        if (task != null) task.cancel();
        for (Player player : Bukkit.getOnlinePlayers()) removeOurModifiers(player);
    }
}
