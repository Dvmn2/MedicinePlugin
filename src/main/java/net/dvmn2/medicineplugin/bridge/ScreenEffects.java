package net.dvmn2.medicineplugin.bridge;

import net.dvmn2.medicineplugin.config.EffectRef;
import org.bukkit.entity.Player;

/**
 * Screen effects of a player, backed by PostEffectControlPlugin when it is installed. Main thread only.
 */
public interface ScreenEffects {

    /** Used when PostEffectControlPlugin is missing; every call is ignored. */
    ScreenEffects NONE = new ScreenEffects() {
        @Override
        public void apply(Player player, EffectRef effect) {
        }

        @Override
        public void remove(Player player, String name) {
        }
    };

    /** Grants the effect without an end time; a grant with the same name is replaced. */
    void apply(Player player, EffectRef effect);

    /** Removes the grant with this name, if the plugin made it. */
    void remove(Player player, String name);
}
