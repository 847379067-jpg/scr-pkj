package org.fogofwarlabs.sc4j.scr.game.save.section;

import org.fogofwarlabs.sc4j.scr.game.production.PkjRally;
import org.fogofwarlabs.sc4j.scr.game.save.SaveFileReader;
import org.fogofwarlabs.sc4j.scr.game.save.SaveFileWriter;
import org.fogofwarlabs.sc4j.scr.game.save.SaveGameContext;
import org.fogofwarlabs.sc4j.scr.game.save.SaveSection;
import org.jetbrains.annotations.NotNull;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;

/**
 * SCR-PKJ: writes the Zerg army rally points and worker mineral flags into the save's extension block.
 * <p>
 * A save without a PKJR header leaves the block untouched, so a native/vanilla extension block is still skipped.
 */
public final class ExtensionBlockSection implements SaveSection {
    private static final int MAGIC = 0x504B4A52; // "PKJR"
    private static final int VERSION = 1;

    /**
     * Creates an {@link ExtensionBlockSection} instance.
     */
    public ExtensionBlockSection() {
    }

    /**
     * Writes the part from the saved game.
     *
     * @param context the saved game
     * @param output  the file output
     */
    @Override
    public void write(@NotNull SaveGameContext context, @NotNull SaveFileWriter output) {
        List<PkjRally.ArmyEntry> army = PkjRally.snapshotArmy(context.getGame());
        List<PkjRally.WorkerEntry> workers = PkjRally.snapshotWorkers(context.getGame());

        if (army.isEmpty() && workers.isEmpty()) {
            output.writeDword(0);

            return;
        }

        int size = Integer.BYTES * (3 + army.size() * 5 + 1 + workers.size() * 2);
        ByteBuffer payload = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN);

        payload.putInt(MAGIC);
        payload.putInt(VERSION);
        payload.putInt(army.size());

        for (PkjRally.ArmyEntry entry : army) {
            payload.putInt(entry.getUnitIndex());
            payload.putInt(entry.getProducerType());
            payload.putInt(entry.getTargetIndex());
            payload.putInt(entry.getPositionX());
            payload.putInt(entry.getPositionY());
        }

        payload.putInt(workers.size());

        for (PkjRally.WorkerEntry entry : workers) {
            payload.putInt(entry.getUnitIndex());
            payload.putInt(entry.getProducerType());
        }

        output.writeDword(size);
        output.writeBytes(payload.array());
    }

    /**
     * Reads the part into the restored game.
     *
     * @param context the restored game
     * @param input   the file input
     */
    @Override
    public void read(@NotNull SaveGameContext context, @NotNull SaveFileReader input) {
        int size = input.readDword();

        if (size <= 0) {
            return;
        }

        byte[] data = input.readSection(size);

        if (data.length < Integer.BYTES * 3) {
            return;
        }

        try {
            ByteBuffer payload = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);

            if (payload.getInt() != MAGIC || payload.getInt() != VERSION) {
                return;
            }

            int armyCount = payload.getInt();

            PkjRally.clear(context.getGame());

            for (int index = 0; index < armyCount; index++) {
                PkjRally.restoreArmy(context.getGame(),
                                     payload.getInt(),
                                     payload.getInt(),
                                     payload.getInt(),
                                     payload.getInt(),
                                     payload.getInt());
            }

            int workerCount = payload.getInt();

            for (int index = 0; index < workerCount; index++) {
                PkjRally.restoreWorker(context.getGame(), payload.getInt(), payload.getInt());
            }
        } catch (RuntimeException ignored) {
            // A malformed or native extension block is skipped like the original empty reader did.
        }
    }
}
