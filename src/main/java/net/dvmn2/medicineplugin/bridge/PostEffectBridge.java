package net.dvmn2.medicineplugin.bridge;

import net.dvmn2.medicineplugin.config.EffectRef;
import net.dvmn2.posteffectcontrolplugin.api.ApplyOptions;
import net.dvmn2.posteffectcontrolplugin.api.ApplyResult;
import net.dvmn2.posteffectcontrolplugin.api.PostEffectApi;
import org.bukkit.entity.Player;

import java.util.HashSet;
import java.util.Set;
import java.util.logging.Logger;

/**
 * {@link ScreenEffects} over the PostEffectControlPlugin API. Created only when that plugin is enabled, so its
 * classes are never loaded otherwise.
 */
public final class PostEffectBridge implements ScreenEffects {

    private final PostEffectApi api;
    private final Logger log;
    private final Set<String> warned = new HashSet<>();

    public PostEffectBridge(PostEffectApi api, Logger log) {
        this.api = api;
        this.log = log;
    }

    @Override
    public void apply(Player player, EffectRef effect) {
        ApplyOptions options = ApplyOptions.defaults().withIntensity(effect.intensity());
        if (effect.rgb() != EffectRef.DEFAULT_COLOR) {
            options = options.withColor(effect.rgb());
        }
        ApplyResult result = api.apply(player, effect.name(), PostEffectApi.DURATION_INFINITE, options);
        if ((result == ApplyResult.UNKNOWN || result == ApplyResult.LIMIT) && warned.add(effect.name())) {
            log.warning("PostEffectControlPlugin refused the effect '" + effect.name() + "': " + result);
        }
    }

    @Override
    public void remove(Player player, String name) {
        api.remove(player, name);
    }
}
