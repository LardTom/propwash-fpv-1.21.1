package de.lardtom.propwash.video.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.bp.render.pass.FpvPasses;
import de.lardtom.propwash.bp.render.pass.HeadlightFeed;
import de.lardtom.propwash.bp.render.pass.VideoFeed;
import de.lardtom.propwash.core.client.ClientBus;
import de.lardtom.propwash.network.client.ClientNet;
import de.lardtom.propwash.registry.client.ClientRegistrar;
import de.lardtom.propwash.registry.client.HudVisibility;
import de.lardtom.propwash.ui.client.config.ConfigTabs;
import de.lardtom.propwash.video.EffectParams;
import de.lardtom.propwash.video.ImageArea;
import de.lardtom.propwash.video.net.ChannelListS2C;
import de.lardtom.propwash.video.net.SpectateS2C;

public final class VideoClient {
    private VideoClient() {
    }

    public static void init() {
        VideoSettings.CONFIG.load();
        SpectateConfig.CONFIG.load();
        SpectateKeys.bootstrap();
        VtxKeys.bootstrap();
        ClientNet.handle(ChannelListS2C.TYPE, (payload, context) -> SpectateSession.INSTANCE.onChannelList(payload));
        ClientNet.handle(SpectateS2C.TYPE, (payload, context) -> SpectateSession.INSTANCE.onResult(context.minecraft(), payload));
        ClientRegistrar.hudLayer(Constants.id("video_feed"), VideoOverlay::extract, HudVisibility.ALWAYS);
        ClientRegistrar.hudLayer(SpectateHud.ID, SpectateHud::extract);
        ClientRegistrar.hudLayer(Constants.id("video_link"), VideoOverlay::extractCard, HudVisibility.ALWAYS);
        ClientBus.FRAME_START.register(GpuInfo::logOnce);
        ClientBus.FRAME_START.register(SpectateSession.INSTANCE::onFrame);
        ClientBus.FRAME_START.register(VideoState.INSTANCE::onFrame);
        ClientBus.FRAME_START.register(Headlight.INSTANCE::onFrame);
        ClientBus.TICK_END.register(SpectateSession.INSTANCE::onClientTick);
        ClientBus.TICK_END.register(VideoState.INSTANCE::onTick);
        ClientBus.TICK_END.register(ControlLinkScan.INSTANCE::onTick);
        ClientBus.TICK_END.register(VtxRuntime.INSTANCE::onTick);
        ClientBus.DISCONNECT.register(minecraft -> {
            SpectateSession.INSTANCE.onDisconnect(minecraft);
            VideoState.INSTANCE.onDisconnect(minecraft);
            VtxRuntime.INSTANCE.clear();
            VideoPass.INSTANCE.release();
            VideoPass.INSTANCE.retry();
            Headlight.INSTANCE.reset();
            HeadlightPass.INSTANCE.release();
            HeadlightPass.INSTANCE.retry();
        });
        ConfigTabs.register(VideoConfigTab::new);
        ConfigTabs.register(ChannelTab::new);
        PilotFeedClient.init();
        FpvPasses.install(new StateFeed(), new LightFeed());
    }

    private static final class StateFeed implements VideoFeed {
        @Override
        public boolean active() {
            return VideoState.INSTANCE.active();
        }

        @Override
        public long activeSinceNanos() {
            return VideoState.INSTANCE.activeSinceNanos();
        }

        @Override
        public EffectParams params() {
            return VideoState.INSTANCE.params();
        }

        @Override
        public ImageArea area(int width, int height) {
            return FpvImage.area(width, height);
        }
    }

    private static final class LightFeed implements HeadlightFeed {
        @Override
        public boolean active() {
            return Headlight.INSTANCE.active();
        }

        @Override
        public float red() {
            return Headlight.INSTANCE.red();
        }

        @Override
        public float green() {
            return Headlight.INSTANCE.green();
        }

        @Override
        public float blue() {
            return Headlight.INSTANCE.blue();
        }

        @Override
        public float gain() {
            return Headlight.INSTANCE.gain();
        }
    }
}
