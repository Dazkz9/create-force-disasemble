package com.example.disassembletrain;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

@Mod(DisassembleTrainMod.MOD_ID)
public class DisassembleTrainMod {
    public static final String MOD_ID = "disassembletrain";

    public DisassembleTrainMod(IEventBus modBus) {
        NeoForge.EVENT_BUS.addListener(DisassembleTrainMod::onRegisterCommands);
    }

    private static void onRegisterCommands(RegisterCommandsEvent event) {
        DisassembleTrainCommand.register(event.getDispatcher());
    }
}
