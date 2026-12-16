package de.lardtom.propwash.bp.content.client;

import de.lardtom.mobdefense.client.CadenceSync;
import de.lardtom.mobdefense.client.MobDefenseClient;
import de.lardtom.mobdefense.net.NoticePayload;
import de.lardtom.propwash.bando.client.BandoClient;
import de.lardtom.propwash.bp.client.ClientEvents;
import de.lardtom.propwash.bp.content.ComboGoggles;
import de.lardtom.propwash.bp.render.item.ItemDefinitions;
import de.lardtom.propwash.network.client.ClientNet;

public final class BuiltinContentClient {
    private static boolean initialized;

    private BuiltinContentClient() {
    }

    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;
        ItemDefinitions.variant(ComboGoggles::modelVariant);
        BandoClient.init();
        MobDefenseClient.init();
        ClientEvents.TICK_END.register(MobDefenseClient::tick);
        ClientNet.handle(NoticePayload.TYPE, (payload, context) -> MobDefenseClient.notice(payload));
        CadenceSync.install(payload -> ClientNet.canSend(payload.type()) && ClientNet.sendToServer(payload));
    }
}
