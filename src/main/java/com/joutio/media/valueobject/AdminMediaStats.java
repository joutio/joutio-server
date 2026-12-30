package com.joutio.media.valueobject;

import java.util.List;
import org.jmolecules.ddd.types.ValueObject;

public record AdminMediaStats(List<BucketStats> buckets, AssetStats assets, long orphanObjectCount, long orphanObjectBytes,
                              long danglingAssetCount, boolean truncated) implements ValueObject {

    public record BucketStats(String origin, long count, long bytes) implements ValueObject {}

    public record AssetStats(long count, long bytes, long owners) implements ValueObject {}
}
