package com.rhodesterminal.client;

import com.rhodesterminal.network.SyncAccountPayload;
import net.minecraft.client.Minecraft;

public final class ClientPayloadHandler {
    private ClientPayloadHandler() {}

    /** 当前打开的终端界面若实现此接口，会收到同步回调。 */
    public interface Listener {
        void onAccountSync(SyncAccountPayload payload);
    }

    public static void onSync(SyncAccountPayload payload) {
        ClientAccount.apply(payload);
        if (Minecraft.getInstance().screen instanceof Listener l) {
            l.onAccountSync(payload);
        }
    }
}
