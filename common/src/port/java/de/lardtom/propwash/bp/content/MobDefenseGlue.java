package de.lardtom.propwash.bp.content;

import de.lardtom.mobdefense.MobDefense;
import de.lardtom.mobdefense.dispenser.CadencePayload;
import de.lardtom.mobdefense.dispenser.DispenserCadences;
import de.lardtom.mobdefense.net.NoticePayload;
import de.lardtom.mobdefense.net.Notices;
import de.lardtom.propwash.core.event.ServerBus;
import de.lardtom.propwash.network.PropwashNet;

final class MobDefenseGlue {
    private MobDefenseGlue() {
    }

    static void init() {
        MobDefense.init();
        ServerBus.STARTED.register(MobDefense::serverStarted);
        ServerBus.TICK_END.register(MobDefense::serverTick);
        PropwashNet.registerS2C(NoticePayload.TYPE, NoticePayload.CODEC);
        PropwashNet.registerC2S(CadencePayload.TYPE, CadencePayload.CODEC, (payload, context) -> DispenserCadences.accept(context.player(), payload));
        Notices.install(PropwashNet::sendToPlayer);
    }
}
