package de.lardtom.propwash.apiimpl.client;

import de.lardtom.propwash.Constants;
import de.lardtom.propwash.api.client.OsdLayoutSpec;
import de.lardtom.propwash.api.client.PropwashClientApi;
import de.lardtom.propwash.dev.SelfTest;
import de.lardtom.propwash.dev.SelfTest.StepResult;

public final class ClientApiSelfTests {
    private ClientApiSelfTests() {
    }

    public static void register() {
        SelfTest.step("kern: PropwashClientApi ohne Vorschau (OSD-Layout, Tuning, Eingabe, gehaltene Drohne)", 5, ctx -> {
            if (!PropwashClientApi.isAddonActive(Constants.MOD_ID)) {
                return StepResult.fail("isAddonActive(propwash) ist falsch");
            }
            OsdLayoutSpec layout = PropwashClientApi.osd().current();
            if (!PropwashClientApi.osd().validate(layout) || !PropwashClientApi.osd().apply(layout)) {
                return StepResult.fail("OSD-Layout lässt sich nicht lesen und zurückschreiben");
            }
            if (PropwashClientApi.input().flying() || PropwashClientApi.tune().available()) {
                return StepResult.fail("ohne Sitzung meldet die API Flug oder Tuning");
            }
            if (PropwashClientApi.heldDrone().isPresent()) {
                return StepResult.fail("gehaltene Drohne ohne Drohne in der Hand");
            }
            ctx.log("OSD-Layout " + layout.json().length() + " Zeichen, Version " + layout.version() + ", Eingabe und Tuning ohne Sitzung aus");
            return StepResult.pass();
        });
    }
}
