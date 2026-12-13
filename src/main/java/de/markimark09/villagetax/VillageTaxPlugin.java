package de.markimark09.villagetax;

import de.markimark09.villagetax.command.VillageTaxCommand;
import de.markimark09.villagetax.gui.GuiListener;
import de.markimark09.villagetax.listener.RenameChatListener;
import de.markimark09.villagetax.listener.VillageListener;
import de.markimark09.villagetax.service.VillageManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

/** VillageTax: Beacon + Kiste (3 Blöcke darüber) registrieren ein Dorf, das Villager-Steuer in Smaragden zahlt. */
public final class VillageTaxPlugin extends JavaPlugin {

    private volatile Settings settings;
    private Messages messages;
    private VillageManager manager;
    private RenameChatListener renameListener;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        settings = Settings.load(getConfig());
        messages = new Messages(this);

        PluginCommand command = getCommand("villagetax");
        if (command == null) {
            getLogger().severe("Befehl 'villagetax' fehlt in der plugin.yml - Plugin wird deaktiviert.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        manager = new VillageManager(this);
        manager.start();

        renameListener = new RenameChatListener(this);
        getServer().getPluginManager().registerEvents(new VillageListener(this), this);
        getServer().getPluginManager().registerEvents(new GuiListener(), this);
        getServer().getPluginManager().registerEvents(renameListener, this);

        VillageTaxCommand executor = new VillageTaxCommand(this);
        command.setExecutor(executor);
        command.setTabCompleter(executor);

        getLogger().info("VillageTax aktiviert, " + manager.count() + " Dörfer geladen.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown();
        }
    }

    /** Lädt config.yml und messages.yml neu; Dörfer bleiben im Speicher. */
    public void reloadAll() {
        reloadConfig();
        settings = Settings.load(getConfig());
        messages.reload();
        manager.reload();
    }

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public VillageManager manager() {
        return manager;
    }

    public RenameChatListener renameListener() {
        return renameListener;
    }
}
