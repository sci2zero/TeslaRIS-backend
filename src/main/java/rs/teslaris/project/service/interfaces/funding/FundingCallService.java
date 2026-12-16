package rs.teslaris.project.service.interfaces.funding;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.project.dto.funding.FundingCallDTO;
import rs.teslaris.project.indexmodel.funding.FundingCallIndex;
import rs.teslaris.project.model.funding.FundingCall;

@Service
public interface FundingCallService extends JPAService<FundingCall> {

    Page<FundingCallIndex> searchFundingCalls(List<String> tokens, LocalDate dateFrom,
                                              LocalDate dateTo,
                                              boolean onlyActive,
                                              List<FundingType> allowedTypes,
                                              Integer programId,
                                              Pageable pageable);

    FundingCallDTO readFundingCall(Integer fundingCallId);

    FundingCall createFundingCall(FundingCallDTO fundingCallDTO);

    void updateFundingCall(Integer fundingCallId, FundingCallDTO fundingCallDTO);

    void deleteFundingCall(Integer fundingCallId);

    DocumentFileResponseDTO addFundingCallDocument(Integer fundingCallId,
                                                   DocumentFileDTO program);

    DocumentFileResponseDTO updateFundingCallDocument(DocumentFileDTO updatedProgram);

    void deleteFundingCallDocument(Integer programFileId, Integer fundingCallId);

    CompletableFuture<Void> reindexFundingCalls(ReindexResumeState resumeState);

    void indexFundingCall(FundingCall fundingCall, FundingCallIndex index);
}
