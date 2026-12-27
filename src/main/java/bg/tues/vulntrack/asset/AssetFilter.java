package bg.tues.vulntrack.asset;

/** Which assets to list. A missing value does not limit the list. */
public record AssetFilter(AssetType type, Integer criticality) {
}
