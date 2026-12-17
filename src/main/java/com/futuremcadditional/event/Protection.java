package com.futuremcadditional.event;

import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.common.eventhandler.Event;

/**
 * Приват-зони (серверні моди захисту) зазвичай або скасовують PlayerInteractEvent.RightClickBlock — тоді наші
 * обробники його взагалі не отримують, — або лише забороняють використання блока чи предмета (DENY).
 * Наші обробники мають пріоритет LOW, тож ідуть після звичайних обробників захисту, і поважають обидва DENY.
 */
public final class Protection {

    public static boolean denied(PlayerInteractEvent.RightClickBlock event) {
        return event.getUseItem() == Event.Result.DENY || event.getUseBlock() == Event.Result.DENY;
    }

    private Protection() {}
}
