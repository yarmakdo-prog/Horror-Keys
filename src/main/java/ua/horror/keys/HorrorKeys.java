package ua.horror.keys;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Container;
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

import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
        meta.getPersistentDataContainer().set(keyId, PersistentDataType.STRING, id);
        item.setItemMeta(meta);
        return item;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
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
            if (!key.matches("key[1-5]")) {
                player.sendMessage("§cДоступні стандартні ключі: key1-key5");
                return true;
            }
            target.getInventory().addItem(createKey(key));
            player.sendMessage("§aКлюч видано.");
            return true;
        }

        if (args.length == 2 && args[0].equalsIgnoreCase("bind")) {
            String key = args[1].toLowerCase();
            if (!isValidBinding(key)) {
                player.sendMessage("§cДоступні: key1-key5, barrel1-barrel5, hatch");
                return true;
            }
            Block block = player.getTargetBlockExact(6);
            if (block == null || !isBindableBlock(key, block)) {
                player.sendMessage("§cНаведися на відповідний блок: двері/люк, бочку або люк.");
                return true;
            }
            bindings.put(key, locationOf(block));
            saveBindings();
            player.sendMessage("§a" + key + " прив'язано до блока!");
            return true;
        }

        player.sendMessage("§e/hkeys give <гравець> <key1-key5>");
        player.sendMessage("§e/hkeys bind <key1-key5|barrel1-barrel5|hatch>");
        player.sendMessage("§ebarrel1-barrel5 відкривають прив'язану бочку палицею; hatch — прив'язаний люк золотим самородком.");
        return true;
    }

    private boolean isValidBinding(String key) {
        return key.matches("key[1-5]") || key.matches("barrel[1-5]") || key.equals("hatch");
    }

    private boolean isBindableBlock(String key, Block block) {
        if (key.matches("barrel[1-5]")) return block.getType() == Material.BARREL;
        if (key.equals("hatch")) return block.getType().name().endsWith("TRAPDOOR");
        return block.getBlockData() instanceof Openable;
    }

    private String locationOf(Block block) {
        return block.getWorld().getName() + ";" + block.getX() + ";" + block.getY() + ";" + block.getZ();
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) return;

        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        Block block = event.getClickedBlock();
        if (item == null || block == null) return;

        String blockLocation = locationOf(block);
        String specialKey = null;

        if (block.getType() == Material.BARREL && item.getType() == Material.STICK) {
            for (int i = 1; i <= 5; i++) {
                String candidate = "barrel" + i;
                if (blockLocation.equals(bindings.get(candidate))) {
                    specialKey = candidate;
                    break;
                }
            }
        } else if (block.getType().name().endsWith("TRAPDOOR") && item.getType() == Material.GOLD_NUGGET) {
            specialKey = "hatch";
        }

        if (specialKey != null) {
            if (!blockLocation.equals(bindings.get(specialKey))) {
                player.sendMessage("§cЦей предмет не підходить.");
                return;
            }
            event.setCancelled(true);
            if (specialKey.startsWith("barrel")) {
                BlockState state = block.getState();
                if (state instanceof Container container) {
                    player.openInventory(container.getInventory());
                    player.sendMessage("§aБочку відкрито.");
                }
            } else if (block.getBlockData() instanceof Openable openable) {
                openable.setOpen(true);
                block.setBlockData(openable);
                player.sendMessage("§aЛюк відчинився!");
                Bukkit.getScheduler().runTaskLater(this, () -> {
                    if (block.getBlockData() instanceof Openable door) {
                        door.setOpen(false);
                        block.setBlockData(door);
                    }
                }, 100L);
            }
            return;
        }

        if (!item.hasItemMeta()) return;
        String key = item.getItemMeta().getPersistentDataContainer().get(keyId, PersistentDataType.STRING);
        if (key == null) return;

        String required = bindings.get(key);
        if (required == null) {
            player.sendMessage("§cЦей ключ ще не прив'язаний.");
            return;
        }
        if (!required.equals(blockLocation)) {
            player.sendMessage("§cЦей ключ не підходить.");
            return;
        }
        if (!(block.getBlockData() instanceof Openable openable)) return;

        event.setCancelled(true);
        openable.setOpen(true);
        block.setBlockData(openable);
        player.sendMessage("§aДвері відчинилися!");

        Bukkit.getScheduler().runTaskLater(this, () -> {
            if (block.getBlockData() instanceof Openable door) {
                door.setOpen(false);
                block.setBlockData(door);
            }
        }, 100L);
    }
}
