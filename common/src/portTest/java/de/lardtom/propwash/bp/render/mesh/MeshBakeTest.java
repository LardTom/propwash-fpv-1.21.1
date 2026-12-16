package de.lardtom.propwash.bp.render.mesh;

import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MeshBakeTest {
    private static final float EPS = 1.0E-5F;

    @Test
    void bakesEveryModelOfAllSources() {
        MeshModels models = new MeshModels(new MeshFiles());
        List<String> problems = new ArrayList<>();
        Map<String, int[]> stats = new TreeMap<>();
        for (String ns : MeshFiles.NAMESPACES) {
            List<String> ids = MeshFiles.ids(ns);
            assertFalse(ids.isEmpty(), "keine Modelle für " + ns);
            int[] count = stats.computeIfAbsent(ns, k -> new int[5]);
            for (String id : ids) {
                MeshModel model;
                try {
                    model = models.model(id);
                } catch (MeshException e) {
                    problems.add(e.getMessage());
                    continue;
                }
                List<MeshQuad> quads = MeshBaker.bake(model, new Matrix4f(), problems::add);
                count[0]++;
                count[1] += quads.size();
                int free = 0;
                for (MeshElement element : model.elements()) {
                    if (element.rotation() != null && !vanilla(element.rotation())) {
                        free++;
                    }
                    if (element.lightEmission() > 0) {
                        count[4]++;
                    }
                }
                if (free > 0) {
                    count[2]++;
                    count[3] += free;
                }
                for (MeshQuad quad : quads) {
                    for (float value : quad.positions()) {
                        if (!Float.isFinite(value)) {
                            problems.add(id + ": Position nicht endlich");
                        }
                    }
                    if (!quad.texture().missing() && !MeshFiles.textureExists(quad.texture().sprite())) {
                        problems.add(id + ": Textur " + quad.texture().sprite() + " fehlt");
                    }
                }
                if (!model.generated() && quads.isEmpty() && !model.elements().isEmpty()) {
                    problems.add(id + ": keine Flächen");
                }
            }
        }
        stats.forEach((ns, c) -> System.out.printf("Mesh %s: %d Modelle, %d Flächen, frei gedreht %d Modelle/%d Elemente, leuchtend %d Elemente%n",
                ns, c[0], c[1], c[2], c[3], c[4]));
        assertTrue(problems.isEmpty(), String.join("\n", problems.subList(0, Math.min(40, problems.size()))));
        assertEquals(0, stats.get("mobdefense")[2], "Dispenser hat keine freien Drehungen (Plan 1.4)");
    }

    private static boolean vanilla(MeshRotation rotation) {
        Matrix4f m = new Matrix4f(rotation.transform());
        int turned = 0;
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(m.get(axis, axis) - 1.0F) > EPS) {
                turned++;
            }
        }
        if (turned == 0) {
            return true;
        }
        if (turned != 2) {
            return false;
        }
        float cos = 0.0F;
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(m.get(axis, axis) - 1.0F) > EPS) {
                cos = m.get(axis, axis);
            }
        }
        float angle = (float) Math.toDegrees(Math.acos(Math.max(-1.0F, Math.min(1.0F, cos))));
        return Math.abs(angle - 22.5F) < 1.0E-3F || Math.abs(angle - 45.0F) < 1.0E-3F;
    }

    @Test
    void readsTranslucentTextureObjectsOfJmpProps() {
        MeshModels models = new MeshModels(new MeshFiles());
        int translucent = 0;
        for (String id : MeshFiles.ids("justmoreparts")) {
            for (MeshQuad quad : MeshBaker.bake(models.model(id))) {
                if (quad.texture().forceTranslucent()) {
                    translucent++;
                }
            }
        }
        assertTrue(translucent > 0, "JMP-Props mit force_translucent erwartet");
    }

    @Test
    void gimbalHeadIsOneElementWithPivot() {
        MeshModels models = new MeshModels(new MeshFiles());
        int heads = 0;
        for (String id : MeshFiles.ids("camdrones")) {
            MeshModel model = models.model(id);
            long named = model.elements().stream().filter(e -> MeshModel.GIMBAL_HEAD.equals(e.name())).count();
            if (named > 0) {
                assertEquals(1, named, id);
                MeshElement head = model.head();
                assertNotNull(head, id);
                assertNotNull(head.rotation(), id + ": gimbal_head ohne rotation.origin");
                heads++;
                assertTrue(MeshBaker.bake(model).stream().anyMatch(q -> MeshModel.GIMBAL_HEAD.equals(q.element())), id);
            }
        }
        assertEquals(2, heads, "gimbal_cine und gimbal_cine_paint (Kompakt und Tour sind nicht im Backport)");
    }
}
