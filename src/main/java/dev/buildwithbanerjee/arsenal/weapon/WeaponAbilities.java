package dev.buildwithbanerjee.arsenal.weapon;

import dev.buildwithbanerjee.arsenal.ArsenalPlugin;
import org.bukkit.Color;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Snowball;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/**
 * The actual left click and right click abilities for all seven weapon types.
 * Every number comes from the weapon's section in weapons.yml.
 */
public class WeaponAbilities {

    private final ArsenalPlugin plugin;
    private final NamespacedKey projectileKey;
    private final NamespacedKey ownerWeaponKey;
    private boolean applyingDamage = false;

    public WeaponAbilities(ArsenalPlugin plugin) {
        this.plugin = plugin;
        this.projectileKey = new NamespacedKey(plugin, "projectile");
        this.ownerWeaponKey = new NamespacedKey(plugin, "projectile_weapon");
    }

    /** True while an ability is dealing damage, so the hit listener does not re-trigger abilities. */
    public boolean isApplyingDamage() {
        return applyingDamage;
    }

    public NamespacedKey projectileKey() {
        return projectileKey;
    }

    public NamespacedKey ownerWeaponKey() {
        return ownerWeaponKey;
    }

    public boolean left(Player player, Weapon weapon) {
        ConfigurationSection c = weapon.left();
        return switch (weapon.type()) {
            case LIGHTNING -> lightningStrike(player, c);
            case INFERNO -> fireball(player, weapon, c);
            case FROST -> iceShard(player, weapon, c);
            case SHADOW -> shadowStep(player, c);
            case VENOM -> venomDart(player, weapon, c);
            case EARTH -> shockwave(player, c);
            case ECLIPSE -> soulDrain(player, c);
        };
    }

    public boolean right(Player player, Weapon weapon) {
        ConfigurationSection c = weapon.right();
        return switch (weapon.type()) {
            case LIGHTNING -> weatherChange(player, weapon, c);
            case INFERNO -> flameNova(player, c);
            case FROST -> blizzard(player, c);
            case SHADOW -> shadowCloak(player, c);
            case VENOM -> toxicCloud(player, c);
            case EARTH -> earthquake(player, c);
            case ECLIPSE -> eclipse(player, weapon, c);
        };
    }

    // ------------------------------------------------------------------ helpers

    private void sound(Location loc, ConfigurationSection c, String def) {
        String key = c.getString("sound", def);
        if (key != null && !key.isEmpty() && loc.getWorld() != null) {
            loc.getWorld().playSound(loc, key, (float) c.getDouble("sound-volume", 1.0), (float) c.getDouble("sound-pitch", 1.0));
        }
    }

    /** Can this ability hurt that entity? Respects PvP settings, the world's PvP flag and game modes. */
    public boolean canHit(Player caster, Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity.equals(caster) || entity instanceof ArmorStand) {
            return false;
        }
        if (living.isDead() || living.isInvulnerable()) {
            return false;
        }
        if (entity instanceof Player target) {
            if (target.getGameMode() == GameMode.CREATIVE || target.getGameMode() == GameMode.SPECTATOR) {
                return false;
            }
            if (!plugin.getConfig().getBoolean("weapons.pvp", true) || !caster.getWorld().getPVP()) {
                return false;
            }
        }
        return true;
    }

    public void damage(LivingEntity target, double amount, Player source) {
        if (amount <= 0) {
            return;
        }
        applyingDamage = true;
        try {
            target.damage(amount, source);
        } finally {
            applyingDamage = false;
        }
    }

    private List<LivingEntity> nearby(Player caster, Location center, double radius) {
        List<LivingEntity> out = new ArrayList<>();
        if (center.getWorld() == null) {
            return out;
        }
        for (Entity e : center.getWorld().getNearbyEntities(center, radius, radius, radius)) {
            if (canHit(caster, e) && e.getLocation().distanceSquared(center) <= radius * radius) {
                out.add((LivingEntity) e);
            }
        }
        return out;
    }

    private Location targetLocation(Player player, double range) {
        World world = player.getWorld();
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult entityHit = world.rayTraceEntities(eye, dir, range, 0.6, e -> canHit(player, e));
        RayTraceResult blockHit = world.rayTraceBlocks(eye, dir, range);
        double entityDist = entityHit == null ? Double.MAX_VALUE : entityHit.getHitPosition().distance(eye.toVector());
        double blockDist = blockHit == null ? Double.MAX_VALUE : blockHit.getHitPosition().distance(eye.toVector());
        if (entityHit != null && entityHit.getHitEntity() != null && entityDist <= blockDist) {
            return entityHit.getHitEntity().getLocation();
        }
        if (blockHit != null) {
            return blockHit.getHitPosition().toLocation(world);
        }
        return eye.add(dir.multiply(range));
    }

    private void ring(Location center, Particle particle, double radius, int points) {
        World world = center.getWorld();
        if (world == null) {
            return;
        }
        for (int i = 0; i < points; i++) {
            double angle = 2 * Math.PI * i / points;
            Location p = center.clone().add(Math.cos(angle) * radius, 0.2, Math.sin(angle) * radius);
            world.spawnParticle(particle, p, 1, 0, 0, 0, 0);
        }
    }

    private void tagProjectile(Projectile projectile, String type, Weapon weapon) {
        projectile.getPersistentDataContainer().set(projectileKey, PersistentDataType.STRING, type);
        projectile.getPersistentDataContainer().set(ownerWeaponKey, PersistentDataType.STRING, weapon.id());
    }

    private PotionEffect effect(PotionEffectType type, ConfigurationSection c, String prefix, int defSeconds, int defLevel) {
        int seconds = c.getInt(prefix + "-seconds", defSeconds);
        int level = Math.max(1, c.getInt(prefix + "-level", defLevel));
        return new PotionEffect(type, seconds * 20, level - 1, false, true, true);
    }

    // ------------------------------------------------------------------ 1. Lightning Sword

    private boolean lightningStrike(Player player, ConfigurationSection c) {
        Location target = targetLocation(player, c.getDouble("range", 40));
        World world = player.getWorld();
        if (c.getBoolean("real-lightning", false)) {
            world.strikeLightning(target);
        } else {
            world.strikeLightningEffect(target);
        }
        double damage = c.getDouble("damage", 6.0);
        double radius = c.getDouble("radius", 2.5);
        int fire = c.getInt("fire-seconds", 2);
        for (LivingEntity e : nearby(player, target, radius)) {
            damage(e, damage, player);
            if (fire > 0) {
                e.setFireTicks(fire * 20);
            }
        }
        world.spawnParticle(Particle.ELECTRIC_SPARK, target, 40, 0.6, 1.0, 0.6, 0.1);
        return true;
    }

    private boolean weatherChange(Player player, Weapon weapon, ConfigurationSection c) {
        World world = player.getWorld();
        int durationTicks = c.getInt("weather-duration-seconds", 600) * 20;
        String newWeather;
        if (world.hasStorm()) {
            world.setStorm(false);
            world.setThundering(false);
            world.setClearWeatherDuration(durationTicks);
            newWeather = plugin.messages().raw("weather.clear");
        } else {
            world.setStorm(true);
            world.setThundering(c.getBoolean("thunder", true));
            world.setWeatherDuration(durationTicks);
            if (c.getBoolean("thunder", true)) {
                world.setThunderDuration(durationTicks);
            }
            newWeather = plugin.messages().raw("weather.storm");
        }
        sound(player.getLocation(), c, "entity.lightning_bolt.thunder");
        world.spawnParticle(Particle.CLOUD, player.getLocation().add(0, 2, 0), 60, 1.5, 0.5, 1.5, 0.02);
        if (c.getBoolean("broadcast", true)) {
            plugin.getServer().broadcastMessage(plugin.messages().get("weather.broadcast",
                    "player", player.getName(), "weapon", dev.buildwithbanerjee.arsenal.util.Text.color(weapon.displayName()),
                    "weather", newWeather, "world", world.getName()));
        }
        return true;
    }

    // ------------------------------------------------------------------ 2. Inferno Blade

    private boolean fireball(Player player, Weapon weapon, ConfigurationSection c) {
        Vector velocity = player.getEyeLocation().getDirection().multiply(c.getDouble("speed", 1.6));
        SmallFireball ball = player.launchProjectile(SmallFireball.class, velocity);
        ball.setIsIncendiary(c.getBoolean("ignite-blocks", false));
        ball.setYield(0f);
        tagProjectile(ball, "fireball", weapon);
        sound(player.getLocation(), c, "entity.blaze.shoot");
        return true;
    }

    private boolean flameNova(Player player, ConfigurationSection c) {
        double radius = c.getDouble("radius", 6);
        double damage = c.getDouble("damage", 8);
        int fire = c.getInt("fire-seconds", 5);
        Location center = player.getLocation();
        for (LivingEntity e : nearby(player, center, radius)) {
            damage(e, damage, player);
            e.setFireTicks(fire * 20);
            Vector push = e.getLocation().toVector().subtract(center.toVector()).normalize().multiply(0.8).setY(0.35);
            if (Double.isFinite(push.getX())) {
                e.setVelocity(push);
            }
        }
        for (double r = 1; r <= radius; r += 1) {
            ring(center, Particle.FLAME, r, (int) (r * 12));
        }
        sound(center, c, "entity.blaze.shoot");
        return true;
    }

    // ------------------------------------------------------------------ 3. Frost Fang

    private boolean iceShard(Player player, Weapon weapon, ConfigurationSection c) {
        Vector velocity = player.getEyeLocation().getDirection().multiply(c.getDouble("speed", 2.0));
        Snowball shard = player.launchProjectile(Snowball.class, velocity);
        tagProjectile(shard, "ice", weapon);
        sound(player.getLocation(), c, "block.glass.break");
        return true;
    }

    private boolean blizzard(Player player, ConfigurationSection c) {
        double radius = c.getDouble("radius", 7);
        double damage = c.getDouble("damage", 4);
        Location center = player.getLocation();
        for (LivingEntity e : nearby(player, center, radius)) {
            damage(e, damage, player);
            e.addPotionEffect(effect(PotionEffectType.SLOWNESS, c, "slowness", 6, 4));
            e.setFreezeTicks(Math.max(e.getFreezeTicks(), c.getInt("freeze-seconds", 6) * 20 + 140));
        }
        player.getWorld().spawnParticle(Particle.SNOWFLAKE, center.clone().add(0, 1, 0), 250, radius / 2, 1.5, radius / 2, 0.02);
        sound(center, c, "entity.player.hurt_freeze");
        return true;
    }

    // ------------------------------------------------------------------ 4. Shadow Reaper

    private boolean shadowStep(Player player, ConfigurationSection c) {
        double distance = c.getDouble("distance", 8);
        Location eye = player.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        RayTraceResult hit = player.getWorld().rayTraceBlocks(eye, dir, distance);
        double max = hit == null ? distance : Math.max(0, hit.getHitPosition().distance(eye.toVector()) - 1.0);
        Location start = player.getLocation();
        Vector flat = dir.clone();
        for (double d = max; d >= 1; d -= 0.5) {
            Location candidate = start.clone().add(flat.clone().multiply(d));
            Block feet = candidate.getBlock();
            Block head = feet.getRelative(0, 1, 0);
            if (feet.isPassable() && head.isPassable()) {
                candidate.setYaw(start.getYaw());
                candidate.setPitch(start.getPitch());
                player.getWorld().spawnParticle(Particle.PORTAL, start.clone().add(0, 1, 0), 60, 0.3, 0.8, 0.3, 0.3);
                player.teleport(candidate);
                player.setFallDistance(0);
                player.getWorld().spawnParticle(Particle.LARGE_SMOKE, candidate.clone().add(0, 1, 0), 30, 0.3, 0.6, 0.3, 0.02);
                sound(candidate, c, "entity.enderman.teleport");
                return true;
            }
        }
        plugin.messages().actionBar(player, "weapon.no-space");
        return false;
    }

    private boolean shadowCloak(Player player, ConfigurationSection c) {
        player.addPotionEffect(effect(PotionEffectType.INVISIBILITY, c, "invisibility", 10, 1));
        player.addPotionEffect(effect(PotionEffectType.SPEED, c, "speed", 10, 2));
        double radius = c.getDouble("blind-radius", 6);
        for (LivingEntity e : nearby(player, player.getLocation(), radius)) {
            e.addPotionEffect(effect(PotionEffectType.BLINDNESS, c, "blindness", 4, 1));
        }
        player.getWorld().spawnParticle(Particle.SQUID_INK, player.getLocation().add(0, 1, 0), 80, 1.2, 1, 1.2, 0.05);
        sound(player.getLocation(), c, "entity.illusioner.cast_spell");
        return true;
    }

    // ------------------------------------------------------------------ 5. Venom Edge

    private boolean venomDart(Player player, Weapon weapon, ConfigurationSection c) {
        Vector velocity = player.getEyeLocation().getDirection().multiply(c.getDouble("speed", 2.5));
        Arrow dart = player.launchProjectile(Arrow.class, velocity);
        dart.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        dart.setDamage(c.getDouble("arrow-damage", 2.0));
        dart.setColor(Color.fromRGB(80, 200, 60));
        tagProjectile(dart, "venom", weapon);
        sound(player.getLocation(), c, "entity.arrow.shoot");
        return true;
    }

    private boolean toxicCloud(Player player, ConfigurationSection c) {
        final Location center = player.getLocation().clone();
        final double radius = c.getDouble("radius", 5);
        final int seconds = c.getInt("duration-seconds", 8);
        final double tickDamage = c.getDouble("damage-per-second", 1.0);
        final Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(90, 200, 40), 1.6f);
        sound(center, c, "entity.splash_potion.break");
        new BukkitRunnable() {
            int ticks = 0;

            @Override
            public void run() {
                if (ticks >= seconds * 20 || center.getWorld() == null || !player.isOnline()) {
                    cancel();
                    return;
                }
                center.getWorld().spawnParticle(Particle.DUST, center.clone().add(0, 0.6, 0), 60,
                        radius / 2, 0.4, radius / 2, 0, dust);
                if (ticks % 20 == 0) {
                    for (LivingEntity e : nearby(player, center, radius)) {
                        e.addPotionEffect(effect(PotionEffectType.POISON, c, "poison", 3, 2));
                        damage(e, tickDamage, player);
                    }
                }
                ticks += 10;
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    // ------------------------------------------------------------------ 6. Earthshaker

    private boolean shockwave(Player player, ConfigurationSection c) {
        double range = c.getDouble("range", 6);
        double damage = c.getDouble("damage", 5);
        double power = c.getDouble("knockback", 1.4);
        Location origin = player.getLocation();
        Vector look = origin.getDirection().setY(0).normalize();
        for (LivingEntity e : nearby(player, origin, range)) {
            Vector to = e.getLocation().toVector().subtract(origin.toVector()).setY(0);
            if (to.lengthSquared() < 0.01 || to.normalize().dot(look) < 0.5) {
                continue;
            }
            damage(e, damage, player);
            e.setVelocity(look.clone().multiply(power).setY(0.45));
        }
        for (double d = 1; d <= range; d += 0.75) {
            Location p = origin.clone().add(look.clone().multiply(d));
            player.getWorld().spawnParticle(Particle.CLOUD, p.add(0, 0.2, 0), 6, 0.4, 0.1, 0.4, 0.01);
        }
        sound(origin, c, "entity.generic.explode");
        return true;
    }

    private boolean earthquake(Player player, ConfigurationSection c) {
        double radius = c.getDouble("radius", 8);
        double damage = c.getDouble("damage", 7);
        double launch = c.getDouble("launch-power", 1.1);
        Location center = player.getLocation();
        for (LivingEntity e : nearby(player, center, radius)) {
            damage(e, damage, player);
            e.setVelocity(new Vector(0, launch, 0));
            e.addPotionEffect(effect(PotionEffectType.SLOWNESS, c, "slowness", 4, 2));
        }
        player.getWorld().spawnParticle(Particle.EXPLOSION, center, 12, radius / 3, 0.3, radius / 3, 0);
        for (double r = 1; r <= radius; r += 1.5) {
            ring(center, Particle.CLOUD, r, (int) (r * 10));
        }
        sound(center, c, "entity.generic.explode");
        return true;
    }

    // ------------------------------------------------------------------ 7. Eclipse Scythe

    private boolean soulDrain(Player player, ConfigurationSection c) {
        double range = c.getDouble("range", 12);
        Location eye = player.getEyeLocation();
        RayTraceResult hit = player.getWorld().rayTraceEntities(eye, eye.getDirection(), range, 0.8, e -> canHit(player, e));
        if (hit == null || !(hit.getHitEntity() instanceof LivingEntity target)) {
            plugin.messages().actionBar(player, "weapon.no-target");
            return false;
        }
        RayTraceResult wall = player.getWorld().rayTraceBlocks(eye, eye.getDirection(),
                eye.distance(target.getEyeLocation()));
        if (wall != null) {
            plugin.messages().actionBar(player, "weapon.no-target");
            return false;
        }
        double damage = c.getDouble("damage", 6);
        damage(target, damage, player);
        double heal = damage * c.getDouble("heal-percent", 50) / 100.0;
        @SuppressWarnings("deprecation")
        double max = player.getMaxHealth();
        player.setHealth(Math.min(max, player.getHealth() + heal));
        Vector step = target.getLocation().add(0, 1, 0).toVector().subtract(player.getLocation().add(0, 1, 0).toVector());
        double length = step.length();
        step.normalize().multiply(0.4);
        Location p = player.getLocation().add(0, 1, 0);
        for (double d = 0; d < length; d += 0.4) {
            player.getWorld().spawnParticle(Particle.SOUL, p, 1, 0, 0, 0, 0);
            p.add(step);
        }
        sound(player.getLocation(), c, "particle.soul_escape");
        return true;
    }

    private boolean eclipse(Player player, Weapon weapon, ConfigurationSection c) {
        World world = player.getWorld();
        long time = world.getTime();
        boolean isDay = time < 12300 || time > 23850;
        world.setTime(isDay ? c.getLong("night-time", 14000) : c.getLong("day-time", 1000));
        player.addPotionEffect(effect(PotionEffectType.STRENGTH, c, "strength", 15, 1));
        player.addPotionEffect(effect(PotionEffectType.REGENERATION, c, "regeneration", 8, 1));
        world.spawnParticle(Particle.SOUL_FIRE_FLAME, player.getLocation().add(0, 1, 0), 100, 1.5, 1.5, 1.5, 0.05);
        sound(player.getLocation(), c, "entity.wither.spawn");
        if (c.getBoolean("broadcast", true)) {
            plugin.getServer().broadcastMessage(plugin.messages().get("eclipse.broadcast",
                    "player", player.getName(), "weapon", dev.buildwithbanerjee.arsenal.util.Text.color(weapon.displayName()),
                    "time", plugin.messages().raw(isDay ? "eclipse.night" : "eclipse.day"), "world", world.getName()));
        }
        return true;
    }

    // ------------------------------------------------------------------ projectile hits

    public void onProjectileHit(Projectile projectile, Entity hitEntity) {
        String type = projectile.getPersistentDataContainer().get(projectileKey, PersistentDataType.STRING);
        String weaponId = projectile.getPersistentDataContainer().get(ownerWeaponKey, PersistentDataType.STRING);
        if (type == null || !(projectile.getShooter() instanceof Player shooter)) {
            return;
        }
        Weapon weapon = plugin.weapons().get(weaponId);
        if (weapon == null) {
            return;
        }
        ConfigurationSection c = weapon.left();
        Location at = hitEntity != null ? hitEntity.getLocation() : projectile.getLocation();
        switch (type) {
            case "fireball" -> {
                double radius = c.getDouble("splash-radius", 2.0);
                for (LivingEntity e : nearby(shooter, at, radius)) {
                    damage(e, c.getDouble("damage", 5), shooter);
                    e.setFireTicks(c.getInt("fire-seconds", 4) * 20);
                }
                at.getWorld().spawnParticle(Particle.FLAME, at, 30, 0.5, 0.5, 0.5, 0.05);
            }
            case "ice" -> {
                if (hitEntity != null && canHit(shooter, hitEntity)) {
                    LivingEntity e = (LivingEntity) hitEntity;
                    damage(e, c.getDouble("damage", 4), shooter);
                    e.addPotionEffect(effect(PotionEffectType.SLOWNESS, c, "slowness", 3, 2));
                    e.setFreezeTicks(Math.max(e.getFreezeTicks(), c.getInt("freeze-seconds", 3) * 20 + 140));
                }
                at.getWorld().spawnParticle(Particle.SNOWFLAKE, at, 25, 0.4, 0.4, 0.4, 0.02);
            }
            case "venom" -> {
                if (hitEntity != null && canHit(shooter, hitEntity)) {
                    ((LivingEntity) hitEntity).addPotionEffect(effect(PotionEffectType.POISON, c, "poison", 5, 2));
                }
                projectile.remove();
            }
            default -> {
            }
        }
    }
}
