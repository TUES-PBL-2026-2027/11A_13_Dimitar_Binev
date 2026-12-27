package bg.tues.vulntrack.asset;

import bg.tues.vulntrack.common.ChangeList;
import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.EntityChanged;
import bg.tues.vulntrack.common.InvalidInputException;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.common.Pages;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.UserRepository;
import java.net.InetAddress;
import java.time.Instant;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AssetService {

    private static final String ENTITY_TYPE = "ASSET";

    private final AssetRepository assetRepository;
    private final UserRepository userRepository;
    private final CurrentUser currentUser;
    private final ApplicationEventPublisher eventPublisher;

    public AssetService(
            AssetRepository assetRepository, UserRepository userRepository, CurrentUser currentUser,
            ApplicationEventPublisher eventPublisher) {
        this.assetRepository = assetRepository;
        this.userRepository = userRepository;
        this.currentUser = currentUser;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public Page<AssetResponse> list(AssetFilter filter, Pageable page) {
        return assetRepository.search(filter, Pages.sorted(page, Sort.by("name"))).map(AssetResponse::from);
    }

    @Transactional(readOnly = true)
    public AssetResponse get(Long id) {
        return AssetResponse.from(find(id));
    }

    @Transactional
    public AssetResponse create(AssetRequest request) {
        requireAddress(request);
        requireFreeName(request.name());
        AppUser owner = findOwner(request.ownerId());
        requireActive(owner);
        Asset asset = assetRepository.save(new Asset(
                request.name(), request.type(), parseIp(request.ipAddress()), request.hostname(), owner,
                request.criticality(), request.internetFacing()));
        publish("CREATE", asset, asset.getName());
        return AssetResponse.from(asset);
    }

    /**
     * Replaces the asset. The request says which version it is based on, so that a change made in the
     * meantime by somebody else is not overwritten unseen.
     */
    @Transactional
    public AssetResponse update(Long id, AssetRequest request) {
        requireAddress(request);
        Asset asset = assetRepository.findByIdForUpdate(id).orElseThrow(AssetService::notFound);
        requireLatestVersion(asset, request.updatedAt());
        if (!asset.getName().equals(request.name())) {
            requireFreeName(request.name());
        }
        AppUser owner = findOwner(request.ownerId());
        // An owner who was deactivated later may stay, so that the asset can still be edited.
        if (!owner.getId().equals(asset.getOwner().getId())) {
            requireActive(owner);
        }

        AssetResponse before = AssetResponse.from(asset);
        asset.update(
                request.name(), request.type(), parseIp(request.ipAddress()), request.hostname(), owner,
                request.criticality(), request.internetFacing());
        assetRepository.flush();
        AssetResponse after = AssetResponse.from(asset);

        ChangeList changes = compare(before, after);
        if (!changes.isEmpty()) {
            publish("UPDATE", asset, before.name() + ": " + changes);
        }
        return after;
    }

    /** The foreign key in the database refuses an asset with findings; this package does not know about them. */
    @Transactional
    public void delete(Long id) {
        Asset asset = find(id);
        assetRepository.delete(asset);
        try {
            assetRepository.flush();
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("Активът има findings и не може да бъде изтрит.");
        }
        publish("DELETE", asset, asset.getName());
    }

    private Asset find(Long id) {
        return assetRepository.findById(id).orElseThrow(AssetService::notFound);
    }

    private static NotFoundException notFound() {
        return new NotFoundException("Активът не съществува.");
    }

    private static void requireLatestVersion(Asset asset, Instant updatedAt) {
        if (updatedAt == null) {
            throw new InvalidInputException("Липсва updatedAt от последното прочитане на актива.");
        }
        if (!updatedAt.equals(asset.getUpdatedAt())) {
            throw new ConflictException("Активът беше променен от друг. Презаредете и опитайте отново.");
        }
    }

    private AppUser findOwner(Long id) {
        return userRepository.findById(id)
                .orElseThrow(() -> new InvalidInputException("Избраният собственик не съществува."));
    }

    private static void requireActive(AppUser owner) {
        if (!owner.isActive()) {
            throw new InvalidInputException("Избраният собственик е деактивиран.");
        }
    }

    private static void requireAddress(AssetRequest request) {
        if (request.ipAddress() == null && request.hostname() == null) {
            throw new InvalidInputException("Въведете поне едно от IP адрес и hostname.");
        }
    }

    private void requireFreeName(String name) {
        if (assetRepository.existsByName(name)) {
            throw new ConflictException("Вече има актив с това име.");
        }
    }

    private static InetAddress parseIp(String text) {
        return text == null ? null : InetAddress.ofLiteral(text);
    }

    private static ChangeList compare(AssetResponse before, AssetResponse after) {
        ChangeList changes = new ChangeList();
        changes.compare("име", before.name(), after.name());
        changes.compare("тип", before.type(), after.type());
        changes.compare("IP адрес", before.ipAddress(), after.ipAddress());
        changes.compare("hostname", before.hostname(), after.hostname());
        // With the id, because two people can have the same name.
        changes.compare("собственик", ownerText(before), ownerText(after));
        changes.compare("критичност", before.criticality(), after.criticality());
        changes.compare("достъпен от интернет", before.internetFacing(), after.internetFacing());
        return changes;
    }

    private static String ownerText(AssetResponse asset) {
        return asset.ownerName() + " (№" + asset.ownerId() + ")";
    }

    private void publish(String action, Asset asset, String details) {
        eventPublisher.publishEvent(
                new EntityChanged(currentUser.id(), action, ENTITY_TYPE, asset.getId(), details));
    }
}
