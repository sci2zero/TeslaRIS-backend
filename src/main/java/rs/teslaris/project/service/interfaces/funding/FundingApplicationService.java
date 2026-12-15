package rs.teslaris.project.service.interfaces.funding;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.project.dto.funding.FundingApplicationDTO;
import rs.teslaris.project.indexmodel.funding.FundingApplicationIndex;
import rs.teslaris.project.model.funding.FundingApplication;

@Service
public interface FundingApplicationService extends JPAService<FundingApplication> {

    FundingApplicationDTO readFundingApplication(Integer fundingApplicationId);

    FundingApplication createFundingApplication(FundingApplicationDTO fundingApplicationDTO);

    void updateFundingApplication(Integer fundingApplicationId,
                                  FundingApplicationDTO fundingApplicationDTO);

    void deleteFundingApplication(Integer fundingApplicationId);

    CompletableFuture<Void> reindexFundingApplications(ReindexResumeState resumeState);

    void indexFundingApplication(FundingApplication fundingApplication,
                                 FundingApplicationIndex index);

    DocumentFileResponseDTO addFundingApplicationDocument(Integer fundingApplicationId,
                                                          DocumentFileDTO documentFile);

    DocumentFileResponseDTO updateFundingApplicationDocument(DocumentFileDTO documentFile);

    void deleteFundingApplicationDocument(Integer documentFileId, Integer fundingApplicationId);

    Page<FundingApplicationIndex> searchFundingApplications(List<String> tokens,
                                                            Integer projectId,
                                                            Integer fundingCallId,
                                                            Integer funderId,
                                                            Integer fundingId,
                                                            String result,
                                                            LocalDate submissionDateFrom,
                                                            LocalDate submissionDateTo,
                                                            LocalDate decisionDateFrom,
                                                            LocalDate decisionDateTo,
                                                            Pageable pageable);
}
