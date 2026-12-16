package de.lardtom.propwash.bp.render.mesh;

import org.joml.GeometryUtils;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public final class MeshBaker {
    private static final Matrix4fc IDENTITY = new Matrix4f();
    private static final Vector3fc MIDDLE = new Vector3f(0.5F, 0.5F, 0.5F);

    private MeshBaker() {
    }

    public static List<MeshQuad> bake(MeshModel model) {
        return bake(model, IDENTITY, problem -> {
            throw new MeshException(problem);
        });
    }

    public static List<MeshQuad> bake(MeshModel model, Matrix4fc state, Consumer<String> problems) {
        boolean turned = !MeshRotation.identity(state);
        List<MeshQuad> quads = new ArrayList<>();
        for (MeshElement element : model.elements()) {
            Vector3fc from = element.from();
            Vector3fc to = element.to();
            boolean drawX = true;
            boolean drawY = true;
            boolean drawZ = true;
            if (from.x() == to.x()) {
                drawY = false;
                drawZ = false;
            }
            if (from.y() == to.y()) {
                drawX = false;
                drawZ = false;
            }
            if (from.z() == to.z()) {
                drawX = false;
                drawY = false;
            }
            if (!drawX && !drawY && !drawZ) {
                continue;
            }
            for (Map.Entry<MeshDir, MeshFace> entry : element.faces().entrySet()) {
                MeshDir dir = entry.getKey();
                boolean draw = switch (dir.axis()) {
                    case 0 -> drawX;
                    case 1 -> drawY;
                    default -> drawZ;
                };
                if (!draw) {
                    continue;
                }
                MeshFace face = entry.getValue();
                MeshTexture texture = model.texture(face.texture());
                if (texture == null) {
                    problems.accept("Modell " + model.id() + ": Textur " + face.texture() + " nicht aufgelöst (Element " + element.name() + ")");
                    texture = new MeshTexture(MeshTexture.MISSING, false);
                }
                quads.add(quad(element, dir, face, texture, state, turned));
            }
        }
        return Collections.unmodifiableList(quads);
    }

    static float[] defaultUv(Vector3fc from, Vector3fc to, MeshDir facing) {
        return switch (facing) {
            case DOWN -> new float[]{from.x(), 16.0F - to.z(), to.x(), 16.0F - from.z()};
            case UP -> new float[]{from.x(), from.z(), to.x(), to.z()};
            case NORTH -> new float[]{16.0F - to.x(), 16.0F - to.y(), 16.0F - from.x(), 16.0F - from.y()};
            case SOUTH -> new float[]{from.x(), 16.0F - to.y(), to.x(), 16.0F - from.y()};
            case WEST -> new float[]{from.z(), 16.0F - to.y(), to.z(), 16.0F - from.y()};
            case EAST -> new float[]{16.0F - to.z(), 16.0F - to.y(), 16.0F - from.z(), 16.0F - from.y()};
        };
    }

    private static MeshQuad quad(MeshElement element, MeshDir dir, MeshFace face, MeshTexture texture, Matrix4fc state, boolean turned) {
        Vector3fc from = element.from();
        Vector3fc to = element.to();
        float[] bounds = {from.x(), from.y(), from.z(), to.x(), to.y(), to.z()};
        MeshFace resolved = face.uv() != null ? face : new MeshFace(face.cull(), face.tintIndex(), face.texture(), defaultUv(from, to, dir), face.rotation());
        Vector3f[] vertices = new Vector3f[4];
        float[] uvs = new float[8];
        for (int i = 0; i < 4; i++) {
            Vector3f vertex = new Vector3f(bounds[dir.corner(i, 0)], bounds[dir.corner(i, 1)], bounds[dir.corner(i, 2)]).div(16.0F);
            MeshRotation rotation = element.rotation();
            if (rotation != null) {
                turn(vertex, rotation.origin(), rotation.transform());
            }
            if (turned) {
                turn(vertex, MIDDLE, state);
            }
            vertices[i] = vertex;
            uvs[i * 2] = resolved.u(i);
            uvs[i * 2 + 1] = resolved.v(i);
        }
        Vector3f normal = new Vector3f();
        GeometryUtils.normal(vertices[0], vertices[1], vertices[2], normal);
        MeshDir facing = MeshDir.closest(normal);
        if (element.rotation() == null && facing != null) {
            rewind(vertices, uvs, facing);
        }
        float[] positions = new float[12];
        for (int i = 0; i < 4; i++) {
            positions[i * 3] = vertices[i].x;
            positions[i * 3 + 1] = vertices[i].y;
            positions[i * 3 + 2] = vertices[i].z;
        }
        MeshDir cull = face.cull() == null ? null : turned ? face.cull().rotate(state) : face.cull();
        return new MeshQuad(positions, uvs, texture, face.tintIndex(), element.lightEmission(), facing == null ? MeshDir.UP : facing, cull,
                element.name(), element.shade());
    }

    private static void turn(Vector3f vertex, Vector3fc origin, Matrix4fc transform) {
        vertex.sub(origin);
        transform.transformPosition(vertex);
        vertex.add(origin);
    }

    private static void rewind(Vector3f[] vertices, float[] uvs, MeshDir facing) {
        float[] bounds = {999.0F, 999.0F, 999.0F, -999.0F, -999.0F, -999.0F};
        for (Vector3f v : vertices) {
            bounds[0] = Math.min(bounds[0], v.x);
            bounds[1] = Math.min(bounds[1], v.y);
            bounds[2] = Math.min(bounds[2], v.z);
            bounds[3] = Math.max(bounds[3], v.x);
            bounds[4] = Math.max(bounds[4], v.y);
            bounds[5] = Math.max(bounds[5], v.z);
        }
        for (int vertex = 0; vertex < 4; vertex++) {
            float x = bounds[facing.corner(vertex, 0)];
            float y = bounds[facing.corner(vertex, 1)];
            float z = bounds[facing.corner(vertex, 2)];
            int swap = -1;
            for (int i = vertex; i < 4; i++) {
                if (vertices[i].x == x && vertices[i].y == y && vertices[i].z == z) {
                    swap = i;
                    break;
                }
            }
            if (swap == -1) {
                throw new MeshException("Ecke nicht gefunden");
            }
            if (swap != vertex) {
                Vector3f tmp = vertices[swap];
                vertices[swap] = vertices[vertex];
                vertices[vertex] = tmp;
                float u = uvs[swap * 2];
                float v = uvs[swap * 2 + 1];
                uvs[swap * 2] = uvs[vertex * 2];
                uvs[swap * 2 + 1] = uvs[vertex * 2 + 1];
                uvs[vertex * 2] = u;
                uvs[vertex * 2 + 1] = v;
            }
        }
    }
}
