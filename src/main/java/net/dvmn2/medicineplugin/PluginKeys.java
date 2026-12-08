package net.dvmn2.medicineplugin;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

/**
 * Every {@link NamespacedKey} the plugin uses, built once from the plugin instance.
 */
public final class PluginKeys {

    /** String tag on a treatment item: the id of its definition. */
    private final NamespacedKey treatment;
    private final NamespacedKey speedModifier;
    private final NamespacedKey jumpModifier;
    private final NamespacedKey attackModifier;
    private final NamespacedKey miningModifier;

    public PluginKeys(Plugin plugin) {
        treatment = new NamespacedKey(plugin, "treatment");
        speedModifier = new NamespacedKey(plugin, "speed");
        jumpModifier = new NamespacedKey(plugin, "jump");
        attackModifier = new NamespacedKey(plugin, "attack");
        miningModifier = new NamespacedKey(plugin, "mining");
    }

    public NamespacedKey treatment() {
        return treatment;
    }

    public NamespacedKey speedModifier() {
        return speedModifier;
    }

    public NamespacedKey jumpModifier() {
        return jumpModifier;
    }

    public NamespacedKey attackModifier() {
        return attackModifier;
    }

    public NamespacedKey miningModifier() {
        return miningModifier;
    }
}
