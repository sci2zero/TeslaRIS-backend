package rs.teslaris.migrator.converter.hydrator;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.migrator.model.hydrator.HydratorCVModel;
import rs.teslaris.migrator.model.hydrator.HydratorProjectModel;
import rs.teslaris.migrator.pipeline.RecordExtractor;
import rs.teslaris.migrator.util.InvalidSourceValueException;
import rs.teslaris.migrator.util.MigrationEntityType;
import rs.teslaris.migrator.util.MigrationLog;

/**
 * Fundings of one SciPROJ project (CW-002-MAP-000001…000014 and CW-002-MAP-000036…000039).
 */
@Component
@RequiredArgsConstructor
public class HydratorFundingExtractor
    implements RecordExtractor<HydratorProjectModel.ProjectDocument, FundingMigrationDTO> {

    // OpenAIRE funding types; any other type is dropped
    private static final Map<String, FundingType> FUNDING_TYPES = Map.of(
        "FundingProgramme", FundingType.FUNDING_PROGRAM,
        "Grant", FundingType.GRANT,
        "Contract", FundingType.CONTRACT,
        "Gift", FundingType.GIFT,
        "Call", FundingType.CALL,
        "Tender", FundingType.TENDER,
        "InternalFunding", FundingType.INTERNAL_FUNDING,
        "Award", FundingType.AWARD);

    private static final Pattern FUNDING_ID_SUFFIX = Pattern.compile("\\d+([A-Z][A-Z0-9]{2})");

    // PT rule: the suffix of the funding id decides the type and overrides the OpenAIRE one
    private static final Map<String, FundingType> FUNDING_TYPES_BY_ID_SUFFIX = Map.ofEntries(
        Map.entry("ANI", FundingType.PROJECT),
        Map.entry("B20", FundingType.PROJECT),
        Map.entry("B30", FundingType.PROJECT),
        Map.entry("COL", FundingType.INSTITUTIONAL_FUNDING),
        Map.entry("DFA", FundingType.GRANT),
        Map.entry("DRI", FundingType.PROJECT),
        Map.entry("EEC", FundingType.EMPLOYMENT),
        Map.entry("FAC", FundingType.GRANT),
        Map.entry("FP1", FundingType.PROJECT),
        Map.entry("FP2", FundingType.PROJECT),
        Map.entry("FP3", FundingType.PROJECT),
        Map.entry("FP4", FundingType.PROJECT),
        Map.entry("FP5", FundingType.PROJECT),
        Map.entry("FP6", FundingType.PROJECT),
        Map.entry("FP7", FundingType.PROJECT),
        Map.entry("H20", FundingType.PROJECT),
        Map.entry("PCA", FundingType.PROJECT),
        Map.entry("PRJ", FundingType.PROJECT),
        Map.entry("PRR", FundingType.PROJECT),
        Map.entry("QCA", FundingType.PROJECT),
        Map.entry("QRE", FundingType.PROJECT),
        Map.entry("UID", FundingType.INSTITUTIONAL_FUNDING));

    private final HydratorConversionUtil conversionUtil;

    private final HydratorProjectConverter projectConverter;

    private final MigrationLog migrationLog;


    @Override
    public List<FundingMigrationDTO> extract(HydratorProjectModel.ProjectDocument record) {
        var project = Objects.isNull(record) || Objects.isNull(record.record()) ||
            Objects.isNull(record.record().metadata()) ? null :
            record.record().metadata().project();

        if (Objects.isNull(project) || isBlank(project.projectId()) ||
            Objects.isNull(project.funded())) {
            return List.of();
        }

        var result = new ArrayList<FundingMigrationDTO>();
        var fundingProgram = identifierValue(project,
            HydratorProjectConverter.FUNDING_PROGRAM_TYPE, "funding program");
        var fundingProgramType = identifierValue(project,
            HydratorProjectConverter.FUNDING_PROGRAM_TYPE_TYPE, "funding program type");
        var consortiumAmounts = HydratorProjectConverter.fundingCount(project) == 1 ?
            projectConverter.consortiumEntries(project.consortium()).stream()
                .filter(entry -> Objects.nonNull(entry.amount()))
                .toList() :
            List.<ProjectMigrationDTO.ConsortiumEntry>of();

        project.funded().forEach(funded -> {
            var funding = Objects.isNull(funded) || Objects.isNull(funded.fundedAs()) ? null :
                funded.fundedAs().funding();

            if (Objects.isNull(funding) || isBlank(funding.id())) {
                dropped(project.projectId(), HydratorMappingRule.sciproj(1), "funding without id");
                return;
            }

            var key = FundingMigrationDTO.keyOf(project.projectId(), funding.id());
            var dto = new FundingDTO();
            dto.getOldIds().add(funding.id().trim());
            dto.setImportSource(HydratorSource.PROJECTS_IMPORT_SOURCE);

            if (Objects.nonNull(funding.name()) && !isBlank(funding.name().value())) {
                dto.setName(conversionUtil.multilingualContent(funding.name().value(),
                    funding.name().language()));
            } else {
                // Funding without a name takes the project title
                dto.setName(projectConverter.multilingual(project.titles()));
            }

            var typeFromId = typeFromIdSuffix(key, funding.id());
            if (Objects.nonNull(typeFromId)) {
                dto.getFundingTypes().add(typeFromId);
            } else if (Objects.nonNull(funding.type()) && !isBlank(funding.type().value())) {
                var type = typeName(funding.type().value());
                if (FUNDING_TYPES.containsKey(type)) {
                    dto.getFundingTypes().add(FUNDING_TYPES.get(type));
                } else {
                    dropped(key, HydratorMappingRule.sciproj(2),
                        "funding type '" + type + "' has no vocabulary");
                }
            }

            setProgramAndCall(dto, funding, fundingProgram, fundingProgramType);

            setIdentifiers(dto, funding.identifiers());
            if (!isBlank(funding.grantId())) {
                dto.setGrantAgreementId(funding.grantId().trim());
            }

            setOaMandate(dto, project.oaMandate());

            String rejection = null;
            try {
                if (Objects.nonNull(funding.duration())) {
                    dto.setDateFrom(
                        FlexibleDateDTO.of(conversionUtil.isoDate(funding.duration().startDate())));
                    dto.setDateTo(
                        FlexibleDateDTO.of(conversionUtil.isoDate(funding.duration().endDate())));
                }
                dto.setAmount(amount(funding.amount()));
            } catch (InvalidSourceValueException e) {
                rejection = e.getMessage();
            }

            result.add(new FundingMigrationDTO(project.projectId(), funding.id(),
                funder(funded.fundedBy()), dto, consortiumAmounts, rejection));
        });

        return result;
    }

    private FundingType typeFromIdSuffix(String key, String fundingId) {
        var matcher = FUNDING_ID_SUFFIX.matcher(fundingId.trim());
        if (!matcher.matches()) {
            return null;
        }

        var suffix = matcher.group(1);
        var type = FUNDING_TYPES_BY_ID_SUFFIX.get(suffix);
        if (Objects.isNull(type)) {
            dropped(key, HydratorMappingRule.sciproj(2),
                "funding id suffix '" + suffix + "' has no funding type");
        }

        return type;
    }

    // PT rule: the type is the programme; the program name is the call unless it repeats the name
    private void setProgramAndCall(FundingDTO dto, HydratorProjectModel.Funding funding,
                                   String fundingProgram, String fundingProgramType) {
        var repeatsName = Objects.nonNull(fundingProgram) &&
            Objects.nonNull(funding.name()) && !isBlank(funding.name().value()) &&
            normalised(fundingProgram).equalsIgnoreCase(normalised(funding.name().value()));

        if (Objects.nonNull(fundingProgramType)) {
            dto.setDisplayProgram(conversionUtil.multilingualContent(fundingProgramType, null));
        } else if (repeatsName) {
            dto.setDisplayProgram(conversionUtil.multilingualContent(fundingProgram, null));
        }

        if (Objects.nonNull(fundingProgram) && !repeatsName) {
            dto.setDisplayCall(conversionUtil.multilingualContent(fundingProgram, null));
        }
    }

    private String normalised(String value) {
        return value.trim().replaceAll("\\s+", " ");
    }

    // CW-002-MAP-000019: the source keeps programme names in project identifiers
    private String identifierValue(HydratorProjectModel.Project project, String identifierType,
                                   String label) {
        if (Objects.isNull(project.identifiers())) {
            return null;
        }

        var values = project.identifiers().stream()
            .filter(identifier -> Objects.nonNull(identifier) && !isBlank(identifier.value()) &&
                identifierType.equals(typeName(identifier.type())))
            .map(identifier -> identifier.value().trim())
            .distinct()
            .toList();

        if (values.size() > 1) {
            dropped(project.projectId(), HydratorMappingRule.sciproj(19),
                (values.size() - 1) + " further " + label + "(s) not carried over");
        }

        return values.isEmpty() ? null : values.getFirst();
    }

    // DOI is the funding's strong id; project references and QREN codes are internal ids
    private void setIdentifiers(FundingDTO dto, List<HydratorProjectModel.TypedValue> identifiers) {
        if (Objects.isNull(identifiers)) {
            return;
        }

        var internal = new LinkedHashSet<String>();
        identifiers.stream()
            .filter(identifier -> Objects.nonNull(identifier) && !isBlank(identifier.value()))
            .forEach(identifier -> {
                if ("DOI".equalsIgnoreCase(typeName(identifier.type())) &&
                    Objects.isNull(dto.getDoi())) {
                    dto.setDoi(identifier.value().trim());
                } else {
                    internal.add(identifier.value().trim());
                }
            });
        dto.setInternalIdentifiers(internal);
    }

    // CW-002-MAP-000036/000037 swap the two fields; mapped by meaning
    private void setOaMandate(FundingDTO dto, HydratorProjectModel.OAMandate oaMandate) {
        if (Objects.isNull(oaMandate)) {
            return;
        }

        if (!isBlank(oaMandate.mandated())) {
            dto.setOaMandated(Boolean.parseBoolean(oaMandate.mandated().trim()));
        }
        if (!isBlank(oaMandate.uri())) {
            dto.setOaMandateUrl(oaMandate.uri().trim());
        }
    }

    // Currency is resolved by code at creation time
    private MonetaryAmountDTO amount(HydratorProjectModel.Amount amount) {
        if (Objects.isNull(amount) || isBlank(amount.value())) {
            return null;
        }

        var dto = new MonetaryAmountDTO();
        try {
            dto.setAmount(Double.parseDouble(amount.value().trim()));
        } catch (NumberFormatException e) {
            throw new InvalidSourceValueException("invalid amount '" + amount.value() + "'");
        }
        dto.setCurrencyCode(isBlank(amount.currency()) ? null :
            amount.currency().trim().toUpperCase());

        return dto;
    }

    private HydratorCVModel.Institution funder(HydratorProjectModel.FundedBy fundedBy) {
        return Objects.isNull(fundedBy) ? null : conversionUtil.institution(fundedBy.orgUnit());
    }

    private String typeName(String type) {
        return conversionUtil.typeName(type);
    }

    private void dropped(String key, String rule, String reason) {
        migrationLog.valueDropped(HydratorSource.NAME, MigrationEntityType.PROJECT_FUNDING.name(),
            key, rule, reason);
    }

    private boolean isBlank(String value) {
        return Objects.isNull(value) || value.isBlank();
    }
}
