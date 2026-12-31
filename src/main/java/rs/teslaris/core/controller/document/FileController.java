package rs.teslaris.core.controller.document;

import jakarta.servlet.http.HttpServletRequest;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.coobird.thumbnailator.Thumbnails;
import org.apache.tika.Tika;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.service.interfaces.document.DocumentDownloadTracker;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.FileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.ErrorResponseUtil;
import rs.teslaris.core.util.files.StreamingUtil;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.signposting.FairSignpostingL1Utility;
import rs.teslaris.core.util.signposting.FairSignpostingL2Utility;
import rs.teslaris.core.util.signposting.LinksetFormat;
import rs.teslaris.core.util.visibility.ClientVisibility;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;

@RestController
@RequestMapping("/api/file")
@RequiredArgsConstructor
@Transactional
@Slf4j
@Traceable
public class FileController {

    private final FileService fileService;

    private final DocumentFileService documentFileService;

    private final JwtUtil tokenUtil;

    private final UserService userService;

    private final PersonService personService;

    private final OrganisationUnitService organisationUnitService;

    private final DocumentDownloadTracker documentDownloadTracker;

    private final DocumentLookupService documentLookupService;


    @GetMapping("/{filename}")
    @ResponseBody
    public ResponseEntity<StreamingResponseBody> serveFile(
        HttpServletRequest request,
        @PathVariable String filename,
        @RequestParam(value = "inline", defaultValue = "false") Boolean inline,
        @RequestHeader(value = "Authorization", required = false) String bearerToken,
        @CookieValue(value = "jwt-security-fingerprint", required = false) String fingerprintCookie)
        throws IOException {

        var file = fileService.loadAsResource(filename);
        var handedOff = false;
        try {
            var documentFile = documentFileService.getDocumentByServerFilename(filename);
            var accessRights = documentFile.getAccessRights();
            var isVerifiedDocument = documentFile.getIsVerifiedData();
            var authenticatedUser = isAuthenticatedUser(bearerToken, fingerprintCookie);
            var isOpenAccess = isOpenAccess(documentFile);
            var documentIndex = Objects.nonNull(documentFile.getDocument()) ?
                documentLookupService.getDocumentIndex(documentFile.getDocument().getId()) : null;
            var isThesisDocument = Objects.nonNull(documentIndex) &&
                documentIndex.getType().equals(DocumentPublicationType.THESIS.name());

            if (Objects.nonNull(documentIndex) && !authenticatedUser &&
                !ClientVisibility.isReadable(documentIndex)) {
                return ErrorResponseUtil.buildUnavailableStreamingResponse(request,
                    "loginToViewDocumentMessage");
            }

            if (isThesisDocument) {
                if ((((Thesis) documentFile.getDocument()).getIsOnPublicReview() &&
                    Objects.requireNonNullElse(documentFile.getIsArchived(), false).equals(false) &&
                    List.of(ResourceType.PREPRINT, ResourceType.SUPPLEMENT)
                        .contains(documentFile.getResourceType())) || isOpenAccess) {
                    var response = serveFile(filename, documentFile, file, inline);
                    handedOff = true;
                    return response;
                }

                if (authenticatedUser) {
                    var userAuthority = SessionUtil.getLoggedInUser().getAuthority().getAuthority();
                    if (Stream.of(UserRole.ADMIN, UserRole.INSTITUTIONAL_LIBRARIAN,
                            UserRole.HEAD_OF_LIBRARY).map(Enum::name).toList()
                        .contains(userAuthority)) {
                        var response = serveFile(filename, documentFile, file, inline);
                        handedOff = true;
                        return response;
                    }

                    return handleUnauthorisedUser(request);
                } else {
                    return ErrorResponseUtil.buildUnavailableStreamingResponse(request,
                        "loginToViewDocumentMessage");
                }
            }

            if (!isOpenAccess && !authenticatedUser) {
                return ErrorResponseUtil.buildUnavailableStreamingResponse(request,
                    "loginToViewDocumentMessage");
            }

            if (isOpenAccess && !authenticatedUser && !isVerifiedDocument) {
                return ErrorResponseUtil.buildUnavailableStreamingResponse(request,
                    "loginToViewCCDocumentMessage");
            }

            if (accessRights.equals(AccessRights.COMMISSION_ONLY) &&
                (!authenticatedUser || !isCommissionUser(bearerToken))) {
                return handleUnauthorisedUser(request);
            }

            if (!isOpenAccess) {
                var role = UserRole.valueOf(tokenUtil.extractUserRoleFromToken(bearerToken));
                var userId = tokenUtil.extractUserIdFromToken(bearerToken);

                if (Objects.nonNull(documentFile.getPerson())) {
                    var personId = documentFile.getPerson().getId();
                    switch (role) {
                        case ADMIN:
                            break;
                        case RESEARCHER:
                            if (!userService.isUserAResearcher(userId, personId)) {
                                return handleUnauthorisedUser(request);
                            }
                            break;
                        case INSTITUTIONAL_EDITOR:
                            var editorInstitutionId =
                                userService.findOrganisationUnitIdForUser(userId);

                            // Not bound to an institution, so not restricted to one either.
                            if (Objects.nonNull(editorInstitutionId) &&
                                !personService.isPersonEmployedInOrganisationUnit(personId,
                                    editorInstitutionId)) {
                                return handleUnauthorisedUser(request);
                            }
                            break;
                        default:
                            return handleUnauthorisedUser(request);
                    }
                } else if (Objects.nonNull(documentFile.getDocument())) {
                    var document = documentFile.getDocument();
                    var contributors = document.getContributors().stream()
                        .filter(contribution -> Objects.nonNull(contribution.getPerson()))
                        .map(contribution -> contribution.getPerson().getId())
                        .collect(Collectors.toSet());

                    switch (role) {
                        case ADMIN:
                            break;
                        case RESEARCHER:
                            var personId = userService.getPersonIdForUser(userId);
                            if (!contributors.contains(personId)) {
                                return handleUnauthorisedUser(request);
                            }
                            break;
                        case INSTITUTIONAL_EDITOR:
                            if (noResearchersFromUserInstitution(contributors, userId) &&
                                isDocumentNotAThesis(userId, document)) {
                                return handleUnauthorisedUser(request);
                            }
                            break;
                        case INSTITUTIONAL_LIBRARIAN, HEAD_OF_LIBRARY:
                            if (isDocumentNotAThesis(userId, document)) {
                                return handleUnauthorisedUser(request);
                            }
                            break;
                        default:
                            return handleUnauthorisedUser(request);
                    }
                }
            }

            var response = serveFile(filename, documentFile, file, inline);
            handedOff = true;
            return response;
        } finally {
            if (!handedOff) {
                closeQuietly(file);
            }
        }
    }

    private ResponseEntity<StreamingResponseBody> serveFile(String filename,
                                                            DocumentFile documentFile,
                                                            ResponseInputStream<GetObjectResponse> file,
                                                            boolean inline) {
        recordDownloadIfApplicable(filename, documentFile.getResourceType());

        var headers = getFileHeaders(file, inline, null);
        FairSignpostingL1Utility.addHeadersForDocumentFileItems(headers, documentFile);

        var body = StreamingUtil.createStreamingBodyFromS3Response(file);

        return ResponseEntity.ok()
            .headers(headers)
            .body(body);
    }

    private ResponseEntity<StreamingResponseBody> handleUnauthorisedUser(
        HttpServletRequest request) {
        return ErrorResponseUtil.buildUnauthorisedStreamingResponse(request,
            "unauthorisedToViewDocumentMessage");
    }

    private boolean isDocumentNotAThesis(Integer userId, Document document) {
        var userInstitutionId = userService.findOrganisationUnitIdForUser(userId);

        if (Objects.isNull(userInstitutionId)) {
            return false; // Not bound to an institution, so not restricted to one either.
        }

        var institutionSubUnitIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(userInstitutionId);

        return !(document instanceof Thesis) ||
            !institutionSubUnitIds.contains(((Thesis) document).getOrganisationUnit().getId());
    }

    private boolean noResearchersFromUserInstitution(Set<Integer> contributors,
                                                     Integer userId) {
        var userInstitutionId = userService.findOrganisationUnitIdForUser(userId);

        if (Objects.isNull(userInstitutionId)) {
            return false; // Not bound to an institution, so not restricted to one either.
        }

        return contributors.stream()
            .filter(contributorId -> contributorId > 0) // filter out external affiliates
            .noneMatch(
                contributorId -> personService.isPersonEmployedInOrganisationUnit(
                    contributorId, userInstitutionId));
    }

    @GetMapping("/image/{personId}")
    @ResponseBody
    public ResponseEntity<Object> serveImageFile(@PathVariable Integer personId,
                                                 @RequestParam Boolean fullSize)
        throws IOException {
        var person = personService.findOne(personId);

        if (Objects.isNull(person.getProfilePhoto()) ||
            Objects.isNull(person.getProfilePhoto().getImageServerName())) {
            return ResponseEntity.noContent().build();
        }

        var filename = person.getProfilePhoto().getImageServerName();
        var outputStream = new ByteArrayOutputStream();
        String contentDisposition;
        try (var file = fileService.loadAsResource(filename)) {
            Thumbnails.of(file)
                .size(person.getProfilePhoto().getWidth(), person.getProfilePhoto().getHeight())
                .sourceRegion(person.getProfilePhoto().getLeftOffset(),
                    person.getProfilePhoto().getTopOffset(), person.getProfilePhoto().getWidth(),
                    person.getProfilePhoto().getHeight()).toOutputStream(outputStream);
            contentDisposition = file.response().contentDisposition();
        }

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                StringUtil.contentDisposition(contentDisposition))
            .header(HttpHeaders.CONTENT_TYPE, Files.probeContentType(Path.of(filename)))
            .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
            .body(fullSize ? new InputStreamResource(fileService.loadAsResource(filename)) :
                new ByteArrayResource(outputStream.toByteArray()));
    }

    @GetMapping("/raw-image/{personId}")
    public ResponseEntity<InputStreamResource> serveImageFileRaw(@PathVariable Integer personId) {
        try {
            var filename = personService.getPersonProfileImageServerFilename(personId);
            var file = fileService.loadAsResource(filename);
            var handedOff = false;
            try {
                var resource = new InputStreamResource(file);

                var contentType = file.response().contentType();
                if (Objects.isNull(contentType)) {
                    contentType = Files.probeContentType(Path.of(filename));
                }
                if (Objects.isNull(contentType)) {
                    contentType = "application/octet-stream";
                }

                var response = ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(contentType))
                    .contentLength(Objects.requireNonNullElse(file.response().contentLength(), 0L))
                    .header(HttpHeaders.CACHE_CONTROL, "public, max-age=3600")
                    .header(HttpHeaders.ETAG, file.response().eTag())
                    .body(resource);
                handedOff = true;
                return response;
            } finally {
                if (!handedOff) {
                    closeQuietly(file);
                }
            }

        } catch (IOException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @GetMapping("/logo/{organisationUnitId}")
    @ResponseBody
    public ResponseEntity<Object> serveLogoFile(@PathVariable Integer organisationUnitId,
                                                @RequestParam Boolean fullSize)
        throws IOException {
        var organisationUnit = organisationUnitService.findOne(organisationUnitId);

        if (Objects.isNull(organisationUnit.getLogo()) ||
            Objects.isNull(organisationUnit.getLogo().getImageServerName())) {
            return ResponseEntity.noContent().build();
        }

        var filename = organisationUnit.getLogo().getImageServerName();
        var outputStream = new ByteArrayOutputStream();
        String contentDisposition;
        BufferedImage croppedResized;
        try (var file = fileService.loadAsResource(filename)) {
            croppedResized = Thumbnails.of(file)
                .size(organisationUnit.getLogo().getWidth(),
                    organisationUnit.getLogo().getHeight())
                .sourceRegion(organisationUnit.getLogo().getLeftOffset(),
                    organisationUnit.getLogo().getTopOffset(),
                    organisationUnit.getLogo().getWidth(),
                    organisationUnit.getLogo().getHeight()).asBufferedImage();
            contentDisposition = file.response().contentDisposition();
        }

        int cropWidth = organisationUnit.getLogo().getWidth();
        int cropHeight = organisationUnit.getLogo().getHeight();

        int canvasSize = Math.max(cropWidth, cropHeight);
        int x = (canvasSize - cropWidth) / 2;
        int y = (canvasSize - cropHeight) / 2;

        var canvas = new BufferedImage(canvasSize, canvasSize, BufferedImage.TYPE_INT_RGB);

        Graphics2D g2d = canvas.createGraphics();
        if (Objects.nonNull(organisationUnit.getLogo().getBackgroundHex())) {
            g2d.setColor(Color.decode(organisationUnit.getLogo().getBackgroundHex()));
        } else {
            g2d.setColor(Color.decode("#a8b2bd"));
        }

        g2d.fillRect(0, 0, canvasSize, canvasSize);
        g2d.drawImage(croppedResized, x, y, null);
        g2d.dispose();

        ImageIO.write(canvas, "png", outputStream);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION,
                StringUtil.contentDisposition(contentDisposition))
            .header(HttpHeaders.CONTENT_TYPE, Files.probeContentType(Path.of(filename)))
            .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, HttpHeaders.CONTENT_DISPOSITION)
            .body(fullSize ? new InputStreamResource(fileService.loadAsResource(filename)) :
                new ByteArrayResource(outputStream.toByteArray()));
    }

    private void closeQuietly(ResponseInputStream<?> stream) {
        try {
            stream.close();
        } catch (IOException e) {
            log.warn("Failed to release S3 connection", e);
        }
    }

    private boolean isOpenAccess(DocumentFile documentFile) {
        return documentFile.getAccessRights().equals(AccessRights.OPEN_ACCESS) &&
            Objects.requireNonNullElse(documentFile.getIsArchived(), false).equals(false);
    }

    private boolean isAuthenticatedUser(String bearerToken, String fingerprintCookie) {
        if (Objects.isNull(bearerToken) || Objects.isNull(fingerprintCookie)) {
            return false;
        }

        var tokenParts = bearerToken.split(" ");
        if (tokenParts.length != 2) {
            return false;
        }

        var token = tokenParts[1];
        var userDetails = userService.loadUserByUsername(tokenUtil.extractUsernameFromToken(token));

        return tokenUtil.validateToken(token, userDetails, fingerprintCookie);
    }

    private boolean isCommissionUser(String bearerToken) {
        var role = tokenUtil.extractUserRoleFromToken(bearerToken);
        return role.equals(UserRole.ADMIN.name()) || role.equals(UserRole.COMMISSION.name());
    }

    private void recordDownloadIfApplicable(String filename, ResourceType resourceType) {
        if (resourceType.equals(ResourceType.OFFICIAL_PUBLICATION) ||
            resourceType.equals(ResourceType.PREPRINT)) {
            var documentId = documentFileService.findDocumentIdForFilename(filename);
            if (Objects.nonNull(documentId)) {
                documentDownloadTracker.saveDocumentDownload(documentId);
            }
        }
    }

    private HttpHeaders getFileHeaders(ResponseInputStream<GetObjectResponse> file, Boolean inline,
                                       byte[] fileBytes) {
        HttpHeaders headers = new HttpHeaders();

        var contentDisposition = file.response().contentDisposition();
        if (Objects.nonNull(contentDisposition) && inline) {
            contentDisposition = contentDisposition.replace("attachment", "inline");
            var tika = new Tika();
            try {
                String detectedType = tika.detect(new ByteArrayInputStream(fileBytes));
                headers.set(HttpHeaders.CONTENT_TYPE, detectedType);
            } catch (IOException e) {
                log.error(
                    "FileController - failed to detect MIME type for: {} - Proceeding with default octet-stream.",
                    contentDisposition);
                headers.set(HttpHeaders.CONTENT_TYPE, "application/octet-stream");
            }
        } else {
            headers.set(HttpHeaders.CONTENT_TYPE, file.response().contentType());
        }

        headers.set(HttpHeaders.CONTENT_DISPOSITION,
            StringUtil.contentDisposition(contentDisposition));
        headers.set(HttpHeaders.CONTENT_LENGTH,
            String.valueOf(Objects.requireNonNullElse(file.response().contentLength(), 0L)));
        return headers;
    }

    @GetMapping("/linkset/{filename}/{linksetFormat}")
    @ResponseBody
    public ResponseEntity<Object> serveLinksetFile(HttpServletRequest request,
                                                   @PathVariable String filename,
                                                   @PathVariable LinksetFormat linksetFormat) {
        var documentFile = documentFileService.getDocumentByServerFilename(filename);
        var isVerifiedDocument = documentFile.getIsVerifiedData();
        var isOpenAccess = isOpenAccess(documentFile);

        if (isOpenAccess && isVerifiedDocument) {
            var headers = new HttpHeaders();
            headers.add(HttpHeaders.CONTENT_TYPE, linksetFormat.getValue());
            return ResponseEntity.ok()
                .headers(headers)
                .body(FairSignpostingL2Utility.addLinksForDocumentFileItems(documentFile,
                    linksetFormat));
        }

        return ErrorResponseUtil.buildUnavailableResponse(request,
            "loginToViewDocumentMessage");
    }
}
