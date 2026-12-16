package rs.teslaris.researchinfrastructure.model;

public enum ResearchInfrastructureRelationType {
    PART_OF,
    USED_TO_PROVIDE,
    PROVIDES_ACCESS_TO,
    REPLACES,
    RELATED_TO;

    public boolean allows(ResearchInfrastructureKind source, ResearchInfrastructureKind target) {
        return switch (this) {
            case USED_TO_PROVIDE -> source != ResearchInfrastructureKind.SERVICE &&
                target == ResearchInfrastructureKind.SERVICE;
            case PROVIDES_ACCESS_TO -> source == ResearchInfrastructureKind.SERVICE;
            case PART_OF, REPLACES, RELATED_TO -> true;
        };
    }
}
