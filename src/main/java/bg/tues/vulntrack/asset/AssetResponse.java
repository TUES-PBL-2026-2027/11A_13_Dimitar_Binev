package bg.tues.vulntrack.asset;

import java.time.Instant;

public record AssetResponse(
        Long id, String name, AssetType type, String ipAddress, String hostname, Long ownerId, String ownerName,
        int criticality, boolean internetFacing, Instant updatedAt) {

    static AssetResponse from(Asset asset) {
        return new AssetResponse(
                asset.getId(), asset.getName(), asset.getType(),
                asset.getIpAddress() == null ? null : asset.getIpAddress().getHostAddress(), asset.getHostname(),
                asset.getOwner().getId(), asset.getOwner().getFullName(),
                asset.getCriticality(), asset.isInternetFacing(), asset.getUpdatedAt());
    }
}
