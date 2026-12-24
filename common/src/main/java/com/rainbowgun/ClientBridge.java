package com.rainbowgun;

import com.rainbowgun.net.FinaleImpactPayload;
import com.rainbowgun.net.FinalePayload;
import com.rainbowgun.net.FxPayload;
import com.rainbowgun.net.GunAnimPayload;
import com.rainbowgun.net.MiniFinalePayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.function.Consumer;

/**
 * Hooks the client fills in at startup, so common code (packets, the item) never touches
 * client classes directly. On a dedicated server they stay no-ops.
 */
public final class ClientBridge {
    /** The local player fired: {@link GunAnimPayload#fireParam(int, int) chamber and colour}. */
    public static Consumer<Integer> onLocalShot = p -> {};
    public static Consumer<GunAnimPayload> onGunAnim = p -> {};
    public static Consumer<FxPayload> onFx = p -> {};
    public static Consumer<FinalePayload> onFinale = p -> {};
    public static Consumer<FinaleImpactPayload> onFinaleImpact = p -> {};
    public static Consumer<MiniFinalePayload> onMiniFinale = p -> {};

    /** Set by the loader: sends a packet from this client to the server. */
    public static Consumer<CustomPacketPayload> sendToServer = p -> {};

    private ClientBridge() {}
}
