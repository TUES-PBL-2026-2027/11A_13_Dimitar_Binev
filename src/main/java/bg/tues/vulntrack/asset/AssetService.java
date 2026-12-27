package bg.tues.vulntrack.asset;

import bg.tues.vulntrack.common.ChangeList;
import bg.tues.vulntrack.common.ConflictException;
import bg.tues.vulntrack.common.CurrentUser;
import bg.tues.vulntrack.common.EntityChanged;
import bg.tues.vulntrack.common.InvalidInputException;
import bg.tues.vulntrack.common.NotFoundException;
import bg.tues.vulntrack.user.AppUser;
import bg.tues.vulntrack.user.UserRepository;
import java.net.InetAddress;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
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
        Pageable byName = PageRequest.of(page.getPageNumber(), page.getPageSize(), Sort.by("name"));
        return assetRepository.search(filter, byName).map(AssetResponse::from);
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
                request.name(), request.type(), parseIp(request.ipAddress()), blankToNull(request.hostname()), owner,
                request.criticality(), request.internetFacing()));
        publish("CREATE", asset, asset.getName());
        return AssetResponse.from(asset);
    }

    @Transactional
    public AssetResponse update(Long id, AssetRequest request) {
        requireAddress(request);
        Asset asset = find(id);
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
                request.name(), request.type(), parseIp(request.ipAddress()), blankToNull(request.hostname()), owner,
                request.criticality(), request.internetFacing());
        AssetResponse after = AssetResponse.from(asset);

        ChangeList changes = compare(before, after);
        if (!changes.isEmpty()) {
            publish("UPDATE", asset, before.name() + ": " + changes);
        }
        return after;
    }

    /** An asset with findings is refused by the foreign key in the database, which gives 409. */
    @Transactional
    public void delete(Long id) {
        Asset asset = find(id);
        assetRepository.delete(asset);
        assetRepository.flush();
        publish("DELETE", asset, asset.getName());
    }

    private Asset find(Long id) {
        return assetRepository.findById(id).orElseThrow(() -> new NotFoundException("Активът не съществува."));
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
        if (blankToNull(request.ipAddress()) == null && blankToNull(request.hostname()) == null) {
            throw new InvalidInputException("Въведете поне едно от IP адрес и hostname.");
        }
    }

    private void requireFreeName(String name) {
        if (assetRepository.existsByName(name)) {
            throw new ConflictException("Вече има актив с това име.");
        }
    }

    private static InetAddress parseIp(String text) {
        return blankToNull(text) == null ? null : InetAddress.ofLiteral(text);
    }

    private static String blankToNull(String text) {
        return text == null || text.isBlank() ? null : text;
    }

    private static ChangeList compare(AssetResponse before, AssetResponse after) {
        ChangeList changes = new ChangeList();
        changes.compare("име", before.name(), after.name());
        changes.compare("тип", before.type(), after.type());
        changes.compare("IP адрес", before.ipAddress(), after.ipAddress());
        changes.compare("hostname", before.hostname(), after.hostname());
        changes.compare("собственик", before.ownerName(), after.ownerName());
        changes.compare("критичност", before.criticality(), after.criticality());
        changes.compare("достъпен от интернет", before.internetFacing(), after.internetFacing());
        return changes;
    }

    private void publish(String action, Asset asset, String details) {
        eventPublisher.publishEvent(
                new EntityChanged(currentUser.id(), action, ENTITY_TYPE, asset.getId(), details));
    }
}
