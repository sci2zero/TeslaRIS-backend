package rs.teslaris.dbinitialization;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.util.language.SerbianTransliteration;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;

@Component
@RequiredArgsConstructor
@Transactional
public class ResearchInfrastructureDataInitializer {

    private final ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    private final ResearchInfrastructureRepository researchInfrastructureRepository;


    public void initializeResearchInfrastructureTestingData(LanguageTag englishTag,
                                                            LanguageTag serbianTag,
                                                            LanguageTag serbianCyrillicTag) {
        var tags = new LanguageTag[] {englishTag, serbianTag, serbianCyrillicTag};

        var microscope = type(tags, "MICROSCOPE", "Microscope", "Mikroskop",
            ResearchInfrastructureKind.EQUIPMENT, null);
        var electronMicroscope = type(tags, "ELECTRON_MICROSCOPE", "Electron microscope",
            "Elektronski mikroskop", ResearchInfrastructureKind.EQUIPMENT, microscope);
        var scanningElectronMicroscope = type(tags, "SEM", "Scanning electron microscope",
            "Skenirajući elektronski mikroskop", ResearchInfrastructureKind.EQUIPMENT,
            electronMicroscope);
        var laboratory = type(tags, "LABORATORY", "Laboratory", "Laboratorija",
            ResearchInfrastructureKind.FACILITY, null);
        var materialAnalysis = type(tags, "MATERIAL_ANALYSIS", "Material analysis",
            "Analiza materijala", ResearchInfrastructureKind.SERVICE, null);

        researchInfrastructureTypeRepository.saveAll(
            List.of(microscope, electronMicroscope, scanningElectronMicroscope, laboratory,
                materialAnalysis));

        var sem = new ResearchInfrastructure();
        sem.setName(new HashSet<>(Set.of(new MultiLingualContent(englishTag, "Test SEM", 1))));
        sem.setKind(ResearchInfrastructureKind.EQUIPMENT);
        sem.setTypes(new HashSet<>(Set.of(scanningElectronMicroscope)));
        sem.setApproveStatus(ApproveStatus.APPROVED);
        researchInfrastructureRepository.save(sem);

        researchInfrastructureRepository.saveAll(List.of(
            researchInfrastructure(englishTag, serbianTag, "Test optical microscope",
                "Test optički mikroskop", null, ResearchInfrastructureKind.EQUIPMENT, microscope,
                "Test Street 1, Test City"),
            researchInfrastructure(englishTag, serbianTag, "Test transmission electron microscope",
                "Test transmisioni elektronski mikroskop", "TEM",
                ResearchInfrastructureKind.EQUIPMENT, electronMicroscope, null),
            researchInfrastructure(englishTag, serbianTag, "Test materials laboratory",
                "Test laboratorija za materijale", "TML", ResearchInfrastructureKind.FACILITY,
                laboratory, "Test Street 2, Test City"),
            researchInfrastructure(englishTag, serbianTag, "Test material analysis service",
                "Test usluga analize materijala", null, ResearchInfrastructureKind.SERVICE,
                materialAnalysis, null)));
    }

    private ResearchInfrastructure researchInfrastructure(LanguageTag englishTag,
                                                          LanguageTag serbianTag,
                                                          String englishName, String serbianName,
                                                          String englishAbbreviation,
                                                          ResearchInfrastructureKind kind,
                                                          ResearchInfrastructureType type,
                                                          String address) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setName(new HashSet<>(Set.of(
            new MultiLingualContent(englishTag, englishName, 1),
            new MultiLingualContent(serbianTag, serbianName, 2))));
        if (Objects.nonNull(englishAbbreviation)) {
            researchInfrastructure.setNameAbbreviation(new HashSet<>(Set.of(
                new MultiLingualContent(englishTag, englishAbbreviation, 1))));
        }
        researchInfrastructure.setKind(kind);
        researchInfrastructure.setTypes(new HashSet<>(Set.of(type)));
        if (Objects.nonNull(address)) {
            researchInfrastructure.setLocations(
                new HashSet<>(Set.of(new GeoLocation(null, null, address))));
        }
        researchInfrastructure.setApproveStatus(ApproveStatus.APPROVED);
        return researchInfrastructure;
    }

    private ResearchInfrastructureType type(LanguageTag[] tags, String code, String englishName,
                                            String serbianName, ResearchInfrastructureKind kind,
                                            ResearchInfrastructureType superType) {
        var type = new ResearchInfrastructureType();
        type.setCode(code);
        type.setName(Set.of(
            new MultiLingualContent(tags[0], englishName, 1),
            new MultiLingualContent(tags[1], serbianName, 2),
            new MultiLingualContent(tags[2], SerbianTransliteration.toCyrillic(serbianName), 3)));
        type.setProcessedName(type.getName().stream()
            .map(name -> " " + StringUtil.performSimpleLatinPreprocessing(name.getContent()))
            .collect(Collectors.joining()));
        type.setKind(kind);
        type.setSuperResearchInfrastructureType(superType);
        return type;
    }
}
