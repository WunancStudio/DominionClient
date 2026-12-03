package top.wunanc.dominionclient.client.network;

import top.wunanc.dominionclient.client.border.BorderData;
import top.wunanc.dominionclient.client.border.CrossingGridData;

import java.util.List;

/**
 * Decoded server-to-client messages.
 */
public sealed interface ServerMessage {

    record Welcome(byte status, String serverVersion, int capabilities) implements ServerMessage {
    }

    record Show(BorderData border) implements ServerMessage {
    }

    record Hide(long borderId) implements ServerMessage {
    }

    record Sync(List<BorderData> borders) implements ServerMessage {
        public Sync {
            borders = List.copyOf(borders);
        }
    }

    record CrossingGrid(CrossingGridData grid) implements ServerMessage {
    }
}
