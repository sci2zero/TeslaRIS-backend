package rs.teslaris.project.service.impl.funding;

import java.util.Date;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.service.interfaces.funding.FundingPartService;
import rs.teslaris.project.util.FundingPartFactory;

@Service
@RequiredArgsConstructor
public class FundingPartServiceImpl extends JPAServiceImpl<FundingPart>
    implements FundingPartService {

    private final FundingPartRepository fundingPartRepository;

    private final FundingPartFactory fundingPartFactory;

    private final ProjectDocumentRepository projectDocumentRepository;

    private final DocumentRepository documentRepository;

    @Override
    protected JpaRepository<FundingPart, Integer> getEntityRepository() {
        return fundingPartRepository;
    }

    @Override
    @Transactional
    public FundingPart createFundingPart(FundingPartDTO fundingPartDTO) {
        return save(fundingPartFactory.buildFundingPart(fundingPartDTO));
    }

    @Override
    @Transactional
    public void updateFundingPart(Integer fundingPartId, FundingPartDTO fundingPartDTO) {
        var fundingPart = findOne(fundingPartId);

        fundingPartFactory.setCommonFields(fundingPart, fundingPartDTO);

        save(fundingPart);
        markFundedDocumentsChanged(fundingPartId);
    }

    @Override
    @Transactional
    public void deleteFundingPart(Integer fundingPartId) {
        markFundedDocumentsChanged(fundingPartId);
        delete(fundingPartId);
    }

    private void markFundedDocumentsChanged(Integer fundingPartId) {
        projectDocumentRepository.findDocumentIdsByFundingPartId(fundingPartId)
            .forEach(documentId -> documentRepository.findById(documentId)
                .ifPresent(document -> {
                    document.setLastModification(new Date());
                    documentRepository.save(document);
                }));
    }

}
