package net.oktawia.spatialtoolscmp.compat.gtceu.gto;

import com.gregtechceu.gtceu.api.block.PipeBlock;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.client.model.data.ModelData;

import net.oktawia.spatialtoolscmp.client.renderer.BlockRenderExtensions;
import net.oktawia.spatialtoolscmp.compat.gtceu.GTCEuClientBridge;
import net.oktawia.spatialtoolscmp.logic.ClientReplacerExtensions;

public final class GTCEuClientBridgeImpl implements GTCEuClientBridge {

    @Override
    public void registerClient() {
        BlockRenderExtensions.register(new GTCEuBlockRenderExtension());
        ClientReplacerExtensions.register(new GTCEuClientReplacerExtension());
    }

    @Override
    public boolean isPipe(BlockState state) {
        return state.getBlock() instanceof PipeBlock<?, ?, ?>;
    }

    // GTO's pipes are drawn by PipeBlockRenderer from the PipeBlockEntity's connection mask, not from
    // model data, so there are no pipe model properties to fill in or read back.
    @Override
    public ModelData pipeModelData(int connectionMask, int blockedMask) {
        return ModelData.EMPTY;
    }

    @Override
    public int connectionMask(ModelData modelData) {
        return 0;
    }
}
