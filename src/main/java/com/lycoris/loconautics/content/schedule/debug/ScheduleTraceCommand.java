package com.lycoris.loconautics.content.schedule.debug;

import com.lycoris.loconautics.config.DiagnosticsConfig;
import com.lycoris.loconautics.content.schedule.SableScheduleRuntime;
import com.lycoris.loconautics.trainphysics.debug.RailDebug;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

import static com.lycoris.loconautics.foundation.LogFormat.shortId;

public final class ScheduleTraceCommand {
    private static final String SELECT_FIRST = "select a train first";

    private ScheduleTraceCommand() {
    }

    public static void addBranch(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(Commands.literal("schedlog")
                .executes(ctx -> {
                    DiagnosticsConfig.Channel.SCHEDULE.toggle();
                    return reply(ctx);
                })
                .then(Commands.literal("on").executes(ctx -> set(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> set(ctx, false)))
                .then(Commands.literal("focus")
                        .executes(ScheduleTraceCommand::focus)
                        .then(Commands.literal("clear").executes(ctx -> {
                            ScheduleTrace.setFocus(null);
                            ctx.getSource().sendSuccess(() -> Component.literal("schedule log focus cleared"), false);
                            return 1;
                        })))
                .then(Commands.literal("dump").executes(ScheduleTraceCommand::dump))
                .then(Commands.literal("state").executes(ScheduleTraceCommand::state)));
    }

    private static int reply(CommandContext<CommandSourceStack> ctx) {
        boolean on = DiagnosticsConfig.Channel.SCHEDULE.value();
        ctx.getSource().sendSuccess(() -> Component.literal("schedule log " + (on ? "on" : "off")), false);
        return 1;
    }

    private static int set(CommandContext<CommandSourceStack> ctx, boolean wanted) {
        if (DiagnosticsConfig.Channel.SCHEDULE.value() != wanted) {
            DiagnosticsConfig.Channel.SCHEDULE.toggle();
        }
        return reply(ctx);
    }

    private static int focus(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID selected = RailDebug.selectedTrain(ctx.getSource().getPlayerOrException());
        if (selected == null) {
            ctx.getSource().sendFailure(Component.literal(SELECT_FIRST));
            return 0;
        }
        ScheduleTrace.setFocus(SableScheduleRuntime.consistKey(selected));
        ctx.getSource().sendSuccess(() -> Component.literal("schedule log focused on " + shortId(selected)), false);
        return 1;
    }

    private static int dump(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID selected = RailDebug.selectedTrain(ctx.getSource().getPlayerOrException());
        if (selected == null) {
            ctx.getSource().sendFailure(Component.literal(SELECT_FIRST));
            return 0;
        }
        List<String> lines = ScheduleTrace.dump(SableScheduleRuntime.consistKey(selected));
        if (lines.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.literal("no events"), false);
            return 1;
        }
        for (String line : lines) {
            ctx.getSource().sendSuccess(() -> Component.literal(line), false);
        }
        return lines.size();
    }

    private static int state(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        UUID selected = RailDebug.selectedTrain(ctx.getSource().getPlayerOrException());
        if (selected == null) {
            ctx.getSource().sendFailure(Component.literal(SELECT_FIRST));
            return 0;
        }
        SableScheduleRuntime runtime = SableScheduleRuntime.get(SableScheduleRuntime.consistKey(selected));
        if (runtime == null) {
            ctx.getSource().sendSuccess(() -> Component.literal("no schedule on " + shortId(selected)), false);
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(runtime.debugState()), false);
        return 1;
    }
}
