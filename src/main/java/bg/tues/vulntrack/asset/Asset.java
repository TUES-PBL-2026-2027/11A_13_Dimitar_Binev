package bg.tues.vulntrack.asset;

import bg.tues.vulntrack.common.BaseEntity;
import bg.tues.vulntrack.user.AppUser;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.net.InetAddress;

/** Something that can have vulnerabilities: a server, a web application, a container and so on. */
@Entity
public class Asset extends BaseEntity {

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 20)
    private AssetType type;

    private InetAddress ipAddress;

    @Column(length = 253)
    private String hostname;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private AppUser owner;

    @Column(nullable = false)
    private int criticality;

    @Column(nullable = false)
    private boolean internetFacing;

    /** For Hibernate only. */
    protected Asset() {
    }

    public Asset(
            String name, AssetType type, InetAddress ipAddress, String hostname, AppUser owner, int criticality,
            boolean internetFacing) {
        update(name, type, ipAddress, hostname, owner, criticality, internetFacing);
    }

    public final void update(
            String name, AssetType type, InetAddress ipAddress, String hostname, AppUser owner, int criticality,
            boolean internetFacing) {
        this.name = name;
        this.type = type;
        this.ipAddress = ipAddress;
        this.hostname = hostname;
        this.owner = owner;
        this.criticality = criticality;
        this.internetFacing = internetFacing;
    }

    public String getName() {
        return name;
    }

    public AssetType getType() {
        return type;
    }

    public InetAddress getIpAddress() {
        return ipAddress;
    }

    public String getHostname() {
        return hostname;
    }

    public AppUser getOwner() {
        return owner;
    }

    public int getCriticality() {
        return criticality;
    }

    public boolean isInternetFacing() {
        return internetFacing;
    }
}
