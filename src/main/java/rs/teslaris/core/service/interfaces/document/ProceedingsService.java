package rs.teslaris.core.service.interfaces.document;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.ProceedingsDTO;
import rs.teslaris.core.dto.document.ProceedingsResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.service.interfaces.ExistenceCheckable;
import rs.teslaris.core.util.reindex.ReindexResumeState;

@Service
public interface ProceedingsService extends ExistenceCheckable {

    ProceedingsResponseDTO readProceedingsById(Integer proceedingsId);

    List<ProceedingsResponseDTO> readProceedingsForEventId(Integer eventId);

    Proceedings findProceedingsById(Integer proceedingsId);

    Proceedings findRaw(Integer proceedingsId);

    Proceedings createProceedings(ProceedingsDTO proceedingsDTO, boolean index);

    void updateProceedings(Integer proceedingsId, ProceedingsDTO proceedingsDTO);

    void deleteProceedings(Integer proceedingsId);

    void forceDeleteProceedings(Integer proceedingsId);

    DocumentPublicationIndex indexProceedings(Proceedings proceedings,
                                              DocumentPublicationIndex index);

    void indexProceedings(Proceedings proceedings);

    void reindexProceedings(ReindexResumeState resumeState);

    boolean isIdentifierInUse(String identifier, Integer proceedingsId);

    Proceedings findProceedingsByIsbn(String eIsbn, String printIsbn);

    void addOldId(Integer id, Integer oldId);
}
