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

    public void reload() {
        artifacts.clear();
        registerDefaults();
        loadOverrides();
    }

    private void registerDefaults() {
        addSphere("athena", "Сфера Афина", "Легендарная", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNWRhNWMxZTllNTQxODI5ODBjYmM0NGE3N2FjZTFiMDgyNDAyZTNjNTNkYzBkY2EwOTEzMGUyZTZkYWNhYjA3OSJ9fX0=", List.of(b("MOVEMENT_SPEED", .15), b("ATTACK_SPEED", .15), b("ATTACK_DAMAGE", 3), b("MAX_HEALTH", -2)), null, 0);
        addSphere("abanta", "Сфера Абанты", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZDU3MGMxYmJkOGM0ZDA1ZDdiZWE2ZDk2MGUwYTZlYWI2MDBjOGViMjY2MzQ3OTkxNzZiMzExZGJmZjViMWI5OCJ9fX0=", List.of(b("LUCK", 1), b("MAX_HEALTH", 2)), null, 0);
        addSphere("skifa", "Сфера Скифа", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjY5NjNmNzllNWYwMTUzNmQwNGJlMThjOTkzMzBjZGFjZGVlOTFiMzIzMmJhZWJlNThiYWNhMDVmNDY0MGQxYSJ9fX0=", List.of(b("MOVEMENT_SPEED", .10), b("ATTACK_SPEED", .10), b("ARMOR", -2)), null, 0);
        addSphere("iaso", "Сфера Иасо", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMzJmZTJmMjRiNjk1OTY2Yjc3NGQ3OWFkNmY4ODIyOTA5YjlmYjRiYWViODA1NDIzMjJkODFiYmJhYjBlY2IxZiJ9fX0=", List.of(b("ARMOR", 1), b("ARMOR_TOUGHNESS", 1)), null, 0);
        addSphere("epiona", "Сфера Эпиона", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvYTYxYjk4ZDg5MzQ5MDBhMDhhYjdjMGQ2MGYzNDc2YzU2OWJmN2ZmNjM3MTk2ZGNlNjQ0ZThjYzRiN2JhMzI1YSJ9fX0=", List.of(b("ATTACK_DAMAGE", 3), b("ARMOR", -2)), null, 0);
        addSphere("sorana", "Сфера Сорана", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvY2RmZDViZjFmZjA1NDMxNDdjOWQ2NGU2ODc2MWRiNmU0YjcxMzJhYzY1OGYwYjhmNzk4MzFmYWQ5YzI4OWVjYSJ9fX0=", List.of(b("ATTACK_DAMAGE", 3), b("MAX_HEALTH", 2), b("ARMOR", -3)), null, 0);
        addSphere("filona", "Сфера Филона", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTNkZDYxZTQ4NDI2M2MzNGYxNzg3ZjY2MGNkNjAwYzI4Y2MyZmIwZGU2NTg5MDI3NDI5NGFjZDJjMzAzMjA2OCJ9fX0=", List.of(b("MAX_HEALTH", 2), b("ATTACK_SPEED", .20)), null, 0);
        addSphere("panakeia", "Сфера Панакея", "Легендарная", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvZWRiNWNlMGQ0NGMzZTgxMzhkYzJlN2U1MmMyODk3YmI4NzhlMWRiYzIyMGQ3MDY4OWM3YjZiMThkMzE3NWUwZiJ9fX0=", List.of(b("ATTACK_DAMAGE", 4), b("MAX_HEALTH", -2)), null, 0);
        addSphere("magma", "Сфера Магмы", "Эпическая", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvMTllY2JkY2I1NTQxMjNmYTRkMzE4NzY1MzhiYzdmYjI0NzQ5NGFlYTMyNWJkMjY1OTU2OTQ1MDVhZWJkMTBlZCJ9fX0=", List.of(b("ARMOR", 3), b("ARMOR_TOUGHNESS", 3), b("MOVEMENT_SPEED", -.10)), null, 0);
        addSphere("theurgy", "Сфера Теургия", "Легендарная", "Любая рука", "Старая сфера FunTime с оригинальными характеристиками.", "eyJ0ZXh0dXJlcyI6eyJTS0lOIjp7InVybCI6Imh0dHA6Ly90ZXh0dXJlcy5taW5lY3JhZnQubmV0L3RleHR1cmUvNjQxNDQ5MDk3YjRiNzlhOWY2Y2FmNjM0NDQxOGYyMDM0ZGU0YmI5NzFmZWI3YThlNGFhY2JmYjkwNWFjZGNlZiJ9fX0=", List.of(b("ATTACK_DAMAGE", 4), b("MAX_HEALTH", 4), b("ATTACK_SPEED", -.15)), null, 0);
        addTalisman("healer", "Талисман Лекаря", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("MAX_HEALTH", 6), b("ARMOR", -4)), null);
        addTalisman("manes", "Талисман Манеса", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_SPEED", .30), b("ATTACK_DAMAGE", -2)), null);
        addTalisman("krait", "Талисман Крайта", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 3), b("ARMOR", 2), b("ARMOR_TOUGHNESS", 2), b("ATTACK_SPEED", -.25)), null);
        addTalisman("hephaestus", "Талисман Гефеста", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 3), b("MAX_HEALTH", 2), b("ATTACK_SPEED", .20), b("MOVEMENT_SPEED", -.50)), null);
        addTalisman("fugu", "Талисман Фугу", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 6), b("MAX_HEALTH", -2), b("ARMOR", -4), b("ARMOR_TOUGHNESS", -4)), null);
        addTalisman("aegis", "Талисман Эгида", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ARMOR", 2), b("ARMOR_TOUGHNESS", 2)), null);
        addTalisman("dionysus", "Талисман Диониса", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 2), b("MOVEMENT_SPEED", .10), b("ATTACK_SPEED", .15)), null);
        addTalisman("hauberka", "Талисман Хауберка", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 5), b("ATTACK_SPEED", -.15)), null);
        addTalisman("cobra", "Талисман Кобры", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ATTACK_DAMAGE", 5), b("MAX_HEALTH", -4)), null);
        addTalisman("crusher", "Талисман Крушителя", "Легендарный", "Старый талисман FunTime с оригинальными характеристиками.", List.of(b("ARMOR", 2), b("ARMOR_TOUGHNESS", 2), b("ATTACK_DAMAGE", 3), b("MAX_HEALTH", 4)), null);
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
                    bonuses.add(b(attribute.toUpperCase(Locale.ROOT), section.getDouble(attribute)));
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

    private Bonus b(String attribute, double amount) {
        String operation = switch (attribute) {
            case "MOVEMENT_SPEED", "ATTACK_SPEED", "KNOCKBACK_RESISTANCE", "JUMP_STRENGTH" -> "ADD_SCALAR";
            default -> "ADD_NUMBER";
        };
        return new Bonus(attribute, amount, operation);
    }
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
        meta.setDisplayName(ru.example.newyear.util.ItemStyle.boldGradient("[★] " + artifact.name(), id.hashCode()));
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
