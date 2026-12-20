package ua.horror.keys;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Openable;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.NamespacedKey;

import java.util.*;

public class HorrorKeys extends JavaPlugin implements Listener {

    private final Map<String, String> bindings = new HashMap<>();
    private NamespacedKey keyId;

    @Override
    public void onEnable() {
        keyId = new NamespacedKey(this, "horror_key");

        loadBindings();

        Bukkit.getPluginManager().registerEvents(this, this);

        getLogger().info("HorrorKeys enabled!");
    }

    @Override
    public void onDisable() {
        saveBindings();
    }

    private void loadBindings() {
        for (String key : getConfig().getKeys(false)) {
            bindings.put(key, getConfig().getString(key));
        }
    }

    private void saveBindings() {
        for (String key : bindings.keySet()) {
            getConfig().set(key, bindings.get(key));
        }
        saveConfig();
    }

    private ItemStack createKey(String id) {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK);

        ItemMeta meta = item.getItemMeta();

        meta.setDisplayName("§6Ключ " + id);
        meta.setLore(List.of("§7Ключ від загадкових дверей"));

        meta.getPersistentDataContainer().set(
                keyId,
                PersistentDataType.STRING,
                id
        );

        item.setItemMeta(meta);

        return item;
    }

    @Override
    public boolean onCommand(
            CommandSender sender,
            Command command,
            String label,
            String[] args
    ) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Команда тільки для гравця.");
            return true;
        }

        if (!player.hasPermission("horrorkeys.admin")) {
            player.sendMessage("§cНедостатньо прав.");
            return true;
        }

        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {

            Player target = Bukkit.getPlayer(args[1]);
            String key = args[2].toLowerCase();

            if (target == null) {
                player.sendMessage("§cГравця не знайдено.");
                return true;
            }

            if (!isValidKey(key)) {
                player.sendMessage("§cДоступні ключі: key1-key5");
                return true;
            }

            target.getInventory().addItem(createKey(key));

            player.sendMessage("§aКлюч видано.");
            return true;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("bind")) {

            String key = args[1].toLowerCase();

            if (!isValidKey(key)) {
                player.sendMessage("§cДоступні ключі: key1-key5");
                return true;
            }

            Block block = player.getTargetBlockExact(6);

            if (block == null || !(block.getBlockData() instanceof Openable)) {
                player.sendMessage("§cДивись на двері або люк.");
                return true;
            }

            String location =
                    block.getWorld().getName() + ";" +
                    block.getX() + ";" +
                    block.getY() + ";" +
                    block.getZ();

            bindings.put(key, location);

            saveBindings();

            player.sendMessage("§aКлюч " + key + " прив'язано до блока!");
            return true;
        }

        player.sendMessage("§e/hkeys give <гравець> <key1-key5>");
        player.sendMessage("§e/hkeys bind <key1-key5>");

        return true;
    }

    private boolean isValidKey(String key) {
        return key.matches("key[1-5]");
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {

        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();

        ItemStack item = event.getItem();

        if (item == null || !item.hasItemMeta()) return;

        String key = item.getItemMeta()
                .getPersistentDataContainer()
                .get(keyId, PersistentDataType.STRING);

        if (key == null) return;

        String required = bindings.get(key);

        if (required == null) {
            player.sendMessage("§cЦей ключ ще не прив'язаний.");
            return;
        }

        Block block = event.getClickedBlock();

        String location =
                block.getWorld().getName() + ";" +
                block.getX() + ";" +
                block.getY() + ";" +
                block.getZ();

        if (!required.equals(location)) {
            player.sendMessage("§cЦей ключ не підходить.");
            return;
        }

        if (!(block.getBlockData() instanceof Openable openable)) return;

        event.setCancelled(true);

        openable.setOpen(true);
        block.setBlockData(openable);

        player.sendMessage("§aДвері відчинилися!");

        Bukkit.getScheduler().runTaskLater(this, () -> {

            BlockState state = block.getState();

            if (state.getBlockData() instanceof Openable door) {
                door.setOpen(false);
                block.setBlockData(door);
            }

        }, 100L);
    }
}
