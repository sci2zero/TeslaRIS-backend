package rs.teslaris.project.service.interfaces.funding;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.project.indexmodel.funding.FundingIndex;
import rs.teslaris.project.model.funding.Funding;

@Service
public interface FundingService extends JPAService<Funding> {

    Page<FundingIndex> searchFunding(List<String> tokens, LocalDate dateFrom,
                                     LocalDate dateTo, Integer projectId,
                                     Integer fundingCallId, Integer funderId,
                                     Pageable pageable);

    FundingDTO readFunding(Integer fundingId);

    Funding createFunding(FundingDTO fundingDTO);

    void updateFunding(Integer fundingId, FundingDTO fundingDTO);

    void deleteFunding(Integer fundingId);

    DocumentFileResponseDTO addAgreementDocument(Integer fundingId, DocumentFileDTO agreement);

    @Transactional
    DocumentFileResponseDTO updateAgreementDocument(DocumentFileDTO updatedAgreement);

    void deleteAgreementDocument(Integer agreementFileId, Integer fundingId);

    CompletableFuture<Void> reindexFunding(ReindexResumeState resumeState);

    void indexFunding(Funding funding, FundingIndex index);

}
