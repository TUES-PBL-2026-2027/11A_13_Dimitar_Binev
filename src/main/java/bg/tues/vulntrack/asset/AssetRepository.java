package bg.tues.vulntrack.asset;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AssetRepository extends JpaRepository<Asset, Long> {

    /** The owners come in the same query, not in one more query for each asset. */
    @EntityGraph(attributePaths = "owner")
    @Query("""
            SELECT a FROM Asset a
            WHERE (:#{#filter.type} IS NULL OR a.type = :#{#filter.type})
              AND (:#{#filter.criticality} IS NULL OR a.criticality = :#{#filter.criticality})""")
    Page<Asset> search(AssetFilter filter, Pageable page);

    boolean existsByName(String name);
}
