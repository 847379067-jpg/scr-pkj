package org.fogofwarlabs.sc4j.scr.game.production;

import org.fogofwarlabs.sc4j.scr.game.state.Game;
import org.fogofwarlabs.sc4j.scr.game.unit.Unit;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * SCR-PKJ: the second (army) rally point of a Zerg hatchery, lair or hive, kept beside {@link Unit} so the fork's
 * own unit fields stay untouched.
 * <p>
 * The point is set by Shift+right-click through {@code UnitCommands} and read by {@link UnitRally} when a non-worker
 * unit finishes. {@code ExtensionBlockSection} writes both this table and the worker mineral flag into the saved game.
 */
public final class PkjRally {
    /**
     * One army rally point.
     */
    public static final class ArmyRally {
        private final @Nullable Unit target;
        private final int positionX;
        private final int positionY;
        private final int producerType;

        private ArmyRally(@Nullable Unit target, int positionX, int positionY, int producerType) {
            this.target       = target;
            this.positionX    = positionX;
            this.positionY    = positionY;
            this.producerType = producerType;
        }

        /**
         * @return the target unit, or {@code null} for a ground position
         */
        public @Nullable Unit getTarget() {
            return this.target;
        }

        /**
         * @return the horizontal rally position
         */
        public int getPositionX() {
            return this.positionX;
        }

        /**
         * @return the vertical rally position
         */
        public int getPositionY() {
            return this.positionY;
        }
    }

    /**
     * The worker rally flag of one producer: whether its worker rally point was set on a mineral field.
     */
    private static final class WorkerRally {
        private final int producerType;
        private final boolean mineral;

        private WorkerRally(int producerType, boolean mineral) {
            this.producerType = producerType;
            this.mineral      = mineral;
        }
    }

    /**
     * One army rally in save order.
     */
    public static final class ArmyEntry {
        private final int unitIndex;
        private final int producerType;
        private final int targetIndex;
        private final int positionX;
        private final int positionY;

        private ArmyEntry(int unitIndex, int producerType, int targetIndex, int positionX, int positionY) {
            this.unitIndex    = unitIndex;
            this.producerType = producerType;
            this.targetIndex  = targetIndex;
            this.positionX    = positionX;
            this.positionY    = positionY;
        }

        public int getUnitIndex() {
            return this.unitIndex;
        }

        public int getProducerType() {
            return this.producerType;
        }

        public int getTargetIndex() {
            return this.targetIndex;
        }

        public int getPositionX() {
            return this.positionX;
        }

        public int getPositionY() {
            return this.positionY;
        }
    }

    /**
     * One worker mineral flag in save order.
     */
    public static final class WorkerEntry {
        private final int unitIndex;
        private final int producerType;

        private WorkerEntry(int unitIndex, int producerType) {
            this.unitIndex    = unitIndex;
            this.producerType = producerType;
        }

        public int getUnitIndex() {
            return this.unitIndex;
        }

        public int getProducerType() {
            return this.producerType;
        }
    }

    private static final @NotNull Map<Game, Map<Integer, ArmyRally>> RALLIES = new WeakHashMap<>();
    private static final @NotNull Map<Game, Map<Integer, WorkerRally>> WORKER_RALLIES = new WeakHashMap<>();

    /**
     * Sets the army rally point of a producer.
     *
     * @param game      the game the producer belongs to
     * @param producer  the producer unit
     * @param target    the target unit, or {@code null} for a ground position
     * @param positionX the horizontal rally position
     * @param positionY the vertical rally position
     */
    public static void setArmy(@NotNull Game game, @NotNull Unit producer, @Nullable Unit target, int positionX, int positionY) {
        Map<Integer, ArmyRally> rallies = RALLIES.computeIfAbsent(game, key -> new HashMap<>());

        rallies.put(producer.getIndex(), new ArmyRally(target, positionX, positionY, producer.getUnitId()));
    }

    /**
     * Returns the army rally point of a producer.
     *
     * @param game     the game the producer belongs to
     * @param producer the producer unit
     * @return the army rally point, or {@code null} if the producer has none
     */
    public static @Nullable ArmyRally getArmy(@NotNull Game game, @NotNull Unit producer) {
        Map<Integer, ArmyRally> rallies = RALLIES.get(game);

        if (rallies == null) {
            return null;
        }

        ArmyRally rally = rallies.get(producer.getIndex());

        if (rally == null || rally.producerType != producer.getUnitId()) {
            return null;
        }

        return rally;
    }

    /**
     * Records whether the worker rally point of a producer was set on a mineral field.
     *
     * @param game     the game the producer belongs to
     * @param producer the producer unit
     * @param mineral  {@code true} if the worker rally target is a mineral field, {@code false} otherwise
     */
    public static void setWorkerMineral(@NotNull Game game, @NotNull Unit producer, boolean mineral) {
        Map<Integer, WorkerRally> rallies = WORKER_RALLIES.computeIfAbsent(game, key -> new HashMap<>());

        rallies.put(producer.getIndex(), new WorkerRally(producer.getUnitId(), mineral));
    }

    /**
     * Tells whether the worker rally point of a producer was set on a mineral field.
     *
     * @param game     the game the producer belongs to
     * @param producer the producer unit
     * @return {@code true} if the worker rally target was a mineral field, {@code false} otherwise
     */
    public static boolean isWorkerMineral(@NotNull Game game, @NotNull Unit producer) {
        Map<Integer, WorkerRally> rallies = WORKER_RALLIES.get(game);

        if (rallies == null) {
            return false;
        }

        WorkerRally rally = rallies.get(producer.getIndex());

        return rally != null && rally.producerType == producer.getUnitId() && rally.mineral;
    }

    /**
     * Returns a copy of the army rallies in save order.
     *
     * @param game the game
     * @return the entries, empty without any
     */
    public static @NotNull List<ArmyEntry> snapshotArmy(@NotNull Game game) {
        Map<Integer, ArmyRally> rallies = RALLIES.get(game);
        List<ArmyEntry> entries = new ArrayList<>();

        if (rallies == null) {
            return entries;
        }

        for (Map.Entry<Integer, ArmyRally> entry : rallies.entrySet()) {
            ArmyRally rally = entry.getValue();
            Unit target = rally.target;

            entries.add(new ArmyEntry(entry.getKey(),
                                      rally.producerType,
                                      target == null ? -1 : target.getIndex(),
                                      rally.positionX,
                                      rally.positionY));
        }

        return entries;
    }

    /**
     * Returns the workers whose rally point is a mineral field.
     *
     * @param game the game
     * @return the entries, empty without any
     */
    public static @NotNull List<WorkerEntry> snapshotWorkers(@NotNull Game game) {
        Map<Integer, WorkerRally> rallies = WORKER_RALLIES.get(game);
        List<WorkerEntry> entries = new ArrayList<>();

        if (rallies == null) {
            return entries;
        }

        for (Map.Entry<Integer, WorkerRally> entry : rallies.entrySet()) {
            if (entry.getValue().mineral) {
                entries.add(new WorkerEntry(entry.getKey(), entry.getValue().producerType));
            }
        }

        return entries;
    }

    /**
     * Clears both rally tables of a game before a restore.
     *
     * @param game the game
     */
    public static void clear(@NotNull Game game) {
        RALLIES.remove(game);
        WORKER_RALLIES.remove(game);
    }

    /**
     * Restores one army rally.
     *
     * @param game         the game
     * @param unitIndex    the producer's pool index
     * @param producerType the producer's unit type
     * @param targetIndex  the target's pool index, or a negative value for none
     * @param positionX    the horizontal rally position
     * @param positionY    the vertical rally position
     */
    public static void restoreArmy(@NotNull Game game, int unitIndex, int producerType, int targetIndex, int positionX, int positionY) {
        Unit target = null;

        if (targetIndex > 0) {
            Unit candidate = game.getUnitSystem().requireUnitPool().getUnit(targetIndex);
            target = candidate == null || candidate.isDestroyed() ? null : candidate;
        }

        RALLIES.computeIfAbsent(game, key -> new HashMap<>())
               .put(unitIndex, new ArmyRally(target, positionX, positionY, producerType));
    }

    /**
     * Restores one worker mineral flag.
     *
     * @param game         the game
     * @param unitIndex    the producer's pool index
     * @param producerType the producer's unit type
     */
    public static void restoreWorker(@NotNull Game game, int unitIndex, int producerType) {
        WORKER_RALLIES.computeIfAbsent(game, key -> new HashMap<>())
                      .put(unitIndex, new WorkerRally(producerType, true));
    }

    private PkjRally() {
    }
}
