package net.dvmn2.medicineplugin.config;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Definition of a treatment item from {@code config.yml}.
 *
 * @param id             unique id, {@code [a-z0-9_]{1,32}}
 * @param material       item material
 * @param displayName    MiniMessage item name
 * @param lore           MiniMessage lore lines
 * @param itemModel      optional {@code item_model} key for resource packs
 * @param useSeconds     time the user has to hold still, seconds
 * @param self           whether it can be used on yourself
 * @param others         whether it can be used on other players
 * @param consume        whether one item is used up on success
 * @param revives        whether it brings an unconscious player back
 * @param maxPerUse      how many conditions one use may treat
 * @param heals          rules, checked in order
 */
public record TreatmentDef(String id, Material material, String displayName, List<String> lore,
                           @Nullable NamespacedKey itemModel, double useSeconds, boolean self, boolean others,
                           boolean consume, boolean revives, int maxPerUse, List<HealRule> heals) {

    public TreatmentDef {
        lore = List.copyOf(lore);
        heals = List.copyOf(heals);
    }
}
