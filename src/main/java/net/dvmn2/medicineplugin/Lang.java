package net.dvmn2.medicineplugin;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * Player-visible messages in Russian and English, written in MiniMessage.
 * <p>
 * This is the only class with static mutable state: the configured language, which is volatile.
 * Dynamic values must be passed as {@link TagResolver}s, never concatenated into a template.
 */
public final class Lang {

    /** Message keys. Every key has both a Russian and an English variant. */
    public enum Key {
        ONLY_PLAYERS,
        NO_PERMISSION,
        RELOADED,
        CANCELLED,
        UNKNOWN_CONDITION,
        UNKNOWN_TREATMENT,
        UNKNOWN_NEED,
        INVALID_PART,
        APPLIED,
        APPLY_UNCHANGED,
        APPLY_METER,
        APPLY_IMMUNE,
        CURED,
        GIVEN,
        NEED_SET,
        DOWNED,
        DOWN_ALREADY,
        REVIVED,
        NOT_DOWN,
        CLEARED,
        STATUS_HEADER,
        STATUS_NEEDS,
        STATUS_UNCONSCIOUS,
        STATUS_HEALTHY,
        STATUS_CONDITION,
        PART_HEAD,
        PART_TORSO,
        PART_LEFT_ARM,
        PART_RIGHT_ARM,
        PART_LEFT_LEG,
        PART_RIGHT_LEG,
        PART_BODY,
        DOWNED_SELF,
        REVIVED_SELF,
        UNCONSCIOUS_BAR,
        BLED_OUT,
        TREAT_START,
        TREAT_PROGRESS,
        TREAT_INTERRUPTED,
        TREAT_DONE,
        TREATED_BY,
        REVIVE_DONE,
        TREAT_NOTHING,
        TREAT_NO_SELF,
        TREAT_NO_OTHERS,
        TREAT_BUSY
    }

    private static final MiniMessage MM = MiniMessage.miniMessage();
    private static final Map<Key, String> RU = new EnumMap<>(Key.class);
    private static final Map<Key, String> EN = new EnumMap<>(Key.class);

    private static volatile String language = "auto";

    static {
        put(Key.ONLY_PLAYERS,
                "<red>Эту команду могут использовать только игроки.",
                "<red>This command can only be used by players.");
        put(Key.NO_PERMISSION,
                "<red>У вас нет прав на это действие.",
                "<red>You do not have permission to do that.");
        put(Key.RELOADED,
                "<green>Конфигурация перезагружена.",
                "<green>Configuration reloaded.");
        put(Key.CANCELLED,
                "<red>Изменение для <yellow><player></yellow> отменено другим плагином.",
                "<red>The change for <yellow><player></yellow> was cancelled by another plugin.");
        put(Key.UNKNOWN_CONDITION,
                "<red>Неизвестное состояние: <yellow><id></yellow>",
                "<red>Unknown condition: <yellow><id></yellow>");
        put(Key.UNKNOWN_TREATMENT,
                "<red>Неизвестное средство лечения: <yellow><id></yellow>",
                "<red>Unknown treatment: <yellow><id></yellow>");
        put(Key.UNKNOWN_NEED,
                "<red>Неизвестная потребность: <yellow><id></yellow>. Доступно: satiety, hydration, energy",
                "<red>Unknown need: <yellow><id></yellow>. Available: satiety, hydration, energy");
        put(Key.INVALID_PART,
                "<red>Это состояние нельзя наложить на указанную часть тела.",
                "<red>This condition cannot be applied to that body part.");
        put(Key.APPLIED,
                "<green>Игроку <yellow><player></yellow> добавлено состояние <yellow><condition></yellow>.",
                "<green>Applied <yellow><condition></yellow> to <yellow><player></yellow>.");
        put(Key.APPLY_UNCHANGED,
                "<gray>У игрока <yellow><player></yellow> уже есть <yellow><condition></yellow> не слабее.",
                "<gray><yellow><player></yellow> already has <yellow><condition></yellow> at that severity or higher.");
        put(Key.APPLY_METER,
                "<red>Это состояние зависит от шкалы потребности. Измените шкалу командой <yellow>/medicine need</yellow>.",
                "<red>This condition follows a need meter. Change the meter with <yellow>/medicine need</yellow>.");
        put(Key.APPLY_IMMUNE,
                "<red>Игрок <yellow><player></yellow> имеет иммунитет (medicine.bypass).",
                "<red><yellow><player></yellow> is immune (medicine.bypass).");
        put(Key.CURED,
                "<green>У игрока <yellow><player></yellow> снято состояний: <yellow><count></yellow>",
                "<green>Removed <yellow><count></yellow> condition(s) from <yellow><player></yellow>.");
        put(Key.GIVEN,
                "<green>Игроку <yellow><player></yellow> выдано: <yellow><item> x<count></yellow>",
                "<green>Gave <yellow><item> x<count></yellow> to <yellow><player></yellow>.");
        put(Key.NEED_SET,
                "<green>Шкала <yellow><need></yellow> у игрока <yellow><player></yellow>: <yellow><value></yellow>",
                "<green><yellow><player></yellow>'s <yellow><need></yellow> set to <yellow><value></yellow>.");
        put(Key.DOWNED,
                "<green>Игрок <yellow><player></yellow> без сознания.",
                "<green><yellow><player></yellow> is now unconscious.");
        put(Key.DOWN_ALREADY,
                "<gray>Игрок <yellow><player></yellow> уже без сознания.",
                "<gray><yellow><player></yellow> is already unconscious.");
        put(Key.REVIVED,
                "<green>Игрок <yellow><player></yellow> приведён в сознание.",
                "<green>Revived <yellow><player></yellow>.");
        put(Key.NOT_DOWN,
                "<gray>Игрок <yellow><player></yellow> в сознании.",
                "<gray><yellow><player></yellow> is conscious.");
        put(Key.CLEARED,
                "<green>Состояния игрока <yellow><player></yellow> сброшены.",
                "<green>Cleared the conditions of <yellow><player></yellow>.");
        put(Key.STATUS_HEADER,
                "<gold>Состояние игрока <yellow><player></yellow>",
                "<gold>Condition of <yellow><player></yellow>");
        put(Key.STATUS_NEEDS,
                "<gray>Сытость <yellow><satiety></yellow> · жажда <yellow><hydration></yellow> · "
                        + "энергия <yellow><energy></yellow>",
                "<gray>Satiety <yellow><satiety></yellow> · hydration <yellow><hydration></yellow> · "
                        + "energy <yellow><energy></yellow>");
        put(Key.STATUS_UNCONSCIOUS,
                "<red>Без сознания, до смерти: <yellow><seconds></yellow> с",
                "<red>Unconscious, <yellow><seconds></yellow> s until death");
        put(Key.STATUS_HEALTHY,
                "<green>Травм и болезней нет.",
                "<green>No injuries or illnesses.");
        put(Key.STATUS_CONDITION,
                "<gray>- <yellow><condition></yellow> (<part>), тяжесть <yellow><severity></yellow>",
                "<gray>- <yellow><condition></yellow> (<part>), severity <yellow><severity></yellow>");
        put(Key.PART_HEAD, "голова", "head");
        put(Key.PART_TORSO, "торс", "torso");
        put(Key.PART_LEFT_ARM, "левая рука", "left arm");
        put(Key.PART_RIGHT_ARM, "правая рука", "right arm");
        put(Key.PART_LEFT_LEG, "левая нога", "left leg");
        put(Key.PART_RIGHT_LEG, "правая нога", "right leg");
        put(Key.PART_BODY, "всё тело", "whole body");
        put(Key.DOWNED_SELF,
                "<red>Вы потеряли сознание. Вам нужна помощь.",
                "<red>You lost consciousness. You need help.");
        put(Key.REVIVED_SELF,
                "<green>Вы пришли в себя.",
                "<green>You came to.");
        put(Key.UNCONSCIOUS_BAR,
                "<red>Без сознания · до смерти <yellow><seconds></yellow> с",
                "<red>Unconscious · <yellow><seconds></yellow> s until death");
        put(Key.BLED_OUT,
                "<player> истёк кровью",
                "<player> bled out");
        put(Key.TREAT_START,
                "<gray>Лечение... не двигайтесь.",
                "<gray>Treating... hold still.");
        put(Key.TREAT_PROGRESS,
                "<gray>Лечение: <yellow><percent>%</yellow>",
                "<gray>Treating: <yellow><percent>%</yellow>");
        put(Key.TREAT_INTERRUPTED,
                "<red>Лечение прервано.",
                "<red>Treatment interrupted.");
        put(Key.TREAT_DONE,
                "<green>Лечение <yellow><player></yellow> завершено.",
                "<green>Finished treating <yellow><player></yellow>.");
        put(Key.TREATED_BY,
                "<green>Игрок <yellow><player></yellow> оказал вам помощь.",
                "<green><yellow><player></yellow> treated you.");
        put(Key.REVIVE_DONE,
                "<green>Вы привели в сознание игрока <yellow><player></yellow>.",
                "<green>You revived <yellow><player></yellow>.");
        put(Key.TREAT_NOTHING,
                "<gray>Это средство сейчас не нужно.",
                "<gray>Nothing to treat with this.");
        put(Key.TREAT_NO_SELF,
                "<red>Это средство нельзя применить на себе.",
                "<red>You cannot use this on yourself.");
        put(Key.TREAT_NO_OTHERS,
                "<red>Это средство нельзя применить на других.",
                "<red>You cannot use this on others.");
        put(Key.TREAT_BUSY,
                "<gray>Вы уже кого-то лечите.",
                "<gray>You are already treating someone.");
        verify();
    }

    private Lang() {
    }

    /**
     * Sets the configured language.
     *
     * @param value {@code ru}, {@code en} or {@code auto}; anything blank or {@code null} means {@code auto}
     */
    public static void setLanguage(String value) {
        language = value == null || value.isBlank() ? "auto" : value.toLowerCase(Locale.ROOT);
    }

    /**
     * Renders a message for the given recipient.
     *
     * @param key       message key
     * @param sender    recipient; decides the language when the configured language is {@code auto}
     * @param resolvers placeholder values
     */
    public static Component get(Key key, CommandSender sender, TagResolver... resolvers) {
        return MM.deserialize(table(sender).get(key), resolvers);
    }

    private static void put(Key key, String ru, String en) {
        RU.put(key, ru);
        EN.put(key, en);
    }

    private static void verify() {
        for (Key key : Key.values()) {
            if (!RU.containsKey(key) || !EN.containsKey(key)) {
                throw new IllegalStateException("Missing translation for " + key);
            }
        }
    }

    private static Map<Key, String> table(CommandSender sender) {
        return switch (language) {
            case "ru" -> RU;
            case "en" -> EN;
            default -> sender instanceof Player player
                    && "ru".equalsIgnoreCase(player.locale().getLanguage()) ? RU : EN;
        };
    }
}
