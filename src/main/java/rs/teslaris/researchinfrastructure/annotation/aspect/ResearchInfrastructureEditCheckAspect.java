package rs.teslaris.researchinfrastructure.annotation.aspect;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.aspect.AspectUtil;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Aspect
@Component
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResearchInfrastructureEditCheckAspect {

    private final PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final OrganisationUnitService organisationUnitService;

    private final UserService userService;

    private final JwtUtil tokenUtil;


    @Around("@annotation(rs.teslaris.researchinfrastructure.annotation." +
        "ResearchInfrastructureEditCheck)")
    public Object checkResearchInfrastructureEdit(ProceedingJoinPoint joinPoint)
        throws Throwable {
        var request = AspectUtil.getRequest();

        var method = AspectUtil.getMethod(joinPoint);
        var annotation = method.getAnnotation(ResearchInfrastructureEditCheck.class);

        var tokenValue = AspectUtil.extractToken(request);

        String role = tokenUtil.extractUserRoleFromToken(tokenValue);
        var userId = tokenUtil.extractUserIdFromToken(tokenValue);
        int personId = userService.getPersonIdForUser(userId);

        List<Integer> contributorPersonIds;
        Supplier<OrganisationUnitAssociation> association;

        if (annotation.value().equalsIgnoreCase("CREATE")) {
            var researchInfrastructureDTO = getResearchInfrastructureFromDTO(joinPoint);

            contributorPersonIds = researchInfrastructureDTO.getPersons().stream()
                .map(PersonContributionDTO::getPersonId)
                .filter(Objects::nonNull)
                .toList();
            association =
                () -> researchInfrastructureService.calculateAssociation(researchInfrastructureDTO);
        } else {
            var researchInfrastructureId =
                resolveResearchInfrastructureId(AspectUtil.getUriVariables(request));

            contributorPersonIds = personResearchInfrastructureContributionRepository
                .findContributorPersonIds(researchInfrastructureId);
            association =
                () -> researchInfrastructureService.calculateAssociation(researchInfrastructureId);
        }

        checkPermission(role, personId, userId, contributorPersonIds, association);

        return joinPoint.proceed();
    }

    private void checkPermission(String role, int personId, int userId,
                                 List<Integer> contributorPersonIds,
                                 Supplier<OrganisationUnitAssociation> association) {
        UserRole userRole = UserRole.valueOf(role);
        switch (userRole) {
            case ADMIN:
                break;
            case RESEARCHER:
                if (!contributorPersonIds.contains(personId)) {
                    handleUnauthorisedUser();
                }
                break;
            case INSTITUTIONAL_EDITOR:
                if (!isEditorLinkedToResearchInfrastructure(association, userId)) {
                    handleUnauthorisedUser();
                }
                break;
            default:
                handleUnauthorisedUser();
        }
    }

    private void handleUnauthorisedUser() {
        throw new CantEditException("unauthorizedResearchInfrastructureEditAttemptMessage");
    }

    private ResearchInfrastructureDTO getResearchInfrastructureFromDTO(
        ProceedingJoinPoint joinPoint) {
        for (Object arg : joinPoint.getArgs()) {
            if (arg instanceof ResearchInfrastructureDTO researchInfrastructureDTO) {
                return researchInfrastructureDTO;
            }
        }

        throw new IllegalArgumentException("Missing research infrastructure data.");
    }

    private boolean isEditorLinkedToResearchInfrastructure(
        Supplier<OrganisationUnitAssociation> association, Integer userId) {
        var editorInstitutionId = userService.findOrganisationUnitIdForUser(userId);

        if (Objects.isNull(editorInstitutionId)) {
            return true; // Not bound to an institution, so not restricted to one either.
        }

        var institutionSubUnitIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(editorInstitutionId);

        var researchInfrastructureAssociation = association.get();

        return Stream.of(researchInfrastructureAssociation.direct(),
                researchInfrastructureAssociation.specified(),
                researchInfrastructureAssociation.employmentDuringContribution(),
                researchInfrastructureAssociation.currentEmployment())
            .flatMap(Set::stream)
            .anyMatch(institutionSubUnitIds::contains);
    }

    private Integer resolveResearchInfrastructureId(Map<String, String> uriVariables) {
        if (Objects.nonNull(uriVariables) &&
            uriVariables.containsKey("researchInfrastructureId")) {
            return Integer.parseInt(uriVariables.get("researchInfrastructureId"));
        }

        throw new IllegalArgumentException("Missing research infrastructure identifier.");
    }
}
