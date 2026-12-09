package rs.teslaris.researchinfrastructure.annotation.aspect;

import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.aspect.AspectUtil;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;

@Aspect
@Component
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ResearchInfrastructureEditCheckAspect {

    private final PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    private final UserService userService;

    private final JwtUtil tokenUtil;


    @Around("@annotation(rs.teslaris.researchinfrastructure.annotation." +
        "ResearchInfrastructureEditCheck)")
    public Object checkResearchInfrastructureEdit(ProceedingJoinPoint joinPoint)
        throws Throwable {
        var request = AspectUtil.getRequest();
        var tokenValue = AspectUtil.extractToken(request);

        var role = UserRole.valueOf(tokenUtil.extractUserRoleFromToken(tokenValue));
        var userId = tokenUtil.extractUserIdFromToken(tokenValue);

        switch (role) {
            case ADMIN:
                break;
            case RESEARCHER:
                var researchInfrastructureId =
                    resolveResearchInfrastructureId(AspectUtil.getUriVariables(request));
                var personId = userService.getPersonIdForUser(userId);

                if (!personResearchInfrastructureContributionRepository
                    .findContributorPersonIds(researchInfrastructureId).contains(personId)) {
                    throw new CantEditException(
                        "unauthorizedResearchInfrastructureEditAttemptMessage");
                }
                break;
            default:
                throw new CantEditException(
                    "unauthorizedResearchInfrastructureEditAttemptMessage");
        }

        return joinPoint.proceed();
    }

    private Integer resolveResearchInfrastructureId(Map<String, String> uriVariables) {
        if (Objects.nonNull(uriVariables) &&
            uriVariables.containsKey("researchInfrastructureId")) {
            return Integer.parseInt(uriVariables.get("researchInfrastructureId"));
        }

        throw new IllegalArgumentException("Missing research infrastructure identifier.");
    }
}
