package top.wunanc.dominionclient.adapter.dominion;

import cn.lunadeer.dominion.api.dtos.DominionDTO;
import cn.lunadeer.dominion.events.PlayerCrossDominionBorderEvent;
import cn.lunadeer.dominion.events.PlayerMoveOutDominionEvent;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import top.wunanc.dominionclient.adapter.config.AdapterConfig;
import top.wunanc.dominionclient.adapter.network.ClientChannel;

/**
 * Translates Dominion's border-crossing event into SHOW_BORDER / HIDE_BORDER messages.
 *
 * <p>Dominion fires {@link PlayerCrossDominionBorderEvent} for every transition: wilderness to
 * dominion, dominion to wilderness, and dominion to dominion. Using the single crossing event means
 * movement inside one dominion never produces network traffic (the event is not fired), which is
 * exactly the "do not resend the same data" requirement.</p>
 */
public final class DominionEventListener implements Listener {

    private final ClientChannel channel;
    private final AdapterConfig config;

    public DominionEventListener(ClientChannel channel, AdapterConfig config) {
        this.channel = channel;
        this.config = config;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onMoveOut(PlayerMoveOutDominionEvent event) {
        // A null dominion means the dominion was deleted while the player was standing in it.
        // Dominion fires only this event in that case; a normal leave is covered by the crossing
        // event above, so it is intentionally ignored here to avoid hiding a newly entered border.
        if (event.getDominion() == null) {
            channel.hideBorder(event.getPlayer());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCrossBorder(PlayerCrossDominionBorderEvent event) {
        Player player = event.getPlayer();
        DominionDTO from = event.getFrom();
        DominionDTO to = event.getTo();

        if (to == null) {
            // Always clear on leave: this also covers a border opened via /dom info when automatic
            // crossing borders are disabled. The 3x3 grid is drawn on the wall that was left.
            if (config.showOnCrossing() && from != null) {
                channel.sendCrossingGrid(player, from);
            }
            channel.hideBorder(player);
            return;
        }

        if (!config.showOnCrossing()) {
            return;
        }

        // Entered a dominion or moved directly into another one. SHOW_BORDER replaces the client's
        // current border, so no explicit HIDE is needed for a dominion -> dominion transition.
        channel.showBorder(player, to, false);
        channel.sendCrossingGrid(player, to);
    }
}
