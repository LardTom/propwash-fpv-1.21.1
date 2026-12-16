package de.lardtom.propwash.bp.render.client;

import de.lardtom.propwash.bp.render.mesh.MeshBaker;
import de.lardtom.propwash.bp.render.mesh.MeshModel;
import de.lardtom.propwash.bp.render.mesh.MeshQuad;
import de.lardtom.propwash.bp.render.mesh.MeshTexture;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4fc;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public class MeshBlockModel implements BakedModel {
    private static final Logger LOG = LoggerFactory.getLogger("propwash/mesh");

    public record Quad(BakedQuad quad, boolean translucent, int emission, @Nullable Direction cull) {
    }

    protected final List<Quad> quads;
    private final Map<Direction, List<BakedQuad>> culled = new EnumMap<>(Direction.class);
    private final List<BakedQuad> unculled = new ArrayList<>();
    private final TextureAtlasSprite particle;
    private final boolean occlusion;
    protected final boolean hasTranslucent;
    protected final boolean hasSolid;

    public MeshBlockModel(MeshModel model, Matrix4fc state, Function<String, TextureAtlasSprite> sprites) {
        List<MeshQuad> baked = MeshBaker.bake(model, state, problem -> LOG.warn("{}", problem));
        List<Quad> list = new ArrayList<>(baked.size());
        boolean translucent = false;
        boolean solid = false;
        for (MeshQuad mesh : baked) {
            TextureAtlasSprite sprite = sprites.apply(mesh.texture().sprite());
            boolean blend = MeshDraw.translucent(mesh);
            translucent |= blend;
            solid |= !blend;
            Direction cull = mesh.cull() == null ? null : Direction.byName(mesh.cull().key());
            Quad quad = new Quad(vanilla(mesh, sprite), blend, mesh.lightEmission(), cull);
            list.add(quad);
            if (cull == null) {
                this.unculled.add(quad.quad);
            } else {
                this.culled.computeIfAbsent(cull, d -> new ArrayList<>()).add(quad.quad);
            }
        }
        this.quads = List.copyOf(list);
        this.hasTranslucent = translucent;
        this.hasSolid = solid;
        MeshTexture particle = model.particle();
        this.particle = sprites.apply(particle == null ? MeshTexture.MISSING : particle.sprite());
        this.occlusion = model.ambientOcclusion();
    }

    public static BakedQuad vanilla(MeshQuad mesh, TextureAtlasSprite sprite) {
        int[] data = new int[32];
        int light = mesh.lightEmission() > 0 ? LightTexture.pack(mesh.lightEmission(), 0) : 0;
        int nx = Math.round(mesh.face().normal().x() * 127.0F) & 0xFF;
        int ny = Math.round(mesh.face().normal().y() * 127.0F) & 0xFF;
        int nz = Math.round(mesh.face().normal().z() * 127.0F) & 0xFF;
        int normal = nx | ny << 8 | nz << 16;
        for (int i = 0; i < 4; i++) {
            int base = i * 8;
            data[base] = Float.floatToRawIntBits(mesh.x(i));
            data[base + 1] = Float.floatToRawIntBits(mesh.y(i));
            data[base + 2] = Float.floatToRawIntBits(mesh.z(i));
            data[base + 3] = -1;
            data[base + 4] = Float.floatToRawIntBits(sprite.getU(mesh.u(i)));
            data[base + 5] = Float.floatToRawIntBits(sprite.getV(mesh.v(i)));
            data[base + 6] = light;
            data[base + 7] = normal;
        }
        return new BakedQuad(data, mesh.tintIndex(), Direction.byName(mesh.face().key()), sprite, mesh.shade());
    }

    public List<Quad> meshQuads() {
        return this.quads;
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, RandomSource random) {
        if (side == null) {
            return this.unculled;
        }
        return this.culled.getOrDefault(side, List.of());
    }

    @Override
    public boolean useAmbientOcclusion() {
        return this.occlusion;
    }

    @Override
    public boolean isGui3d() {
        return true;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        return this.particle;
    }

    @Override
    public ItemTransforms getTransforms() {
        return ItemTransforms.NO_TRANSFORMS;
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
