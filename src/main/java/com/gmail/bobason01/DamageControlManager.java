package com.gmail.bobason01;

import me.clip.placeholderapi.PlaceholderAPI;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

public class DamageControlManager extends JavaPlugin implements Listener {

    private static final int CAUSE_COUNT = EntityDamageEvent.DamageCause.values().length;
    private DamageMeta[] metas = new DamageMeta[CAUSE_COUNT];
    private boolean usePAPI;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadDamageConfig();
        Bukkit.getPluginManager().registerEvents(this, this);
        usePAPI = Bukkit.getPluginManager().isPluginEnabled("PlaceholderAPI");
    }

    private void loadDamageConfig() {
        FileConfiguration cfg = getConfig();
        for (int i = 0; i < CAUSE_COUNT; i++) metas[i] = null;

        for (String entry : cfg.getStringList("DamageControl")) {
            String[] segs = entry.split("\\|");
            if (segs.length == 0) continue;
            String[] hdr = segs[0].split(":");
            if (hdr.length != 2) continue;
            try {
                EntityDamageEvent.DamageCause cause =
                        EntityDamageEvent.DamageCause.valueOf(hdr[0].trim().toUpperCase());
                double scalePercent = Double.parseDouble(hdr[1].trim());

                // commands
                List<String> cmdList = new ArrayList<>();
                // sounds
                List<SoundData> sndList = new ArrayList<>();

                for (int i = 1; i < segs.length; i++) {
                    String seg = segs[i].trim();
                    if (seg.startsWith("commands:")) {
                        String cmd = seg.substring(9).trim();
                        if (!cmd.isEmpty()) cmdList.add(cmd);
                    } else if (seg.startsWith("sounds:")) {
                        String[] parts = seg.substring(7).trim().split(",");
                        if (parts.length == 3) {
                            try {
                                Sound sound = Registry.SOUNDS.get(
                                        NamespacedKey.minecraft(parts[0].trim().toLowerCase())
                                );
                                float vol = Float.parseFloat(parts[1].trim());
                                float pit = Float.parseFloat(parts[2].trim());
                                if (sound != null) sndList.add(new SoundData(sound, vol, pit));
                            } catch (Exception ignored) {}
                        }
                    }
                }

                String[] commands = cmdList.isEmpty() ? null : cmdList.toArray(new String[0]);
                SoundData[] sounds = sndList.isEmpty() ? null : sndList.toArray(new SoundData[0]);
                metas[cause.ordinal()] = new DamageMeta(scalePercent, commands, sounds);
            } catch (Exception ignored) {}
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onDamage(@NotNull EntityDamageEvent e) {
        DamageMeta meta = metas[e.getCause().ordinal()];
        if (meta == null || !(e.getEntity() instanceof Player p)) return;

        AttributeInstance attr = p.getAttribute(Attribute.MAX_HEALTH);
        if (attr == null) return;
        double maxHealth = attr.getValue();
        double dmg = maxHealth * (meta.scalePercent / 100.0);
        if (dmg <= 0) return;

        e.setDamage(dmg);

        if (meta.sounds != null) {
            for (SoundData sd : meta.sounds) {
                p.playSound(p.getLocation(), sd.sound, sd.volume, sd.pitch);
            }
        }

        if (meta.commands != null) {
            String name = p.getName();
            String dmgStr = String.format("%.2f", dmg);
            for (String cmd : meta.commands) {
                String c = cmd.replace("{player}", name).replace("{damage}", dmgStr);
                if (usePAPI) c = PlaceholderAPI.setPlaceholders(p, c);
                Bukkit.dispatchCommand(Bukkit.getConsoleSender(), c);
            }
        }
    }

    private static final class DamageMeta {
        final double scalePercent;
        final String[] commands;
        final SoundData[] sounds;
        DamageMeta(double scalePercent, String[] commands, SoundData[] sounds) {
            this.scalePercent = scalePercent;
            this.commands = commands;
            this.sounds = sounds;
        }
    }

    private static final class SoundData {
        final Sound sound;
        final float volume;
        final float pitch;
        SoundData(Sound sound, float volume, float pitch) {
            this.sound = sound;
            this.volume = volume;
            this.pitch = pitch;
        }
    }
}
