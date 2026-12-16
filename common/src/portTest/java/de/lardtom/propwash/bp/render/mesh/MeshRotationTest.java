package de.lardtom.propwash.bp.render.mesh;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MeshRotationTest {
    private static final float EPS = 1.0E-5F;

    private static MeshModel model(String elements) {
        JsonObject json = JsonParser.parseString("{\"textures\":{\"0\":\"propwash:item/x\"},\"elements\":[" + elements + "]}").getAsJsonObject();
        return new MeshModels(Map.of("t:m", json)::get).model("t:m");
    }

    @Test
    void unrotatedCubeMatchesVanillaCorners() {
        List<MeshQuad> quads = MeshBaker.bake(model("{\"from\":[0,0,0],\"to\":[16,16,16],\"faces\":{\"up\":{\"texture\":\"#0\"},\"north\":{\"uv\":[0,0,8,8],\"texture\":\"#0\",\"rotation\":90}}}"));
        assertEquals(2, quads.size());
        MeshQuad up = quads.stream().filter(q -> q.face() == MeshDir.UP).findFirst().orElseThrow();
        assertEquals(0.0F, up.x(0), EPS);
        assertEquals(1.0F, up.y(0), EPS);
        assertEquals(0.0F, up.z(0), EPS);
        assertEquals(1.0F, up.z(1), EPS);
        assertEquals(0.0F, up.u(0), EPS);
        assertEquals(1.0F, up.v(1), EPS);
        MeshQuad north = quads.stream().filter(q -> q.face() == MeshDir.NORTH).findFirst().orElseThrow();
        assertEquals(0.0F, north.u(0), EPS);
        assertEquals(0.5F, north.v(0), EPS);
        assertEquals(0.5F, north.u(1), EPS);
        assertEquals(0.5F, north.v(1), EPS);
    }

    @Test
    void axisAngleRotatesAroundOrigin() {
        List<MeshQuad> quads = MeshBaker.bake(model("{\"from\":[8,8,0],\"to\":[16,8,16],\"rotation\":{\"angle\":90,\"axis\":\"y\",\"origin\":[8,8,8]},\"faces\":{\"up\":{\"texture\":\"#0\"}}}"));
        MeshQuad quad = quads.get(0);
        float minX = 9;
        float maxX = -9;
        float minZ = 9;
        float maxZ = -9;
        for (int i = 0; i < 4; i++) {
            minX = Math.min(minX, quad.x(i));
            maxX = Math.max(maxX, quad.x(i));
            minZ = Math.min(minZ, quad.z(i));
            maxZ = Math.max(maxZ, quad.z(i));
        }
        assertEquals(0.0F, minX, EPS);
        assertEquals(1.0F, maxX, EPS);
        assertEquals(0.0F, minZ, EPS);
        assertEquals(0.5F, maxZ, EPS);
        assertEquals(MeshDir.UP, quad.face());
    }

    @Test
    void eulerAppliesXThenYThenZ() {
        List<MeshQuad> quads = MeshBaker.bake(model("{\"from\":[8,8,8],\"to\":[16,8,8.0001],\"rotation\":{\"x\":90,\"y\":90,\"z\":0,\"origin\":[8,8,8]},\"faces\":{\"up\":{\"texture\":\"#0\"}}}"));
        MeshQuad quad = quads.get(0);
        float maxY = -9;
        float minZ = 9;
        for (int i = 0; i < 4; i++) {
            maxY = Math.max(maxY, quad.y(i));
            minZ = Math.min(minZ, quad.z(i));
        }
        assertEquals(0.5F, maxY, 1.0E-3F);
        assertEquals(0.0F, minZ, 1.0E-3F);
    }

    @Test
    void rescaleMatchesVanillaForSnappedAngles() {
        List<MeshQuad> quads = MeshBaker.bake(model("{\"from\":[0,8,8],\"to\":[16,8,8],\"rotation\":{\"angle\":45,\"axis\":\"z\",\"origin\":[8,8,8],\"rescale\":true},\"faces\":{\"north\":{\"texture\":\"#0\"}}}"));
        assertEquals(0, quads.size());
        quads = MeshBaker.bake(model("{\"from\":[0,8,0],\"to\":[16,8,16],\"rotation\":{\"angle\":45,\"axis\":\"z\",\"origin\":[8,8,8],\"rescale\":true},\"faces\":{\"up\":{\"texture\":\"#0\"}}}"));
        MeshQuad quad = quads.get(0);
        float minX = 9;
        float maxX = -9;
        for (int i = 0; i < 4; i++) {
            minX = Math.min(minX, quad.x(i));
            maxX = Math.max(maxX, quad.x(i));
        }
        assertEquals(0.0F, minX, 1.0E-4F);
        assertEquals(1.0F, maxX, 1.0E-4F);
    }
}
