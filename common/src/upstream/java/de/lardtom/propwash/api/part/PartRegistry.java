package de.lardtom.propwash.api.part;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public interface PartRegistry {
    <D extends PartDefinition> D register(D definition);

    CellChemistry registerChemistry(CellChemistry chemistry);

    int loadBundled(String modId);

    Optional<PartDefinition> get(ResourceLocation id);

    <D extends PartDefinition> Optional<D> get(Class<D> type, ResourceLocation id);

    List<PartDefinition> all();

    List<PartDefinition> all(PartKind kind);

    Optional<CellChemistry> chemistry(ResourceLocation id);

    List<CellChemistry> chemistries();

    boolean isBuiltin(ResourceLocation id);

    boolean isFrozen();

    String fingerprint();

    default JsonObject toJson(PartDefinition definition) {
        throw new UnsupportedOperationException("toJson");
    }

    default JsonObject toJson(CellChemistry chemistry) {
        throw new UnsupportedOperationException("toJson");
    }

    default PartDefinition fromJson(PartKind kind, ResourceLocation id, JsonObject json) {
        throw new UnsupportedOperationException("fromJson");
    }

    default CellChemistry chemistryFromJson(ResourceLocation id, JsonObject json) {
        throw new UnsupportedOperationException("chemistryFromJson");
    }
}
