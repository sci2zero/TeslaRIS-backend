package rs.teslaris.project.service.impl.funding;

import java.util.Date;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.applicationevent.FundingReindexRequestEvent;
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

    private final ApplicationEventPublisher applicationEventPublisher;

    @Override
    protected JpaRepository<FundingPart, Integer> getEntityRepository() {
        return fundingPartRepository;
    }

    @Override
    @Transactional
    public FundingPart createFundingPart(FundingPartDTO fundingPartDTO) {
        var fundingPart = save(fundingPartFactory.buildFundingPart(fundingPartDTO));
        requestFundingReindex(fundingPart);

        return fundingPart;
    }

    @Override
    @Transactional
    public void updateFundingPart(Integer fundingPartId, FundingPartDTO fundingPartDTO) {
        var fundingPart = findOne(fundingPartId);
        var previousFunding = fundingPart.getFunding();

        fundingPartFactory.setCommonFields(fundingPart, fundingPartDTO);

        save(fundingPart);
        markFundedDocumentsChanged(fundingPartId);
        requestFundingReindex(fundingPart);
        if (Objects.nonNull(previousFunding) && (Objects.isNull(fundingPart.getFunding()) ||
            !previousFunding.getId().equals(fundingPart.getFunding().getId()))) {
            applicationEventPublisher.publishEvent(
                FundingReindexRequestEvent.forFunding(previousFunding.getId()));
        }
    }

    @Override
    @Transactional
    public void deleteFundingPart(Integer fundingPartId) {
        var fundingPart = findOne(fundingPartId);
        markFundedDocumentsChanged(fundingPartId);

        fundingPart.setDeleted(true);
        save(fundingPart);
        requestFundingReindex(fundingPart);
    }

    private void requestFundingReindex(FundingPart fundingPart) {
        if (Objects.nonNull(fundingPart.getFunding())) {
            applicationEventPublisher.publishEvent(
                FundingReindexRequestEvent.forFunding(fundingPart.getFunding().getId()));
        }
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
