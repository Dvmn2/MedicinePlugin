package net.dvmn2.medicineplugin.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import net.dvmn2.medicineplugin.Lang;
import net.dvmn2.medicineplugin.MedicineManager;
import net.dvmn2.medicineplugin.MedicinePlugin;
import net.dvmn2.medicineplugin.Permissions;
import net.dvmn2.medicineplugin.TreatmentItemFactory;
import net.dvmn2.medicineplugin.api.BodyPart;
import net.dvmn2.medicineplugin.api.ConditionResult;
import net.dvmn2.medicineplugin.api.DownResult;
import net.dvmn2.medicineplugin.api.Need;
import net.dvmn2.medicineplugin.api.PlayerConditionApplyEvent;
import net.dvmn2.medicineplugin.api.PlayerConditionRemoveEvent;
import net.dvmn2.medicineplugin.api.PlayerDownedEvent;
import net.dvmn2.medicineplugin.config.ConditionDef;
import net.dvmn2.medicineplugin.config.Definitions;
import net.dvmn2.medicineplugin.model.Condition;
import net.dvmn2.medicineplugin.model.PlayerHealth;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * The {@code /medicine} command.
 * <pre>
 * /medicine
 *   reload
 *   status [&lt;targets&gt;]
 *   give &lt;targets&gt; &lt;treatment&gt; [&lt;amount&gt;]
 *   apply &lt;targets&gt; &lt;condition&gt; [&lt;part&gt; [&lt;severity&gt;]]
 *   cure &lt;targets&gt; &lt;condition|all&gt; [&lt;part&gt;]
 *   need &lt;targets&gt; &lt;satiety|hydration|energy&gt; &lt;value&gt;
 *   down &lt;targets&gt;
 *   revive &lt;targets&gt;
 *   clear &lt;targets&gt;
 * </pre>
 */
public final class MedicineCommand {

    private static final String ARG_TARGETS = "targets";
    private static final String ARG_CONDITION = "condition";
    private static final String ARG_PART = "part";
    private static final String ARG_SEVERITY = "severity";
    private static final String ARG_TREATMENT = "treatment";
    private static final String ARG_AMOUNT = "amount";
    private static final String ARG_NEED = "need";
    private static final String ARG_VALUE = "value";
    private static final String ALL = "all";
    private static final int MAX_SEVERITY = 9;
    private static final int MAX_STACK = 64;

    private final MedicinePlugin plugin;
    private final MedicineManager manager;
    private final TreatmentItemFactory items;
    private final Supplier<Definitions> definitions;

    public MedicineCommand(MedicinePlugin plugin, MedicineManager manager, TreatmentItemFactory items,
                           Supplier<Definitions> definitions) {
        this.plugin = plugin;
        this.manager = manager;
        this.items = items;
        this.definitions = definitions;
    }

    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("medicine")
                .requires(src -> src.getSender().hasPermission(Permissions.USE))
                .then(Commands.literal("reload")
                        .requires(src -> src.getSender().hasPermission(Permissions.RELOAD))
                        .executes(this::reload))
                .then(Commands.literal("status")
                        .executes(this::statusSelf)
                        .then(targets().requires(src -> src.getSender().hasPermission(Permissions.MANAGE))
                                .executes(this::statusOthers)))
                .then(Commands.literal("give").requires(this::canManage)
                        .then(targets().then(Commands.argument(ARG_TREATMENT, StringArgumentType.word())
                                .suggests((ctx, b) -> suggest(definitions.get().treatments().ids(), b))
                                .executes(ctx -> give(ctx, 1))
                                .then(Commands.argument(ARG_AMOUNT, IntegerArgumentType.integer(1, MAX_STACK))
                                        .executes(ctx -> give(ctx, IntegerArgumentType.getInteger(ctx, ARG_AMOUNT)))))))
                .then(Commands.literal("apply").requires(this::canManage)
                        .then(targets().then(Commands.argument(ARG_CONDITION, StringArgumentType.word())
                                .suggests((ctx, b) -> suggest(definitions.get().conditions().ids(), b))
                                .executes(ctx -> apply(ctx, null, 1))
                                .then(Commands.argument(ARG_PART, StringArgumentType.word())
                                        .suggests((ctx, b) -> suggest(partNames(), b))
                                        .executes(ctx -> apply(ctx, partArg(ctx), 1))
                                        .then(Commands.argument(ARG_SEVERITY,
                                                        IntegerArgumentType.integer(1, MAX_SEVERITY))
                                                .executes(ctx -> apply(ctx, partArg(ctx),
                                                        IntegerArgumentType.getInteger(ctx, ARG_SEVERITY))))))))
                .then(Commands.literal("cure").requires(this::canManage)
                        .then(targets().then(Commands.argument(ARG_CONDITION, StringArgumentType.word())
                                .suggests((ctx, b) -> suggest(conditionsAndAll(), b))
                                .executes(ctx -> cure(ctx, null))
                                .then(Commands.argument(ARG_PART, StringArgumentType.word())
                                        .suggests((ctx, b) -> suggest(partNames(), b))
                                        .executes(ctx -> cure(ctx, partArg(ctx)))))))
                .then(Commands.literal("need").requires(this::canManage)
                        .then(targets().then(Commands.argument(ARG_NEED, StringArgumentType.word())
                                .suggests((ctx, b) -> suggest(needNames(), b))
                                .then(Commands.argument(ARG_VALUE, DoubleArgumentType.doubleArg(0, Need.MAX))
                                        .executes(this::need)))))
                .then(Commands.literal("down").requires(this::canManage).then(targets().executes(this::down)))
                .then(Commands.literal("revive").requires(this::canManage).then(targets().executes(this::revive)))
                .then(Commands.literal("clear").requires(this::canManage).then(targets().executes(this::clear)))
                .build();
    }

    // ---------- Handlers ----------

    private int reload(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        plugin.reloadAll();
        sender.sendMessage(Lang.get(Lang.Key.RELOADED, sender));
        return Command.SINGLE_SUCCESS;
    }

    private int statusSelf(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        if (!(ctx.getSource().getExecutor() instanceof Player player)) {
            sender.sendMessage(Lang.get(Lang.Key.ONLY_PLAYERS, sender));
            return 0;
        }
        showStatus(sender, player);
        return Command.SINGLE_SUCCESS;
    }

    private int statusOthers(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        List<Player> targets = resolvePlayers(ctx);
        for (Player target : targets) {
            showStatus(sender, target);
        }
        return targets.size();
    }

    private int give(CommandContext<CommandSourceStack> ctx, int amount) {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, ARG_TREATMENT);
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            ItemStack item = items.create(id, amount);
            if (item == null) {
                sender.sendMessage(Lang.get(Lang.Key.UNKNOWN_TREATMENT, sender, Placeholder.unparsed("id", id)));
                return 0;
            }
            for (ItemStack left : target.getInventory().addItem(item).values()) {
                target.getWorld().dropItemNaturally(target.getLocation(), left);
            }
            sender.sendMessage(Lang.get(Lang.Key.GIVEN, sender, Placeholder.unparsed("player", target.getName()),
                    Placeholder.unparsed("count", String.valueOf(amount)), Placeholder.unparsed("item", id)));
            done++;
        }
        return done;
    }

    private int apply(CommandContext<CommandSourceStack> ctx, BodyPart chosen, int severity) {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, ARG_CONDITION);
        ConditionDef def = definitions.get().conditions().get(id);
        if (def == null) {
            sender.sendMessage(Lang.get(Lang.Key.UNKNOWN_CONDITION, sender, Placeholder.unparsed("id", id)));
            return 0;
        }
        BodyPart part = chosen != null ? chosen : def.parts().iterator().next();
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            ConditionResult result = manager.apply(target.getUniqueId(), id, part, severity,
                    PlayerConditionApplyEvent.Cause.COMMAND);
            sender.sendMessage(Lang.get(applyKey(result), sender, Placeholder.unparsed("player", target.getName()),
                    Placeholder.unparsed("condition", id)));
            done += result == ConditionResult.SUCCESS ? 1 : 0;
        }
        return done;
    }

    private int cure(CommandContext<CommandSourceStack> ctx, BodyPart part) {
        CommandSender sender = ctx.getSource().getSender();
        String id = StringArgumentType.getString(ctx, ARG_CONDITION);
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            int removed = id.equals(ALL)
                    ? manager.removeAll(target.getUniqueId(), PlayerConditionRemoveEvent.Cause.COMMAND)
                    : manager.remove(target.getUniqueId(), id, part, PlayerConditionRemoveEvent.Cause.COMMAND);
            sender.sendMessage(Lang.get(Lang.Key.CURED, sender, Placeholder.unparsed("player", target.getName()),
                    Placeholder.unparsed("count", String.valueOf(removed))));
            done++;
        }
        return done;
    }

    private int need(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        String name = StringArgumentType.getString(ctx, ARG_NEED).toUpperCase(Locale.ROOT);
        Need need;
        try {
            need = Need.valueOf(name);
        } catch (IllegalArgumentException ex) {
            sender.sendMessage(Lang.get(Lang.Key.UNKNOWN_NEED, sender, Placeholder.unparsed("id", name)));
            return 0;
        }
        double value = DoubleArgumentType.getDouble(ctx, ARG_VALUE);
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            manager.setNeed(target.getUniqueId(), need, value);
            sender.sendMessage(Lang.get(Lang.Key.NEED_SET, sender, Placeholder.unparsed("player", target.getName()),
                    Placeholder.unparsed("need", need.name().toLowerCase(Locale.ROOT)),
                    Placeholder.unparsed("value", format(value))));
            done++;
        }
        return done;
    }

    private int down(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            DownResult result = manager.down(target, PlayerDownedEvent.Cause.API);
            Lang.Key key = switch (result) {
                case SUCCESS -> Lang.Key.DOWNED;
                case ALREADY_DOWN -> Lang.Key.DOWN_ALREADY;
                case IMMUNE -> Lang.Key.APPLY_IMMUNE;
                case CANCELLED -> Lang.Key.CANCELLED;
            };
            sender.sendMessage(Lang.get(key, sender, Placeholder.unparsed("player", target.getName())));
            done += result == DownResult.SUCCESS ? 1 : 0;
        }
        return done;
    }

    private int revive(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            boolean revived = manager.revive(target, null);
            sender.sendMessage(Lang.get(revived ? Lang.Key.REVIVED : Lang.Key.NOT_DOWN, sender,
                    Placeholder.unparsed("player", target.getName())));
            done += revived ? 1 : 0;
        }
        return done;
    }

    private int clear(CommandContext<CommandSourceStack> ctx) {
        CommandSender sender = ctx.getSource().getSender();
        int done = 0;
        for (Player target : resolvePlayers(ctx)) {
            manager.removeAll(target.getUniqueId(), PlayerConditionRemoveEvent.Cause.COMMAND);
            manager.revive(target, null);
            sender.sendMessage(Lang.get(Lang.Key.CLEARED, sender, Placeholder.unparsed("player", target.getName())));
            done++;
        }
        return done;
    }

    // ---------- Output ----------

    private void showStatus(CommandSender sender, Player target) {
        PlayerHealth health = manager.health(target.getUniqueId());
        sender.sendMessage(Lang.get(Lang.Key.STATUS_HEADER, sender, Placeholder.unparsed("player", target.getName())));
        sender.sendMessage(Lang.get(Lang.Key.STATUS_NEEDS, sender,
                Placeholder.unparsed("satiety", format(health.getNeed(Need.SATIETY))),
                Placeholder.unparsed("hydration", format(health.getNeed(Need.HYDRATION))),
                Placeholder.unparsed("energy", format(health.getNeed(Need.ENERGY)))));
        if (health.isUnconscious()) {
            sender.sendMessage(Lang.get(Lang.Key.STATUS_UNCONSCIOUS, sender, Placeholder.unparsed("seconds",
                    String.valueOf((int) Math.ceil(health.getBleedoutSeconds())))));
        }
        if (health.conditions().isEmpty()) {
            sender.sendMessage(Lang.get(Lang.Key.STATUS_HEALTHY, sender));
            return;
        }
        for (Condition condition : health.conditions()) {
            sender.sendMessage(Lang.get(Lang.Key.STATUS_CONDITION, sender,
                    Placeholder.unparsed("condition", condition.id().replace('_', ' ')),
                    Placeholder.component("part", Lang.get(partKey(condition.part()), sender)),
                    Placeholder.unparsed("severity", String.valueOf(condition.severity()))));
        }
    }

    private static Lang.Key applyKey(ConditionResult result) {
        return switch (result) {
            case SUCCESS -> Lang.Key.APPLIED;
            case UNCHANGED -> Lang.Key.APPLY_UNCHANGED;
            case UNKNOWN_CONDITION -> Lang.Key.UNKNOWN_CONDITION;
            case INVALID_PART -> Lang.Key.INVALID_PART;
            case METER_DRIVEN -> Lang.Key.APPLY_METER;
            case IMMUNE -> Lang.Key.APPLY_IMMUNE;
            case CANCELLED -> Lang.Key.CANCELLED;
        };
    }

    /** Returns the {@link Lang.Key} that names a body part. */
    public static Lang.Key partKey(BodyPart part) {
        return switch (part) {
            case HEAD -> Lang.Key.PART_HEAD;
            case TORSO -> Lang.Key.PART_TORSO;
            case LEFT_ARM -> Lang.Key.PART_LEFT_ARM;
            case RIGHT_ARM -> Lang.Key.PART_RIGHT_ARM;
            case LEFT_LEG -> Lang.Key.PART_LEFT_LEG;
            case RIGHT_LEG -> Lang.Key.PART_RIGHT_LEG;
            case BODY -> Lang.Key.PART_BODY;
        };
    }

    // ---------- Helpers ----------

    private RequiredArgumentBuilder<CommandSourceStack, PlayerSelectorArgumentResolver> targets() {
        return Commands.argument(ARG_TARGETS, ArgumentTypes.players());
    }

    private boolean canManage(CommandSourceStack src) {
        return src.getSender().hasPermission(Permissions.MANAGE);
    }

    private static BodyPart partArg(CommandContext<CommandSourceStack> ctx) {
        return BodyPart.parse(StringArgumentType.getString(ctx, ARG_PART));
    }

    private static List<Player> resolvePlayers(CommandContext<CommandSourceStack> ctx) {
        try {
            return ctx.getArgument(ARG_TARGETS, PlayerSelectorArgumentResolver.class).resolve(ctx.getSource());
        } catch (CommandSyntaxException ex) {
            return List.of();
        }
    }

    private static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder) {
        String prefix = builder.getRemaining().toLowerCase(Locale.ROOT);
        for (String value : values) {
            if (value.toLowerCase(Locale.ROOT).startsWith(prefix)) {
                builder.suggest(value);
            }
        }
        return builder.buildFuture();
    }

    private List<String> conditionsAndAll() {
        List<String> result = new ArrayList<>(definitions.get().conditions().ids());
        result.add(ALL);
        return result;
    }

    private static List<String> partNames() {
        List<String> result = new ArrayList<>();
        for (BodyPart part : BodyPart.values()) {
            result.add(part.name().toLowerCase(Locale.ROOT));
        }
        return result;
    }

    private static List<String> needNames() {
        List<String> result = new ArrayList<>();
        for (Need need : Need.values()) {
            result.add(need.name().toLowerCase(Locale.ROOT));
        }
        return result;
    }

    private static String format(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
