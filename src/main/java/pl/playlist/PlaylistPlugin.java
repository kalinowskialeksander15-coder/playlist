package pl.playlist;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@SuppressWarnings("deprecation")
public class PlaylistPlugin extends JavaPlugin implements Listener, CommandExecutor {

    /** Znacznik naszego menu, dzięki niemu wiemy, że klikasz w playlistę. */
    private static class GuiHolder implements InventoryHolder {
        @Override
        public Inventory getInventory() {
            return null;
        }
    }

    private static class Track {
        final String id;
        final String name;
        final List<String> lore;
        final Material material;
        final int slot;
        final int chunks;

        Track(String id, String name, List<String> lore, Material material, int slot, int chunks) {
            this.id = id;
            this.name = name;
            this.lore = lore;
            this.material = material;
            this.slot = slot;
            this.chunks = chunks;
        }
    }

    private final Map<String, Track> tracks = new LinkedHashMap<>();
    private Track current;
    private int chunk;
    private BukkitTask task;
    private String lastSound;
    private String prevSound;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadTracks();
        getCommand("playlist").setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);
    }

    @Override
    public void onDisable() {
        stopMusic();
    }

    private void loadTracks() {
        tracks.clear();
        ConfigurationSection sec = getConfig().getConfigurationSection("tracks");
        if (sec == null) {
            return;
        }
        for (String id : sec.getKeys(false)) {
            ConfigurationSection t = sec.getConfigurationSection(id);
            if (t == null) {
                continue;
            }
            Material mat = Material.matchMaterial(t.getString("disc", "JUKEBOX"));
            if (mat == null) {
                mat = Material.JUKEBOX;
            }
            tracks.put(id, new Track(
                    id,
                    t.getString("name", id),
                    t.getStringList("lore"),
                    mat,
                    t.getInt("slot", 0),
                    Math.max(1, t.getInt("chunks", 1))));
        }
    }

    private String color(String s) {
        return ChatColor.translateAlternateColorCodes('&', s);
    }

    private String msg(String key) {
        return color(getConfig().getString("messages." + key, key));
    }

    private boolean hasAccess(Player p) {
        return p.hasPermission(getConfig().getString("permission", "playlist.vip"));
    }

    // ------------------------------------------------------------------ menu

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            sender.sendMessage(msg("players-only"));
            return true;
        }
        Player p = (Player) sender;
        if (!hasAccess(p)) {
            p.sendMessage(msg("no-permission"));
            return true;
        }
        if (args.length > 0 && args[0].equalsIgnoreCase("reload") && p.hasPermission("playlist.admin")) {
            reloadConfig();
            loadTracks();
            p.sendMessage(color("&aPrzeładowano konfigurację."));
            return true;
        }
        openMenu(p);
        return true;
    }

    private void openMenu(Player p) {
        Inventory inv = Bukkit.createInventory(new GuiHolder(), 27, color(getConfig().getString("gui.title", "Playlista")));

        ItemStack filler = new ItemStack(Material.GRAY_STAINED_GLASS_PANE);
        ItemMeta fm = filler.getItemMeta();
        fm.setDisplayName(" ");
        filler.setItemMeta(fm);
        for (int i = 0; i < 27; i++) {
            inv.setItem(i, filler);
        }

        for (Track t : tracks.values()) {
            ItemStack it = new ItemStack(t.material);
            ItemMeta m = it.getItemMeta();
            m.setDisplayName(color(t.name));
            List<String> lore = new ArrayList<>();
            for (String l : t.lore) {
                lore.add(color(l));
            }
            m.setLore(lore);
            it.setItemMeta(m);
            if (t.slot >= 0 && t.slot < 27) {
                inv.setItem(t.slot, it);
            }
        }

        ItemStack stop = new ItemStack(Material.BARRIER);
        ItemMeta sm = stop.getItemMeta();
        sm.setDisplayName(color(getConfig().getString("gui.stop-name", "&c&lZATRZYMAJ")));
        List<String> sl = new ArrayList<>();
        for (String l : getConfig().getStringList("gui.stop-lore")) {
            sl.add(color(l));
        }
        sm.setLore(sl);
        stop.setItemMeta(sm);
        inv.setItem(getConfig().getInt("gui.stop-slot", 22), stop);

        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getView().getTopInventory().getHolder() instanceof GuiHolder)) {
            return;
        }
        e.setCancelled(true);
        if (!(e.getWhoClicked() instanceof Player)) {
            return;
        }
        Player p = (Player) e.getWhoClicked();
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getView().getTopInventory()) {
            return;
        }
        if (!hasAccess(p)) {
            p.sendMessage(msg("no-permission"));
            p.closeInventory();
            return;
        }
        int slot = e.getSlot();
        if (slot == getConfig().getInt("gui.stop-slot", 22)) {
            stopMusic();
            p.sendMessage(msg("stopped"));
            return;
        }
        for (Track t : tracks.values()) {
            if (t.slot == slot) {
                startMusic(t);
                p.sendMessage(msg("started").replace("%name%", ChatColor.stripColor(color(t.name))));
                return;
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder() instanceof GuiHolder) {
            e.setCancelled(true);
        }
    }

    // ----------------------------------------------------------------- muzyka

    private void startMusic(Track t) {
        stopMusic();
        current = t;
        chunk = 0;
        // co 5 sekund (100 ticków) kolejny kawałek
        task = Bukkit.getScheduler().runTaskTimer(this, this::playChunk, 0L, 100L);
    }

    private void stopMusic() {
        if (task != null) {
            task.cancel();
            task = null;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (lastSound != null) {
                p.stopSound(lastSound, SoundCategory.RECORDS);
            }
            if (prevSound != null) {
                p.stopSound(prevSound, SoundCategory.RECORDS);
            }
        }
        lastSound = null;
        prevSound = null;
        current = null;
        chunk = 0;
    }

    private void playChunk() {
        if (current == null) {
            return;
        }
        if (chunk >= current.chunks) {
            chunk = 0; // utwór leci w kółko
        }
        String sound = "gramy." + current.id + "." + chunk;
        float volume = (float) getConfig().getDouble("volume", 16.0);

        for (Player p : Bukkit.getOnlinePlayers()) {
            if (inScope(p)) {
                // dźwięk jest odtwarzany w miejscu, w którym stoi gracz,
                // więc nie ma znaczenia, jak daleko jest od głośnika
                p.playSound(p.getLocation(), sound, SoundCategory.RECORDS, volume, 1.0f);
            }
        }
        prevSound = lastSound;
        lastSound = sound;
        chunk++;
    }

    private boolean inScope(Player p) {
        String worldName = getConfig().getString("world", "");
        World w = p.getWorld();
        if (!worldName.isEmpty() && !w.getName().equalsIgnoreCase(worldName)) {
            return false;
        }
        double range = getConfig().getDouble("range", 0);
        if (range <= 0) {
            return true; // bez limitu
        }
        Location speaker = new Location(w,
                getConfig().getDouble("speaker.x"),
                getConfig().getDouble("speaker.y"),
                getConfig().getDouble("speaker.z"));
        return p.getLocation().distance(speaker) <= range;
    }
}
