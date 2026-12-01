package io.moscait.bpc.canvas;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;

import io.moscait.bpc.canvas.AcModel.AcNewConfig;
import io.moscait.bpc.canvas.AcModel.CreateConfig;
import io.moscait.bpc.canvas.AcModel.CreateService;

/** Port of the zssh case in the web console's access-wizard.logic spec. */
class WizardLogicTest {

    private static Supplier<String> ids() {
        AtomicInteger n = new AtomicInteger();
        return () -> "new-" + n.incrementAndGet();
    }

    private static List<AcNewConfig> configs(WizardLogic.Plan p) {
        return p.ops().stream().filter(o -> o instanceof CreateConfig).map(o -> ((CreateConfig) o).config()).toList();
    }

    @Test
    void zsshBindsWithEdgeIdentityAndSkipsIntercept() {
        WizardLogic.Input w = WizardLogic.blank("zssh", "build-box");
        w.newUserName = "jdoe-laptop";
        w.interceptHost = "";
        AcModel m = new AcModel();
        assertTrue(WizardLogic.validate(m, w).isEmpty(), () -> WizardLogic.validate(m, w).toString());

        WizardLogic.Plan p = WizardLogic.plan(m, w, ids());
        List<AcNewConfig> cfgs = configs(p);
        assertEquals(1, cfgs.size());
        AcNewConfig host = cfgs.getFirst();
        assertEquals("host.v1", host.type);
        assertEquals(Map.of("bindUsingEdgeIdentity", true), host.data.get("listenOptions"));
        assertEquals(22, host.data.get("port"));

        CreateService svc = (CreateService) p.ops().stream().filter(o -> o instanceof CreateService).findFirst().orElseThrow();
        assertEquals("build-box-zssh", svc.service().name);
        assertEquals(List.of(host.id), svc.service().configs);

        String next = String.join("\n", p.next());
        assertTrue(next.contains("zssh -c jdoe-laptop.json -s build-box-zssh"), next);
        assertTrue(next.contains("@build-box"), next);
        assertFalse(p.summary().contains("build-box.ziti"), p.summary());
    }

    @Test
    void sshStillCreatesInterceptWithoutListenOptions() {
        WizardLogic.Input w = WizardLogic.blank("ssh", "build-box");
        w.newUserName = "jdoe-laptop";
        List<AcNewConfig> cfgs = configs(WizardLogic.plan(new AcModel(), w, ids()));
        assertEquals(List.of("intercept.v1", "host.v1"), cfgs.stream().map(c -> c.type).toList());
        assertFalse(cfgs.get(1).data.containsKey("listenOptions"));
    }
}
