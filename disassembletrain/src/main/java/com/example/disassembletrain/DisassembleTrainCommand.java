package com.example.disassembletrain;

import java.util.List;
import java.util.Optional;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.simibubi.create.Create;
import com.simibubi.create.content.trains.entity.Carriage;
import com.simibubi.create.content.trains.entity.CarriageContraptionEntity;
import com.simibubi.create.content.trains.entity.Train;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * /disassembletrain [force] [yOffset]
 *
 * Desassemble le train de Create que le joueur regarde, sans station.
 * Utilise la vraie methode Train.disassemble(Direction, BlockPos) de Create.
 */
public class DisassembleTrainCommand {
    private static final double MAX_RAY_DISTANCE = 64.0;
    private static final double MAX_FALLBACK_DISTANCE = 12.0;

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("disassembletrain")
            .requires(source -> source.hasPermission(2))
            .executes(ctx -> run(ctx.getSource(), 0, false))
            .then(Commands.argument("yOffset", IntegerArgumentType.integer(-8, 8))
                .executes(ctx -> run(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "yOffset"), false)))
            .then(Commands.literal("force")
                .executes(ctx -> run(ctx.getSource(), 0, true))
                .then(Commands.argument("yOffset", IntegerArgumentType.integer(-8, 8))
                    .executes(ctx -> run(ctx.getSource(), IntegerArgumentType.getInteger(ctx, "yOffset"), true)))));
    }

    private static int run(CommandSourceStack source, int yOffset, boolean force) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (Exception e) {
            return fail(source, "Cette commande doit etre lancee par un joueur.");
        }

        ServerLevel level = source.getLevel();

        CarriageContraptionEntity target = findLookedAtCarriage(player, level);
        if (target == null)
            return fail(source, "Aucun wagon de train trouve. Regarde le train de plus pres.");

        Train train = Create.RAILWAYS.sided(level).trains.get(target.trainId);
        if (train == null)
            return fail(source, "Train introuvable dans Create (train deja supprime ou corrompu).");

        String trainName = train.name == null ? "?" : train.name.getString();

        if (!train.canDisassemble())
            return fail(source, "Le train '" + trainName + "' ne peut pas etre desassemble : "
                + "il doit etre a plat (pas en pente), droit et aligne sur un axe, "
                + "et pas sur plusieurs dimensions.");

        if (!force && Math.abs(train.speed) > 0.01)
            return fail(source, "Le train bouge encore. Arrete-le, ou utilise /disassembletrain force.");

        List<Carriage> carriages = train.carriages;
        int n = carriages.size();
        if (n == 0)
            return fail(source, "Le train n'a aucun wagon.");

        boolean backwards = train.currentlyBackwards;

        // Create place d'abord le wagon "premier" (dernier si le train recule),
        // puis les suivants de plus en plus loin dans la direction d'assemblage.
        Carriage first = carriages.get(backwards ? n - 1 : 0);
        CarriageContraptionEntity firstEntity = first.anyAvailableEntity();
        if (firstEntity == null)
            return fail(source, "Le premier wagon n'est pas charge. Approche-toi du train.");

        Vec3 firstPos = firstEntity.position();

        Direction direction = null;
        if (n >= 2) {
            Carriage second = carriages.get(backwards ? n - 2 : 1);
            CarriageContraptionEntity secondEntity = second.anyAvailableEntity();
            if (secondEntity == null)
                return fail(source, "Le deuxieme wagon n'est pas charge. Approche-toi du train.");
            Vec3 delta = secondEntity.position().subtract(firstPos);
            if (delta.x * delta.x + delta.z * delta.z > 1.0E-4)
                direction = Direction.getNearest(delta.x, 0, delta.z);
        }
        if (direction == null)
            direction = Direction.fromYRot(firstEntity.getYRot());

        // Position actuelle du premier wagon, en bloc.
        BlockPos firstBlock = new BlockPos(
            Mth.floor(firstPos.x + 1.0E-3),
            Mth.floor(firstPos.y + 1.0E-3) + yOffset,
            Mth.floor(firstPos.z + 1.0E-3));

        // Create place le premier wagon a: pos + direction * d0
        // avec d0 = 1 (ou 1 + bogeySpacing si le train recule).
        int d0 = backwards ? 1 + first.bogeySpacing : 1;
        BlockPos assemblyPos = firstBlock.relative(direction, -d0);

        boolean success;
        try {
            success = train.disassemble(direction, assemblyPos);
        } catch (Exception e) {
            return fail(source, "Erreur pendant le desassemblage : " + e);
        }

        if (!success)
            return fail(source, "Create a refuse de desassembler le train '" + trainName + "'.");

        Direction finalDirection = direction;
        source.sendSuccess(() -> Component.literal("Train '" + trainName + "' desassemble (direction "
            + finalDirection.getName() + ")."), true);
        return 1;
    }

    /** Wagon touche par le regard du joueur, sinon le wagon le plus proche. */
    private static CarriageContraptionEntity findLookedAtCarriage(ServerPlayer player, ServerLevel level) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(MAX_RAY_DISTANCE));

        List<CarriageContraptionEntity> candidates = level.getEntitiesOfClass(
            CarriageContraptionEntity.class,
            new AABB(eye, end).inflate(MAX_FALLBACK_DISTANCE));

        CarriageContraptionEntity best = null;
        double bestDistance = Double.MAX_VALUE;

        for (CarriageContraptionEntity entity : candidates) {
            AABB box = entity.getBoundingBox().inflate(0.5);
            double distance;
            if (box.contains(eye)) {
                distance = 0;
            } else {
                Optional<Vec3> hit = box.clip(eye, end);
                if (hit.isEmpty())
                    continue;
                distance = eye.distanceToSqr(hit.get());
            }
            if (distance < bestDistance) {
                bestDistance = distance;
                best = entity;
            }
        }
        if (best != null)
            return best;

        // Rien au bout du regard : on prend le wagon le plus proche.
        double bestNear = MAX_FALLBACK_DISTANCE * MAX_FALLBACK_DISTANCE;
        for (CarriageContraptionEntity entity : candidates) {
            double d = entity.position().distanceToSqr(player.position());
            if (d < bestNear) {
                bestNear = d;
                best = entity;
            }
        }
        return best;
    }

    private static int fail(CommandSourceStack source, String message) {
        source.sendFailure(Component.literal(message));
        return 0;
    }
}
