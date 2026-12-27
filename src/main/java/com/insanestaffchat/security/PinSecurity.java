package com.insanestaffchat.security;

import com.insanestaffchat.InsaneStaffChat;
import com.insanestaffchat.managers.ColorUtil;
import com.insanestaffchat.managers.Perms;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.profile.PlayerProfile;
import org.bukkit.profile.PlayerTextures;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.File;
import java.net.MalformedURLException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PinSecurity implements Listener {
    private static final Pattern TEXTURE = Pattern.compile("(?:texture/|^)([0-9a-fA-F]{30,})");

    /** Marks inventories created by this plugin, so they are not identified by title. */
    private static final class Keypad implements InventoryHolder {
        private Inventory inventory;
        @Override public Inventory getInventory() { return inventory; }
    }

    private final InsaneStaffChat plugin;
    private final File file;
    private final NamespacedKey actionKey;
    private YamlConfiguration data;
    private final Map<UUID, String> entered = new ConcurrentHashMap<>();
    private final Map<UUID, String> pending = new ConcurrentHashMap<>();
    private final Map<UUID, Integer> failures = new ConcurrentHashMap<>();
    private final Map<UUID, Long> lockedUntil = new ConcurrentHashMap<>();
    private final Set<UUID> authenticated = ConcurrentHashMap.newKeySet();
    private final Set<UUID> changing = ConcurrentHashMap.newKeySet();

    /** An admin who is typing a new PIN for someone else. */
    private record Target(UUID uuid, String name) {}
    private final Map<UUID, Target> setting = new ConcurrentHashMap<>();

    public PinSecurity(InsaneStaffChat plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "pins.yml");
        this.actionKey = new NamespacedKey(plugin, "pin-action");
        if (!file.exists()) {
            try { file.createNewFile(); }
            catch (Exception e) { plugin.getLogger().severe("Could not create pins.yml: " + e.getMessage()); }
        }
        load();
    }

    public void load() { data = YamlConfiguration.loadConfiguration(file); }

    private void save() {
        try { data.save(file); }
        catch (Exception e) { plugin.getLogger().severe("Could not save pins.yml: " + e.getMessage()); }
    }

    private boolean enabled() { return plugin.getConfig().getBoolean("pin-security.enabled", true); }

    /** The length for new PINs, from config.yml. */
    private int configuredLength() {
        return Math.max(4, Math.min(12, plugin.getConfig().getInt("pin-security.digit-length", 6)));
    }

    /** A registered PIN keeps its own length, so changing the config does not break it. */
    private int pinLength(UUID uuid) {
        return setting.containsKey(uuid) ? configuredLength() : data.getInt(uuid + ".length", configuredLength());
    }

    public boolean hasPin(UUID uuid) { return data.contains(uuid + ".hash"); }

    public boolean isAuthenticated(Player p) {
        return !enabled() || !Perms.any(p) || authenticated.contains(p.getUniqueId());
    }

    public boolean isKeypad(Inventory inventory) { return inventory.getHolder() instanceof Keypad; }

    private boolean hasKeypadOpen(Player p) { return isKeypad(p.getOpenInventory().getTopInventory()); }

    /** Shows the keypad to anyone who still has to verify. Safe to call repeatedly. */
    public void prompt(Player p) {
        if (!p.isOnline() || p.isDead() || isAuthenticated(p)) return;
        UUID uuid = p.getUniqueId();
        long wait = lockSeconds(uuid);
        if (wait > 0) { p.kickPlayer(lockMessage(wait)); return; }
        if (hasKeypadOpen(p)) return;

        boolean registered = data.contains(uuid + ".hash");
        boolean everyJoin = plugin.getConfig().getBoolean("pin-security.require-pin-every-join", true);
        String lastIp = data.getString(uuid + ".last-ip", "");
        if (registered && !everyJoin && !lastIp.isEmpty() && lastIp.equals(ip(p))) {
            authenticated.add(uuid);
            return;
        }
        open(p, registered ? "pin-enter" : "pin-register");
    }

    /** /pinchange: the current PIN is typed on the keypad, never in a command. */
    public void startChange(Player p) {
        if (!data.contains(p.getUniqueId() + ".hash")) {
            p.sendMessage(plugin.messages().get("pin-not-registered"));
            return;
        }
        changing.add(p.getUniqueId());
        open(p, "pin-current");
    }

    /** /staffchat pinchange <staff> */
    public void startSet(Player admin, UUID target, String name) {
        setting.put(admin.getUniqueId(), new Target(target, name));
        open(admin, "pin-other-prompt");
    }

    private String ip(Player p) {
        return p.getAddress() == null ? "unknown" : p.getAddress().getAddress().getHostAddress();
    }

    private void open(Player p, String messageKey) {
        UUID uuid = p.getUniqueId();
        entered.put(uuid, "");
        pending.remove(uuid);

        Keypad keypad = new Keypad();
        Inventory inv = Bukkit.createInventory(keypad, InventoryType.DISPENSER, title(uuid));
        keypad.inventory = inv;
        // keypad.yml is read on every open, so texture changes need no restart.
        YamlConfiguration heads = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "keypad.yml"));
        for (int digit = 1; digit <= 9; digit++) inv.setItem(digit - 1, button(heads, digit));
        p.openInventory(inv);
        Target target = setting.get(uuid);
        p.sendMessage(plugin.messages().get(messageKey).replace("{length}", String.valueOf(pinLength(uuid)))
                .replace("{player}", target == null ? p.getName() : target.name()));
    }

    /** The title says what to do and shows one dot per digit typed. */
    private String title(UUID uuid) {
        Target target = setting.get(uuid);
        String key = target != null ? (pending.containsKey(uuid) ? "pin-title-other-confirm" : "pin-title-other")
                : changing.contains(uuid) ? "pin-title-current"
                : data.contains(uuid + ".hash") ? "pin-title-enter"
                : pending.containsKey(uuid) ? "pin-title-confirm" : "pin-title-register";
        int typed = entered.getOrDefault(uuid, "").length();
        String text = plugin.messages().get(key);
        if (target != null) text = text.replace("{player}", target.name());
        return text + (typed == 0 ? "" : " §8" + "•".repeat(typed));
    }

    private void updateTitle(Player p) {
        if (hasKeypadOpen(p)) p.getOpenInventory().setTitle(title(p.getUniqueId()));
    }

    /** A numbered head if keypad.yml has a texture for it, otherwise a quartz block stack. */
    private ItemStack button(YamlConfiguration heads, int digit) {
        String hash = textureHash(heads.getString(String.valueOf(digit), ""));
        ItemStack stack = hash == null
                ? new ItemStack(Material.QUARTZ_BLOCK, digit)
                : new ItemStack(Material.PLAYER_HEAD, 1);
        ItemMeta meta = stack.getItemMeta();
        meta.setDisplayName(ColorUtil.color("&f&l" + digit));
        meta.getPersistentDataContainer().set(actionKey, PersistentDataType.STRING, String.valueOf(digit));
        if (hash != null && meta instanceof SkullMeta skull) applyTexture(skull, hash);
        stack.setItemMeta(meta);
        return stack;
    }

    /** Accepts a texture URL, the hash at the end of it, or a base64 head "Value". */
    static String textureHash(String value) {
        if (value == null) return null;
        String text = value.trim();
        if (text.startsWith("eyJ")) {
            try { text = new String(Base64.getDecoder().decode(text), StandardCharsets.UTF_8); }
            catch (IllegalArgumentException e) { return null; }
        }
        Matcher matcher = TEXTURE.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    private void applyTexture(SkullMeta meta, String hash) {
        try {
            PlayerProfile profile = Bukkit.createPlayerProfile(
                    UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.UTF_8)), "keypad");
            PlayerTextures textures = profile.getTextures();
            textures.setSkin(URI.create("http://textures.minecraft.net/texture/" + hash).toURL());
            profile.setTextures(textures);
            meta.setOwnerProfile(profile);
        } catch (MalformedURLException | IllegalArgumentException e) {
            plugin.getLogger().warning("Bad keypad texture in keypad.yml: " + e.getMessage());
        }
    }

    @EventHandler
    public void click(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p) || !isKeypad(e.getView().getTopInventory())) return;
        e.setCancelled(true);
        UUID uuid = p.getUniqueId();
        if (lockSeconds(uuid) > 0 || e.getRawSlot() < 0 || e.getRawSlot() >= 9) return;

        ItemStack stack = e.getCurrentItem();
        if (stack == null || !stack.hasItemMeta()) return;
        String action = stack.getItemMeta().getPersistentDataContainer().get(actionKey, PersistentDataType.STRING);
        if (action == null || !action.matches("[1-9]")) return;

        // There is no Enter button: the PIN is submitted on the last digit.
        String pin = entered.getOrDefault(uuid, "") + action;
        if (pin.length() < pinLength(uuid)) {
            entered.put(uuid, pin);
            updateTitle(p);
            return;
        }
        entered.put(uuid, "");
        submit(p, pin);
    }

    private void submit(Player p, String pin) {
        UUID uuid = p.getUniqueId();
        String id = uuid.toString();

        if (setting.containsKey(uuid)) {
            submitForOther(p, pin);
            return;
        }

        if (!data.contains(id + ".hash")) {
            String first = pending.get(uuid);
            entered.put(uuid, "");
            if (first == null) {
                pending.put(uuid, pin);
                p.sendMessage(plugin.messages().get("pin-confirm-register"));
                updateTitle(p);
                return;
            }
            pending.remove(uuid);
            if (!first.equals(pin)) {
                p.sendMessage(plugin.messages().get("pin-mismatch"));
                updateTitle(p);
                return;
            }
            data.set(id + ".hash", hash(pin));
            data.set(id + ".length", pin.length());
            data.set(id + ".last-ip", ip(p));
            save();
            authenticated.add(uuid);
            later(p::closeInventory);
            later(p::updateCommands);
            p.sendMessage(plugin.messages().get("pin-registered"));
            return;
        }

        if (!verify(pin, data.getString(id + ".hash", ""))) { wrongPin(p); return; }
        failures.remove(uuid);
        entered.remove(uuid);

        if (changing.remove(uuid)) {
            data.set(id, null);
            save();
            authenticated.remove(uuid);
            String reason = plugin.messages().get("pin-changed-title") + "\n"
                    + plugin.messages().get("pin-changed-subtitle");
            later(() -> p.kickPlayer(reason));
            return;
        }

        // PINs made by older versions have no saved length yet.
        data.set(id + ".length", pin.length());
        data.set(id + ".last-ip", ip(p));
        save();
        authenticated.add(uuid);
        later(p::closeInventory);
        p.sendMessage(plugin.messages().get("pin-login-success"));
    }

    private void submitForOther(Player admin, String pin) {
        UUID uuid = admin.getUniqueId();
        String first = pending.remove(uuid);
        if (first == null) {
            pending.put(uuid, pin);
            updateTitle(admin);
            return;
        }
        if (!first.equals(pin)) {
            admin.sendMessage(plugin.messages().get("pin-other-mismatch"));
            updateTitle(admin);
            return;
        }
        Target target = setting.remove(uuid);
        later(admin::closeInventory);
        if (!admin.hasPermission(Perms.PINCHANGE_OTHER)) return;

        String id = target.uuid().toString();
        data.set(id + ".hash", hash(pin));
        data.set(id + ".length", pin.length());
        data.set(id + ".last-ip", null);
        save();
        failures.remove(target.uuid());
        lockedUntil.remove(target.uuid());
        admin.sendMessage(plugin.messages().get("pin-other-done").replace("{player}", target.name()));
        Player online = Bukkit.getPlayer(target.uuid());
        if (online != null) {
            online.sendMessage(plugin.messages().get("pin-changed-by-admin"));
            online.updateCommands();
            updateTitle(online);
        }
    }

    private void wrongPin(Player p) {
        UUID uuid = p.getUniqueId();
        entered.put(uuid, "");
        int max = Math.max(1, plugin.getConfig().getInt("pin-security.max-attempts", 5));
        if (failures.merge(uuid, 1, Integer::sum) < max) {
            p.sendMessage(plugin.messages().get("pin-wrong"));
            updateTitle(p);
            return;
        }
        failures.remove(uuid);
        changing.remove(uuid);
        long seconds = Math.max(1, plugin.getConfig().getLong("pin-security.lockout-seconds", 300));
        lockedUntil.put(uuid, System.currentTimeMillis() + seconds * 1000);
        plugin.getLogger().warning(p.getName() + " was locked out after too many wrong PINs.");
        later(() -> p.kickPlayer(lockMessage(seconds)));
    }

    private long lockSeconds(UUID uuid) {
        long left = lockedUntil.getOrDefault(uuid, 0L) - System.currentTimeMillis();
        return left <= 0 ? 0 : (left + 999) / 1000;
    }

    private String lockMessage(long seconds) {
        return plugin.messages().get("pin-locked").replace("{seconds}", String.valueOf(seconds));
    }

    /** Inventories should not be opened or closed from inside a click event. */
    private void later(Runnable task) { Bukkit.getScheduler().runTask(plugin, task); }

    @EventHandler
    public void close(InventoryCloseEvent e) {
        if (!(e.getPlayer() instanceof Player p) || !isKeypad(e.getInventory())) return;
        changing.remove(p.getUniqueId());
        if (setting.remove(p.getUniqueId()) != null) pending.remove(p.getUniqueId());
        if (!plugin.isEnabled() || isAuthenticated(p)) return;
        // Closing is how a mistyped digit is cleared: the keypad comes back empty.
        entered.put(p.getUniqueId(), "");
        later(() -> {
            if (p.isOnline() && !p.isDead() && !isAuthenticated(p) && !hasKeypadOpen(p)) {
                p.openInventory(e.getInventory());
                updateTitle(p);
            }
        });
    }

    @EventHandler
    public void quit(PlayerQuitEvent e) {
        UUID uuid = e.getPlayer().getUniqueId();
        authenticated.remove(uuid);
        entered.remove(uuid);
        pending.remove(uuid);
        changing.remove(uuid);
        setting.remove(uuid);
        // failures and lockouts are kept on purpose, so relogging does not reset them
    }

    public void shutdown() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (hasKeypadOpen(p)) p.closeInventory();
        }
    }

    /** Removes a PIN, so a new one is created on the next join. */
    public boolean reset(UUID uuid) {
        if (!hasPin(uuid)) return false;
        data.set(uuid.toString(), null);
        save();
        failures.remove(uuid);
        lockedUntil.remove(uuid);
        Player online = Bukkit.getPlayer(uuid);
        if (online != null) {
            authenticated.remove(uuid);
            online.kickPlayer(plugin.messages().get("admin-pin-reset-kick"));
        }
        return true;
    }

    private String hash(String pin) {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        return Base64.getEncoder().encodeToString(salt) + ":" + Base64.getEncoder().encodeToString(derive(pin, salt));
    }

    private boolean verify(String pin, String stored) {
        try {
            String[] parts = stored.split(":");
            byte[] salt = Base64.getDecoder().decode(parts[0]);
            byte[] expected = Base64.getDecoder().decode(parts[1]);
            return MessageDigest.isEqual(expected, derive(pin, salt));
        } catch (Exception e) {
            return false;
        }
    }

    private byte[] derive(String pin, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(pin.toCharArray(), salt, 120000, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
