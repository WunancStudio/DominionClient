package top.wunanc.dominionclient;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Common mod constants.
 *
 * <p>This mod is client-only. The Fabric metadata declares {@code "environment": "client"} and the
 * only entrypoint is a {@code ClientModInitializer}, so none of the rendering or networking code is
 * ever loaded on a dedicated server.</p>
 */
public final class DominionClient {

    public static final String MOD_ID = "dominionclient";

    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private DominionClient() {
    }
}
