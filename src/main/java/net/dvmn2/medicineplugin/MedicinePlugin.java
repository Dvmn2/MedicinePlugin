package net.dvmn2.medicineplugin;

import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import net.dvmn2.medicineplugin.api.MedicineApi;
import net.dvmn2.medicineplugin.bridge.Bridges;
import net.dvmn2.medicineplugin.command.MedicineCommand;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.listener.DamageListener;
import net.dvmn2.medicineplugin.listener.GSitListener;
import net.dvmn2.medicineplugin.listener.NeedsListener;
import net.dvmn2.medicineplugin.listener.PlayerListener;
import net.dvmn2.medicineplugin.listener.TreatmentListener;
import net.dvmn2.medicineplugin.listener.UnconsciousListener;
import net.dvmn2.medicineplugin.storage.HealthStore;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Entry point: reads the config, wires the components and starts the tasks.
 */
public final class MedicinePlugin extends JavaPlugin {

    private volatile MedicineSettings settings;
    private volatile Definitions definitions;
    private MedicineManager manager;
    private TreatmentManager treatments;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadConfig();

        PluginKeys keys = new PluginKeys(this);
        EffectSync effects = new EffectSync(() -> definitions, () -> settings, keys, Bridges.screenEffects(this),
                Bridges.slotLocks(this), Bridges.poses(this));
        ClientSync client = new ClientSync(this, () -> definitions, () -> settings);
        HealthSimulator simulator = new HealthSimulator(() -> definitions, () -> settings);
        manager = new MedicineManager(this, () -> settings, () -> definitions, simulator, effects, client,
                new HealthStore(this));
        TreatmentItemFactory items = new TreatmentItemFactory(() -> definitions, keys);
        treatments = new TreatmentManager(this, () -> definitions, () -> settings, manager, items);
        InjuryMapper injuries = new InjuryMapper(() -> definitions, () -> settings, manager);

        getServer().getPluginManager().registerEvents(new PlayerListener(this, manager, treatments), this);
        getServer().getPluginManager().registerEvents(new DamageListener(manager, injuries), this);
        getServer().getPluginManager().registerEvents(new UnconsciousListener(manager, () -> settings), this);
        getServer().getPluginManager().registerEvents(new NeedsListener(manager, () -> settings), this);
        getServer().getPluginManager().registerEvents(new TreatmentListener(treatments, items, manager), this);
        if (Bridges.isGSitPresent(this)) {
            getServer().getPluginManager().registerEvents(new GSitListener(effects), this);
        }

        MedicineCommand command = new MedicineCommand(this, manager, items, () -> definitions);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(command.build(), "Inspect and change the physical condition of players"));

        getServer().getServicesManager().register(MedicineApi.class,
                new MedicineApiImpl(manager, () -> definitions, items), this, ServicePriority.Normal);

        manager.start();
        treatments.start();

        getLogger().info("Enabled. Conditions: " + definitions.conditions().ids().size()
                + ", treatments: " + definitions.treatments().ids().size() + ".");
    }

    @Override
    public void onDisable() {
        getServer().getServicesManager().unregisterAll(this);
        if (treatments != null) {
            treatments.shutdown();
        }
        if (manager != null) {
            manager.shutdown();
        }
    }

    /** Re-reads {@code config.yml} and applies it to every online player. */
    public void reloadAll() {
        reloadConfig();
        loadConfig();
        manager.onSettingsReloaded();
    }

    private void loadConfig() {
        settings = MedicineSettings.parse(getConfig(), getLogger());
        definitions = Definitions.parse(getConfig(), getLogger());
        Lang.setLanguage(settings.language());
    }
}
