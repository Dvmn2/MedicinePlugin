package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.config.TreatmentDef;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Creates treatment items and recognises them again by the tag in their persistent data.
 */
public final class TreatmentItemFactory {

    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final Supplier<Definitions> definitions;
    private final PluginKeys keys;

    public TreatmentItemFactory(Supplier<Definitions> definitions, PluginKeys keys) {
        this.definitions = definitions;
        this.keys = keys;
    }

    /**
     * Creates a stack of a treatment item. The name and lore are admin-written MiniMessage from the config.
     *
     * @return the stack, or {@code null} if the id is unknown
     */
    public @Nullable ItemStack create(String id, int amount) {
        TreatmentDef def = definitions.get().treatments().get(id);
        if (def == null) {
            return null;
        }
        ItemStack item = new ItemStack(def.material(), Math.max(1, Math.min(def.material().getMaxStackSize(), amount)));
        ItemMeta meta = item.getItemMeta();
        meta.displayName(plain(def.displayName()));
        List<Component> lore = new ArrayList<>();
        for (String line : def.lore()) {
            lore.add(plain(line));
        }
        meta.lore(lore);
        if (def.itemModel() != null) {
            meta.setItemModel(def.itemModel());
        }
        meta.getPersistentDataContainer().set(keys.treatment(), PersistentDataType.STRING, def.id());
        item.setItemMeta(meta);
        return item;
    }

    /** Returns the definition of a treatment item, or {@code null} for any other item. */
    public @Nullable TreatmentDef identify(@Nullable ItemStack item) {
        if (item == null || item.getType().isAir() || !item.hasItemMeta()) {
            return null;
        }
        String id = item.getItemMeta().getPersistentDataContainer().get(keys.treatment(), PersistentDataType.STRING);
        return id == null ? null : definitions.get().treatments().get(id);
    }

    private static Component plain(String miniMessage) {
        return MM.deserialize(miniMessage).decoration(TextDecoration.ITALIC, false);
    }
}
