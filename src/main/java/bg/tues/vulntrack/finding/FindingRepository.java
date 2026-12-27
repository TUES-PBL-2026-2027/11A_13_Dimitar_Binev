package bg.tues.vulntrack.finding;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FindingRepository extends JpaRepository<Finding, Long> {

    /** One query for everything the list shows. The severity comes from the view finding_severity. */
    @Query("""
            SELECT new bg.tues.vulntrack.finding.FindingResponse(
                f.id, a.id, a.name, v.id, v.cveId, v.title, s.baseScore, s.severity, f.status, f.riskScore,
                f.riskStrategy)
            FROM Finding f
            JOIN f.asset a
            JOIN f.vulnerability v
            JOIN FindingSeverity s ON s.findingId = f.id
            WHERE (:#{#filter.severity} IS NULL OR s.severity = :#{#filter.severity})
              AND (:#{#filter.status} IS NULL OR f.status = :#{#filter.status})""")
    Page<FindingResponse> search(FindingFilter filter, Pageable page);

    boolean existsByAssetIdAndVulnerabilityId(Long assetId, Long vulnerabilityId);
}
