package rs.teslaris.project.controller.funding;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.util.signposting.LinksetFormat;
import rs.teslaris.project.indexmodel.funding.FundingIndex;
import rs.teslaris.project.service.interfaces.funding.FundingService;
import rs.teslaris.project.util.ProjectSignpostingBuilder;

@RestController
@RequestMapping("/api/funding")
@RequiredArgsConstructor
public class FundingController {

    private final FundingService fundingService;

    private final ProjectSignpostingBuilder projectSignpostingBuilder;

    @GetMapping("/{fundingId}/can-edit")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    public boolean canEditFunding() {
        return true;
    }

    @GetMapping("/search")
    public Page<FundingIndex> searchFunding(@RequestParam List<String> tokens,
                                            @RequestParam(required = false)
                                            LocalDate dateFrom,
                                            @RequestParam(required = false)
                                            LocalDate dateTo,
                                            @RequestParam(required = false)
                                            Integer projectId,
                                            @RequestParam(required = false)
                                            Integer fundingCallId,
                                            @RequestParam(required = false)
                                            Integer funderId,
                                            Pageable pageable) {
        return fundingService.searchFunding(tokens, dateFrom, dateTo, projectId,
            fundingCallId, funderId, pageable);
    }

    @GetMapping("/{fundingId}")
    public ResponseEntity<FundingDTO> readFunding(@PathVariable Integer fundingId) {
        var dto = fundingService.readFunding(fundingId);

        return ResponseEntity.ok()
            .headers(projectSignpostingBuilder.buildFundingHeaders(dto))
            .body(dto);
    }

    @GetMapping("/linkset/{fundingId}/{linksetFormat}")
    public ResponseEntity<String> getFundingLinkset(@PathVariable Integer fundingId,
                                                    @PathVariable LinksetFormat linksetFormat) {
        var dto = fundingService.readFunding(fundingId);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, linksetFormat.getValue())
            .body(projectSignpostingBuilder.buildFundingLinkset(dto, linksetFormat));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public FundingDTO createFunding(
        @RequestBody @Valid FundingDTO fundingDTO) {
        var savedFunding = fundingService.createFunding(fundingDTO);
        fundingDTO.setId(savedFunding.getId());

        return fundingDTO;
    }

    @PutMapping("/{fundingId}")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateFunding(@PathVariable Integer fundingId,
                              @RequestBody @Valid FundingDTO fundingDTO) {
        fundingService.updateFunding(fundingId, fundingDTO);
    }

    @DeleteMapping("/{fundingId}")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFunding(@PathVariable Integer fundingId) {
        fundingService.deleteFunding(fundingId);
    }

    @PatchMapping("/{fundingId}")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @Idempotent
    public DocumentFileResponseDTO addAgreementDocument(@PathVariable Integer fundingId,
                                                        @ModelAttribute @Valid
                                                        DocumentFileDTO documentFile) {
        return fundingService.addAgreementDocument(fundingId, documentFile);
    }

    @PatchMapping("/update-agreement")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @Idempotent
    public DocumentFileResponseDTO updateAgreementDocument(
        @ModelAttribute @Valid DocumentFileDTO documentFile) {
        return fundingService.updateAgreementDocument(documentFile);
    }

    @DeleteMapping("/{fundingId}/{documentFileId}")
    @PreAuthorize("hasAuthority('EDIT_FUNDING')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAgreementDocument(@PathVariable Integer fundingId,
                                        @PathVariable Integer documentFileId) {
        fundingService.deleteAgreementDocument(documentFileId, fundingId);
    }
}
