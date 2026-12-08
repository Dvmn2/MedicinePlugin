package net.dvmn2.medicineplugin;

import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.ConditionResult;
import net.dvmn2.medicineplugin.api.ConditionView;
import net.dvmn2.medicineplugin.api.DownResult;
import net.dvmn2.medicineplugin.api.MedicineApi;
import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.api.PlayerConditionApplyEvent;
import net.dvmn2.medicineplugin.api.PlayerConditionRemoveEvent;
import net.dvmn2.medicineplugin.api.PlayerDownedEvent;
import net.dvmn2.medicineplugin.config.Definitions;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * {@link MedicineApi} over the manager. Main thread only.
 */
public final class MedicineApiImpl implements MedicineApi {

    private final MedicineManager manager;
    private final Supplier<Definitions> definitions;
    private final TreatmentItemFactory items;

    public MedicineApiImpl(MedicineManager manager, Supplier<Definitions> definitions, TreatmentItemFactory items) {
        this.manager = manager;
        this.definitions = definitions;
        this.items = items;
    }

    @Override
    public ConditionResult applyCondition(UUID playerId, String conditionId, BodyPart part, int severity) {
        return manager.apply(playerId, conditionId, part, severity, PlayerConditionApplyEvent.Cause.API);
    }

    @Override
    public int removeCondition(UUID playerId, String conditionId, @Nullable BodyPart part) {
        return manager.remove(playerId, conditionId, part, PlayerConditionRemoveEvent.Cause.API);
    }

    @Override
    public List<ConditionView> getConditions(UUID playerId) {
        return manager.conditionsOf(playerId);
    }

    @Override
    public boolean hasCondition(UUID playerId, String conditionId) {
        return manager.conditionsOf(playerId).stream().anyMatch(view -> view.id().equals(conditionId));
    }

    @Override
    public Set<String> getConditionIds() {
        return Set.copyOf(definitions.get().conditions().ids());
    }

    @Override
    public double getNeed(UUID playerId, Need need) {
        return manager.health(playerId).getNeed(need);
    }

    @Override
    public void setNeed(UUID playerId, Need need, double value) {
        manager.setNeed(playerId, need, value);
    }

    @Override
    public boolean isUnconscious(UUID playerId) {
        return manager.isUnconscious(playerId);
    }

    @Override
    public DownResult down(Player player) {
        return manager.down(player, PlayerDownedEvent.Cause.API);
    }

    @Override
    public boolean revive(Player player) {
        return manager.revive(player, null);
    }

    @Override
    public Set<String> getTreatmentIds() {
        return Set.copyOf(definitions.get().treatments().ids());
    }

    @Override
    public @Nullable ItemStack createTreatmentItem(String treatmentId, int amount) {
        return items.create(treatmentId, amount);
    }

    @Override
    public boolean hasMod(Player player) {
        return manager.hasMod(player);
    }
}
