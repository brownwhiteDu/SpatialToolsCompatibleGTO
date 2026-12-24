package net.oktawia.spatialtoolscmp.compat.gtceu.gto;

import java.lang.reflect.Field;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import com.gregtechceu.gtceu.api.blockentity.ISync;
import com.gregtechceu.gtceu.api.machine.multiblock.MultiblockControllerMachine;
import com.gregtechceu.gtceu.api.pattern.MultiblockState;
import com.gregtechceu.gtceu.api.pattern.MultiblockWorldData;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

import net.oktawia.spatialtoolscmp.SpatialToolsCMP;

/**
 * Small helpers for the parts of GregTech Odyssey's GregTech fork that differ from GTCEu 7.x.
 * GTO keeps the 7.x machine model (MetaMachine held by a MetaMachineBlockEntity) but replaced LDLib
 * sync with datasynclib and reworked multiblock bookkeeping.
 */
final class GtoApi {

    private static Field chunkPosMappingField;
    private static Field isFlippedField;

    private GtoApi() {
    }

    /** Replacement for LDLib's {@code getSyncStorage().markAllDirty()}: resend every synced field. */
    static void syncAll(ISync sync) {
        try {
            sync.syncAllToClient();
        } catch (Throwable ignored) {
        }
    }

    /** Every multiblock state that covers one of {@code positions}, looked up per chunk. */
    static Set<MultiblockState> statesCovering(MultiblockWorldData data, Collection<BlockPos> positions) {
        Set<MultiblockState> out = Collections.newSetFromMap(new IdentityHashMap<>());

        for (BlockPos pos : positions) {
            MultiblockState[] states = data.getControllersInChunk(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4));

            if (states == null) {
                continue;
            }

            long key = pos.asLong();

            for (MultiblockState state : states) {
                if (state != null && state.inStructure(key)) {
                    out.add(state);
                }
            }
        }

        return out;
    }

    /** Every multiblock state GTO currently tracks in this level. */
    @SuppressWarnings("unchecked")
    static Set<MultiblockState> allStates(MultiblockWorldData data) {
        Set<MultiblockState> out = Collections.newSetFromMap(new IdentityHashMap<>());

        try {
            if (chunkPosMappingField == null) {
                chunkPosMappingField = MultiblockWorldData.class.getDeclaredField("chunkPosMapping");
                chunkPosMappingField.setAccessible(true);
            }

            Object raw = chunkPosMappingField.get(data);

            synchronized (raw) {
                for (Object set : ((Map<Long, Object>) raw).values()) {
                    if (set instanceof Collection<?> states) {
                        for (Object state : states) {
                            if (state instanceof MultiblockState ms) {
                                out.add(ms);
                            }
                        }
                    }
                }
            }
        } catch (Throwable throwable) {
            SpatialToolsCMP.getLOGGER().debug("[gt] could not read GTO multiblock mapping", throwable);
        }

        return out;
    }

    /** GTO has no public setter for the flipped flag. */
    static void setFlipped(MultiblockControllerMachine controller, boolean flipped) {
        try {
            if (isFlippedField == null) {
                isFlippedField = MultiblockControllerMachine.class.getDeclaredField("isFlipped");
                isFlippedField.setAccessible(true);
            }

            isFlippedField.setBoolean(controller, flipped);
        } catch (Throwable ignored) {
        }
    }
}
