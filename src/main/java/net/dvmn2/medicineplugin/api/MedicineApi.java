package net.dvmn2.medicineplugin.api;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * API for other plugins, for example a weapon plugin that wounds players. Obtain with:
 * <pre>
 * MedicineApi api = Bukkit.getServicesManager().load(MedicineApi.class);
 * </pre>
 * All methods MUST be called from the server main thread. State is stored by UUID, so the queries and the
 * condition and need changes also work for offline players; the effects are applied when the player joins.
 */
public interface MedicineApi {

    /**
     * Adds a condition or raises its severity. If the player already has the condition on this part, the higher
     * severity is kept. Fires a cancellable {@link PlayerConditionApplyEvent} with the cause
     * {@link PlayerConditionApplyEvent.Cause#API}.
     *
     * @param playerId    UUID of the player
     * @param conditionId id from {@code config.yml}, e.g. {@code gunshot}
     * @param part        body part; use {@link BodyPart#BODY} for systemic conditions
     * @param severity    wanted severity, clamped to 1..max of the condition
     * @return the outcome
     */
    ConditionResult applyCondition(UUID playerId, String conditionId, BodyPart part, int severity);

    /**
     * Removes a condition.
     *
     * @param playerId    UUID of the player
     * @param conditionId id from {@code config.yml}
     * @param part        the part to remove it from, or {@code null} for every part
     * @return the number of conditions removed
     */
    int removeCondition(UUID playerId, String conditionId, @Nullable BodyPart part);

    /**
     * Returns the conditions of a player.
     *
     * @param playerId UUID of the player
     * @return an immutable snapshot, empty if the player has no conditions
     */
    List<ConditionView> getConditions(UUID playerId);

    /**
     * Returns true if the player has the condition on any part.
     *
     * @param playerId    UUID of the player
     * @param conditionId id from {@code config.yml}
     */
    boolean hasCondition(UUID playerId, String conditionId);

    /** Returns the ids of every condition defined in {@code config.yml}. */
    Set<String> getConditionIds();

    /**
     * Returns the value of a need meter.
     *
     * @param playerId UUID of the player
     * @param need     the meter
     * @return the value in 0..{@link Need#MAX}
     */
    double getNeed(UUID playerId, Need need);

    /**
     * Sets a need meter.
     *
     * @param playerId UUID of the player
     * @param need     the meter
     * @param value    the new value, clamped to 0..{@link Need#MAX}
     */
    void setNeed(UUID playerId, Need need, double value);

    /**
     * Returns true if the player is unconscious.
     *
     * @param playerId UUID of the player
     */
    boolean isUnconscious(UUID playerId);

    /**
     * Makes an online player unconscious. Fires a cancellable {@link PlayerDownedEvent}.
     *
     * @param player online player
     * @return the outcome
     */
    DownResult down(Player player);

    /**
     * Brings an unconscious online player back.
     *
     * @param player online player
     * @return true if the player was unconscious
     */
    boolean revive(Player player);

    /** Returns the ids of every treatment item defined in {@code config.yml}. */
    Set<String> getTreatmentIds();

    /**
     * Creates a treatment item, named in the configured language of the plugin.
     *
     * @param treatmentId id from {@code config.yml}
     * @param amount      stack size, clamped to 1..64
     * @return the item, or {@code null} if the id is unknown
     */
    @Nullable ItemStack createTreatmentItem(String treatmentId, int amount);

    /**
     * Returns true if the player's client has the Medicine mod.
     *
     * @param player online player
     */
    boolean hasMod(Player player);
}
