package bg.tues.vulntrack.finding;

/** The values of the setting risk.strategy. Each finding remembers which one calculated its risk. */
public enum RiskStrategyType {
    CVSS_ONLY,
    ASSET_WEIGHTED,
    EXPOSURE_AWARE
}
