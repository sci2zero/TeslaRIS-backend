package rs.teslaris.dbinitialization;

import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;

@Component
@RequiredArgsConstructor
@Transactional
public class ResearchInfrastructureDataInitializer {

    private final ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;


    public void initializeResearchInfrastructureTestingData(LanguageTag englishTag) {
        var microscope = type(englishTag, "MICROSCOPE", "Microscope",
            ResearchInfrastructureKind.EQUIPMENT, null);
        var electronMicroscope = type(englishTag, "ELECTRON_MICROSCOPE", "Electron microscope",
            ResearchInfrastructureKind.EQUIPMENT, microscope);
        var scanningElectronMicroscope = type(englishTag, "SEM", "Scanning electron microscope",
            ResearchInfrastructureKind.EQUIPMENT, electronMicroscope);
        var laboratory = type(englishTag, "LABORATORY", "Laboratory",
            ResearchInfrastructureKind.FACILITY, null);

        researchInfrastructureTypeRepository.saveAll(
            List.of(microscope, electronMicroscope, scanningElectronMicroscope, laboratory));
    }

    private ResearchInfrastructureType type(LanguageTag englishTag, String code, String name,
                                            ResearchInfrastructureKind kind,
                                            ResearchInfrastructureType superType) {
        var type = new ResearchInfrastructureType();
        type.setCode(code);
        type.setName(Set.of(new MultiLingualContent(englishTag, name, 1)));
        type.setProcessedName(StringUtil.performSimpleLatinPreprocessing(name));
        type.setKind(kind);
        type.setSuperResearchInfrastructureType(superType);
        return type;
    }
}
