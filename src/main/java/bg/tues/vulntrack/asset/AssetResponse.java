package bg.tues.vulntrack.asset;

public record AssetResponse(
        Long id, String name, AssetType type, String ipAddress, String hostname, Long ownerId, String ownerName,
        int criticality, boolean internetFacing) {

    static AssetResponse from(Asset asset) {
        return new AssetResponse(
                asset.getId(), asset.getName(), asset.getType(),
                asset.getIpAddress() == null ? null : asset.getIpAddress().getHostAddress(), asset.getHostname(),
                asset.getOwner().getId(), asset.getOwner().getFullName(),
                asset.getCriticality(), asset.isInternetFacing());
    }
}
