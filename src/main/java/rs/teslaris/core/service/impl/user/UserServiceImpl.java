package rs.teslaris.core.service.impl.user;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchPhraseQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermsQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.WildcardQuery;
import com.google.common.cache.Cache;
import com.google.common.hash.Hashing;
import java.nio.charset.StandardCharsets;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.MessageSource;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.CommissionInstitutionUpdatedEvent;
import rs.teslaris.core.configuration.OAuth2Provider;
import rs.teslaris.core.converter.person.UserConverter;
import rs.teslaris.core.dto.person.BasicPersonDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.user.AuthenticationRequestDTO;
import rs.teslaris.core.dto.user.AuthenticationResponseDTO;
import rs.teslaris.core.dto.user.CommissionRegistrationRequestDTO;
import rs.teslaris.core.dto.user.EmployeeRegistrationRequestDTO;
import rs.teslaris.core.dto.user.ForgotPasswordRequestDTO;
import rs.teslaris.core.dto.user.ResearcherRegistrationRequestDTO;
import rs.teslaris.core.dto.user.ResetPasswordRequestDTO;
import rs.teslaris.core.dto.user.TakeRoleOfUserRequestDTO;
import rs.teslaris.core.dto.user.UserResponseDTO;
import rs.teslaris.core.dto.user.UserUpdateRequestDTO;
import rs.teslaris.core.indexmodel.UserAccountIndex;
import rs.teslaris.core.indexrepository.UserAccountIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.institution.Commission;
import rs.teslaris.core.model.institution.EmailConfiguration;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.user.Authority;
import rs.teslaris.core.model.user.EmailUpdateRequest;
import rs.teslaris.core.model.user.PasswordResetToken;
import rs.teslaris.core.model.user.RefreshToken;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.model.user.UserAccountActivation;
import rs.teslaris.core.model.user.UserNotificationPeriod;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.repository.commontypes.ApplicationConfigurationRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.user.AuthorityRepository;
import rs.teslaris.core.repository.user.EmailUpdateRequestRepository;
import rs.teslaris.core.repository.user.OAuthCodeRepository;
import rs.teslaris.core.repository.user.PasswordResetTokenRepository;
import rs.teslaris.core.repository.user.RefreshTokenRepository;
import rs.teslaris.core.repository.user.UserAccountActivationRepository;
import rs.teslaris.core.repository.user.UserRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.TutorialWalkthroughService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.configuration.BrandingInformationUtil;
import rs.teslaris.core.util.email.EmailDomainChecker;
import rs.teslaris.core.util.email.EmailUtil;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.exceptionhandling.exception.InvalidOAuth2CodeException;
import rs.teslaris.core.util.exceptionhandling.exception.MaintenanceModeException;
import rs.teslaris.core.util.exceptionhandling.exception.NonExistingRefreshTokenException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.PasswordException;
import rs.teslaris.core.util.exceptionhandling.exception.PersonReferenceConstraintViolationException;
import rs.teslaris.core.util.exceptionhandling.exception.ReferenceConstraintException;
import rs.teslaris.core.util.exceptionhandling.exception.RegistrationException;
import rs.teslaris.core.util.exceptionhandling.exception.TakeOfRoleNotPermittedException;
import rs.teslaris.core.util.exceptionhandling.exception.UserAlreadyExistsException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.PasswordUtil;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class UserServiceImpl extends JPAServiceImpl<User> implements UserService {

    /**
     * Roles that may be registered without an employment institution, in which case they operate
     * across the whole repository instead of a single sub-hierarchy.
     */
    private static final Set<UserRole> ROLES_WITH_OPTIONAL_INSTITUTION =
        Set.of(UserRole.VICE_DEAN_FOR_SCIENCE, UserRole.INSTITUTIONAL_EDITOR);

    private final MessageSource messageSource;

    private final JwtUtil tokenUtil;

    private final UserRepository userRepository;

    private final UserAccountIndexRepository userAccountIndexRepository;

    private final AuthorityRepository authorityRepository;

    private final RefreshTokenRepository refreshTokenRepository;

    private final UserAccountActivationRepository userAccountActivationRepository;

    private final LanguageTagService languageTagService;

    private final PersonService personService;

    private final OrganisationUnitService organisationUnitService;

    private final EmailUtil emailUtil;

    private final PasswordEncoder passwordEncoder;

    private final PasswordResetTokenRepository passwordResetTokenRepository;

    private final SearchService<UserAccountIndex> searchService;

    private final MultilingualContentService multilingualContentService;

    private final Cache<String, Byte> passwordResetRequestCacheStore;

    private final CommissionRepository commissionRepository;

    private final EmailUpdateRequestRepository emailUpdateRequestRepository;

    private final OAuthCodeRepository oAuthCodeRepository;

    private final ApplicationConfigurationRepository applicationConfigurationRepository;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final TutorialWalkthroughService tutorialWalkthroughService;

    @Value("${frontend.application.address}")
    private String clientAppAddress;

    @Value("${registration.allow-creation-of-researchers}")
    private boolean allowNewResearcherCreation;


    @NotNull
    private static BasicPersonDTO createBasicPersonDTO(
        ResearcherRegistrationRequestDTO registrationRequest, OAuth2Provider oAuth2Provider,
        String identifier) {
        var basicPersonDTO = new BasicPersonDTO();
        var personNameDTO = new PersonNameDTO();
        personNameDTO.setFirstname(registrationRequest.getFirstName());
        personNameDTO.setLastname(registrationRequest.getLastName());
        personNameDTO.setOtherName("");
        basicPersonDTO.setPersonName(personNameDTO);
        basicPersonDTO.setOrganisationUnitId(registrationRequest.getOrganisationUnitId());

        if (oAuth2Provider == OAuth2Provider.ORCID) {
            basicPersonDTO.setOrcid(identifier);
        }
        return basicPersonDTO;
    }

    @Override
    protected JpaRepository<User, Integer> getEntityRepository() {
        return userRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        return userRepository.findByEmail(username).orElseThrow(
            () -> new UsernameNotFoundException("User with this email does not exist."));
    }

    @Override
    public Page<UserAccountIndex> searchUserAccounts(List<String> tokens,
                                                     List<UserRole> allowedRoles,
                                                     Pageable pageable) {
        return searchService.runQuery(buildSimpleSearchQuery(tokens, allowedRoles),
            pageable, UserAccountIndex.class, "user_account");
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponseDTO getUserProfile(Integer userId) {
        var user = findOne(userId);
        var userResponse = UserConverter.toUserResponseDTO(user);
        userResponse.setCompletedTutorials(
            tutorialWalkthroughService.getCompletedTutorialKeys(userId));
        return userResponse;
    }

    @Override
    @Transactional(readOnly = true)
    public Integer findOrganisationUnitIdForUser(Integer userId) {
        return userRepository.findOrganisationUnitIdForUser(userId);
    }

    @Override
    public int getUserOrganisationUnitId(Integer userId) {
        var organisationUnit = userRepository.findByIdWithOrganisationUnit(userId)
            .orElseThrow(() -> new NotFoundException("User with this ID does not exist."))
            .getOrganisationUnit();

        // Operations that are keyed by an institution rather than merely filtered by one cannot
        // be carried out without one, so they are refused instead of silently widening in scope.
        if (Objects.isNull(organisationUnit)) {
            throw new CantEditException("noInstitutionBoundToAccountMessage");
        }

        return organisationUnit.getId();
    }

    @Override
    @Transactional
    public int getUserCommissionId(Integer userId) {
        return userRepository.findCommissionIdForUser(userId).orElseThrow(
            () -> new NotFoundException(
                "User with ID " + userId + " either does not exist or is not a commission user."));
    }

    @Override
    @Transactional(readOnly = true)
    public Integer getPersonIdForUser(Integer userId) {
        var user = findOne(userId);
        if (Objects.isNull(user.getPerson())) {
            return -1;
        }

        return user.getPerson().getId();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserAResearcher(Integer userId, Integer personId) {
        var user = findOne(userId);

        return Objects.nonNull(user.getPerson()) &&
            Objects.equals(user.getPerson().getId(), personId);
    }

    @Override
    @Transactional
    public synchronized AuthenticationResponseDTO authenticateUser(
        AuthenticationManager authenticationManager,
        AuthenticationRequestDTO authenticationRequest,
        String fingerprint) {
        if (applicationConfigurationRepository.isApplicationInMaintenanceMode()) {
            var user = userRepository.findByEmail(authenticationRequest.getEmail());
            if (user.isEmpty() ||
                !user.get().getAuthority().getName().equals(UserRole.ADMIN.name())) {
                throw new MaintenanceModeException("maintenanceInProgressMessage");
            }
        }

        var authentication = authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(authenticationRequest.getEmail(),
                authenticationRequest.getPassword()));
        SecurityContextHolder.getContext().setAuthentication(authentication);

        var refreshTokenValue =
            createAndSaveRefreshTokenForUser((User) authentication.getPrincipal());

        return new AuthenticationResponseDTO(tokenUtil.generateToken(authentication, fingerprint),
            refreshTokenValue);
    }

    @Override
    @Transactional
    public AuthenticationResponseDTO finishOAuthWorkflow(String code, String identifier,
                                                         String fingerprint) {
        if (applicationConfigurationRepository.isApplicationInMaintenanceMode()) {
            throw new MaintenanceModeException("maintenanceInProgressMessage");
        }

        var oAuthCode = oAuthCodeRepository.getCodeForCodeAndIdentifier(code, identifier);

        if (oAuthCode.isEmpty()) {
            oAuthCodeRepository.deleteByIdentifier(identifier);
            throw new InvalidOAuth2CodeException("Invalid OAuth2 code");
        }

        var user = findOne(oAuthCode.get().getUserId());

        var authentication =
            new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(authentication);

        var refreshTokenValue = createAndSaveRefreshTokenForUser(user);

        oAuthCodeRepository.deleteByIdentifier(identifier);

        return new AuthenticationResponseDTO(tokenUtil.generateToken(authentication, fingerprint),
            refreshTokenValue);
    }

    @Override
    @Transactional
    public AuthenticationResponseDTO refreshToken(String refreshTokenValue, String fingerprint) {
        var hashedRefreshToken =
            Hashing.sha256().hashString(refreshTokenValue, StandardCharsets.UTF_8).toString();

        var refreshToken = refreshTokenRepository.getRefreshToken(hashedRefreshToken).orElseThrow(
            () -> new NonExistingRefreshTokenException("Non existing refresh token provided."));

        var newRefreshToken = createAndSaveRefreshTokenForUser(refreshToken.getUser());

        return new AuthenticationResponseDTO(
            tokenUtil.generateToken(refreshToken.getUser(), fingerprint), newRefreshToken);
    }

    @Override
    @Transactional
    public AuthenticationResponseDTO takeRoleOfUser(TakeRoleOfUserRequestDTO takeRoleOfUserRequest,
                                                    String fingerprint) {
        var user = (User) loadUserByUsername(takeRoleOfUserRequest.getUserEmail());

        if (!user.getCanTakeRole()) {
            throw new TakeOfRoleNotPermittedException(
                "User did not allow taking control of his account.");
        }

        tokenUtil.revokeToken(user.getId());
        user.setCanTakeRole(false);
        userRepository.save(user);

        var refreshTokenValue = createAndSaveRefreshTokenForUser(user);

        return new AuthenticationResponseDTO(tokenUtil.generateToken(user, fingerprint),
            refreshTokenValue);
    }

    @Override
    @Transactional
    public void allowTakingRoleOfAccount(String bearerToken) {
        var email = tokenUtil.extractUsernameFromToken(bearerToken.split(" ")[1]);

        var user = (User) loadUserByUsername(email);
        user.setCanTakeRole(!user.getCanTakeRole());

        userRepository.save(user);
    }

    @Override
    @Transactional
    public void deactivateUser(Integer userId) {
        var userToDeactivate = findOne(userId);
        if (userToDeactivate.getAuthority().getName().equals("ADMIN")) {
            throw new CantEditException("You can't deactivate an admin user.");
        }

        userToDeactivate.setLocked(!userToDeactivate.getLocked());
        userRepository.save(userToDeactivate);

        updateActivationStatusInUserIndex(userToDeactivate);
        tokenUtil.revokeToken(userId);
    }

    @Override
    @Transactional
    public void activateUserAccount(String activationTokenValue) {
        var accountActivation =
            userAccountActivationRepository.findByActivationToken(activationTokenValue)
                .orElseThrow(() -> new NotFoundException("Invalid activation token"));

        var userToActivate = accountActivation.getUser();
        userToActivate.setLocked(false);

        userRepository.save(userToActivate);
        userAccountActivationRepository.delete(accountActivation);

        updateActivationStatusInUserIndex(userToActivate);
    }

    @Override
    @Transactional
    public boolean isNewResearcherCreationAllowed() {
        return allowNewResearcherCreation;
    }

    @Override
    public void changeUserEmail(Integer userId, String newEmail) {
        var user = findOne(userId);

        if (user.isAccountNonLocked()) {
            throw new CantEditException(
                "You have to deactivate user in order to change his email.");
        }

        if (userRepository.findByEmailIncludingDeleted(newEmail.trim()).isPresent()) {
            throw new UserAlreadyExistsException("userWithEmailExistsMessage");
        }

        user.setEmail(newEmail);

        var index = userAccountIndexRepository.findByDatabaseId(userId);
        saveAndNotifyUser(user, index.orElse(new UserAccountIndex()), null);
    }

    @Override
    public void resendUserActivationEmail(Integer userId) {
        var user = findOne(userId);

        if (user.isAccountNonLocked()) {
            throw new CantEditException(
                "Activation email can only be sent to deactivated users.");
        }

        sendActivationEmail(user, null);
    }

    @Override
    @Transactional
    public User registerResearcher(ResearcherRegistrationRequestDTO registrationRequest) {
        return registerResearcher(registrationRequest, false);
    }

    private User registerResearcher(ResearcherRegistrationRequestDTO registrationRequest,
                                    boolean generatedPassword) {
        if (applicationConfigurationRepository.isApplicationInMaintenanceMode()) {
            throw new MaintenanceModeException("maintenanceInProgressMessage");
        }

        validateEmailUniqueness(registrationRequest.getEmail());
        validatePasswordStrength(registrationRequest.getPassword());

        var authority = getResearcherAuthority();
        var person = resolveOrCreatePerson(registrationRequest, null, null);
        var involvement = personService.getLatestResearcherInvolvement(person);

        validateInstitutionClientStatus(registrationRequest.getOrganisationUnitId(),
            registrationRequest.getEmail(), true);

        var newUser = buildUser(
            registrationRequest.getEmail(),
            passwordEncoder.encode(registrationRequest.getPassword()),
            person, involvement, authority,
            registrationRequest.getPreferredLanguageId()
        );

        var personIndex = personService.indexPerson(person);
        personService.savePersonEmploymentHierarchyIds(person, personIndex);

        return saveAndNotifyUser(newUser, new UserAccountIndex(),
            generatedPassword ? registrationRequest.getPassword() : null);
    }

    @Override
    @Transactional
    public User registerResearcherOAuth(
        ResearcherRegistrationRequestDTO registrationRequest,
        OAuth2Provider oAuth2Provider, String identifier) {

        validateEmailUniqueness(registrationRequest.getEmail());

        var authority = getResearcherAuthority();
        var person = resolveOrCreatePerson(registrationRequest, oAuth2Provider, identifier);
        var involvement = personService.getLatestResearcherInvolvement(person);

        validateInstitutionClientStatus(registrationRequest.getOrganisationUnitId(),
            registrationRequest.getEmail(), true);

        char[] generatedPassword = PasswordUtil.generatePassword(30);
        var newUser = buildUser(
            registrationRequest.getEmail(),
            passwordEncoder.encode(new String(generatedPassword)),
            person, involvement, authority,
            registrationRequest.getPreferredLanguageId()
        );

        Arrays.fill(generatedPassword, '\0');
        return saveAndNotifyUser(newUser, new UserAccountIndex(), null);
    }

    @Override
    @Transactional
    public User registerResearcherAdmin(ResearcherRegistrationRequestDTO registrationRequest)
        throws NoSuchAlgorithmException {
        var random = SecureRandom.getInstance("SHA1PRNG");
        var generatedPassword = PasswordUtil.generatePassword(12 + random.nextInt(6));

        registrationRequest.setPassword(new String(generatedPassword));

        return registerResearcher(registrationRequest, true);
    }

    private Authority getResearcherAuthority() {
        return authorityRepository.findByName(UserRole.RESEARCHER.toString())
            .orElseThrow(() -> new NotFoundException("Default authority not initialized."));
    }

    private Person resolveOrCreatePerson(
        ResearcherRegistrationRequestDTO registrationRequest,
        OAuth2Provider oAuth2Provider, String identifier) {

        if (Objects.nonNull(registrationRequest.getPersonId())) {
            if (userRepository.personAlreadyBinded(registrationRequest.getPersonId())) {
                throw new PersonReferenceConstraintViolationException(
                    "personAlreadyHasAccountMessage");
            }

            var person = personService.findOne(registrationRequest.getPersonId());
            if (oAuth2Provider == OAuth2Provider.ORCID) {
                if (!allowNewResearcherCreation && !person.getOrcid().equals(identifier)) {
                    throw new PersonReferenceConstraintViolationException(
                        "Rewriting researcher ORCID upon user registration is disallowed.");
                } else {
                    person.setOrcid(identifier);
                }
            }
            addOrganisationIfMissing(person, registrationRequest.getOrganisationUnitId());
            return person;
        } else if (allowNewResearcherCreation) {
            var basicPersonDTO =
                createBasicPersonDTO(registrationRequest, oAuth2Provider, identifier);

            var person = personService.createPersonWithBasicInfo(basicPersonDTO, true);
            addOrganisationIfMissing(person, registrationRequest.getOrganisationUnitId());
            return person;
        }
        throw new PersonReferenceConstraintViolationException(
            "Creation of new researchers upon user registration is disallowed.");
    }

    private void addOrganisationIfMissing(Person person, Integer organisationUnitId) {
        if (Objects.nonNull(organisationUnitId) &&
            person.getInvolvements().stream().noneMatch(
                i -> Objects.nonNull(i.getOrganisationUnit()) &&
                    i.getOrganisationUnit().getId().equals(organisationUnitId))) {

            var institution = organisationUnitService.findOrganisationUnitById(organisationUnitId);
            var employment = new Employment(
                null, null, ApproveStatus.APPROVED, new HashSet<>(),
                InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                institution, false, new HashSet<>(), new HashSet<>(), new HashSet<>(),
                new HashSet<>(), new HashSet<>(), null, null, new HashSet<>(), null
            );
            person.addInvolvement(employment);
        }
    }

    private User buildUser(
        String email, String encodedPassword,
        Person person, Involvement involvement, Authority authority,
        Integer preferredLanguageId) {

        var language = languageTagService.findOne(preferredLanguageId);

        return new User(
            email.toLowerCase().trim(), encodedPassword, "",
            person.getName().getFirstname(), person.getName().getLastname(), true, false,
            language, language, authority, person,
            Objects.nonNull(involvement) ? involvement.getOrganisationUnit() : null,
            null, UserNotificationPeriod.WEEKLY, true, null
        );
    }

    private User saveAndNotifyUser(User newUser, UserAccountIndex index, String generatedPassword) {
        var savedUser = userRepository.save(newUser);
        userRepository.flush();

        indexUser(savedUser, index);

        sendActivationEmail(savedUser, generatedPassword);

        return savedUser;
    }

    private void sendActivationEmail(User savedUser, String generatedPassword) {
        userAccountActivationRepository.deleteAllByUserId(savedUser.getId());

        var activationToken = new UserAccountActivation(UUID.randomUUID().toString(), savedUser);
        userAccountActivationRepository.save(activationToken);

        var language = savedUser.getPreferredUILanguage().getLanguageTag().toLowerCase();
        var activationLink =
            clientAppAddress + (clientAppAddress.endsWith("/") ? language : "/" + language) +
                "/activate-account/" + activationToken.getActivationToken();

        var subject = messageSource.getMessage(
            "accountActivation.mailSubject",
            new Object[] {},
            Locale.forLanguageTag(language)
        );

        var systemName = BrandingInformationUtil.getSystemName(language);

        var message = messageSource.getMessage(
            StringUtil.valueExists(generatedPassword) ? "accountActivation.mailBodyEmployee" :
                "accountActivation.mailBodyResearcher",
            new Object[] {systemName, activationLink, generatedPassword},
            Locale.forLanguageTag(language)
        );

        message =
            emailUtil.constructBodyWithSignature(message, systemName, language);
        emailUtil.sendSimpleEmail(savedUser.getEmail(), subject, message);
    }

    @Override
    @Transactional
    public User registerInstitutionEmployee(EmployeeRegistrationRequestDTO registrationRequest,
                                            UserRole userRole) throws NoSuchAlgorithmException {
        if (Objects.isNull(registrationRequest.getOrganisationUnitId()) &&
            !ROLES_WITH_OPTIONAL_INSTITUTION.contains(userRole)) {
            throw new IllegalArgumentException("Organisation unit ID cannot be null.");
        }

        var authorityName = userRole.toString();
        return registerUser(
            registrationRequest.getEmail(),
            registrationRequest.getNote(),
            registrationRequest.getName(),
            registrationRequest.getSurname(),
            registrationRequest.getPreferredLanguageId(),
            registrationRequest.getOrganisationUnitId(),
            null, // No commission for institutional employee
            authorityName
        );
    }

    @Override
    @Transactional
    public User registerCommissionUser(CommissionRegistrationRequestDTO registrationRequest)
        throws NoSuchAlgorithmException {
        var authorityName = UserRole.COMMISSION.toString();
        return registerUser(
            registrationRequest.getEmail(),
            registrationRequest.getNote(),
            registrationRequest.getName(),
            "",
            registrationRequest.getPreferredLanguageId(),
            registrationRequest.getOrganisationUnitId(),
            registrationRequest.getCommissionId(),
            authorityName
        );
    }

    private User registerUser(String email, String note, String name, String surname,
                              Integer preferredLanguageId, Integer organisationUnitId,
                              Integer commissionId, String authorityName)
        throws NoSuchAlgorithmException {
        validateEmailUniqueness(email);

        // Users without an institution are not bound to one, so there is no client status or
        // e-mail domain to validate against.
        if (Objects.nonNull(organisationUnitId)) {
            var checkCrisConfig =
                !List.of(UserRole.INSTITUTIONAL_LIBRARIAN.name(), UserRole.HEAD_OF_LIBRARY.name(),
                    UserRole.PROMOTION_REGISTRY_ADMINISTRATOR.name()).contains(authorityName);
            validateInstitutionClientStatus(organisationUnitId, email, checkCrisConfig);
        }

        var authority = authorityRepository.findByName(authorityName)
            .orElseThrow(() -> new NotFoundException("Default authority not initialized."));

        var organisationUnit = Objects.nonNull(organisationUnitId)
            ? organisationUnitService.findOne(organisationUnitId)
            : null;
        var commission =
            (Objects.nonNull(commissionId)) ? commissionRepository.findById(commissionId)
                .orElseThrow(() -> new NotFoundException(
                    "Commission with ID " + commissionId + " does not exist.")) : null;

        var random = SecureRandom.getInstance("SHA1PRNG");
        var generatedPassword = PasswordUtil.generatePassword(12 + random.nextInt(6));

        var newUser = new User(
            email.toLowerCase().trim(),
            passwordEncoder.encode(new String(generatedPassword)),
            note,
            name.trim(),
            surname.trim(),
            true,
            false,
            languageTagService.findOne(preferredLanguageId),
            languageTagService.findOne(preferredLanguageId),
            authority,
            null,
            organisationUnit,
            commission,
            UserNotificationPeriod.WEEKLY,
            true,
            null
        );

        var savedUser = userRepository.save(newUser);
        userRepository.flush();

        indexUser(savedUser, new UserAccountIndex());

        var activationToken = new UserAccountActivation(UUID.randomUUID().toString(), newUser);
        userAccountActivationRepository.save(activationToken);

        var language = savedUser.getPreferredUILanguage().getLanguageTag().toLowerCase();
        String activationLink =
            generateActivationLink(language, activationToken.getActivationToken());

        var subject = messageSource.getMessage(
            "accountActivation.mailSubject",
            new Object[] {},
            Locale.forLanguageTag(language)
        );

        var systemName = BrandingInformationUtil.getSystemName(language);

        var message = messageSource.getMessage(
            "accountActivation.mailBodyEmployee",
            new Object[] {systemName, activationLink, new String(generatedPassword)},
            Locale.forLanguageTag(language)
        );

        message =
            emailUtil.constructBodyWithSignature(message, systemName, language);

        emailUtil.sendSimpleEmail(newUser.getEmail(), subject, message);

        if (newUser.getAuthority().getName().equals(UserRole.COMMISSION.name())) {
            applicationEventPublisher.publishEvent(
                new CommissionInstitutionUpdatedEvent(newUser.getCommission().getId()));
        }

        Arrays.fill(generatedPassword, '\0');
        return savedUser;
    }

    private void validateInstitutionClientStatus(Integer organisationUnitId, String email,
                                                 boolean checkCrisConfig) {
        var specifiedOU = organisationUnitService.findOne(organisationUnitId);
        if ((checkCrisConfig && !specifiedOU.getIsClientInstitutionCris()) ||
            (!checkCrisConfig && !specifiedOU.getIsClientInstitutionDl())) {
            throw new RegistrationException(
                "Institution is not a client. Unable to perform registration.");
        }

        EmailConfiguration configuration;

        if (Objects.isNull(specifiedOU.getEmailConfigurations())) {
            configuration = new EmailConfiguration();
        } else {
            configuration =
                checkCrisConfig ? specifiedOU.getCrisConfig() : specifiedOU.getDlConfig();
        }

        if (Objects.nonNull(configuration.getValidateEmailDomain()) &&
            configuration.getValidateEmailDomain()) {
            validateEmailDomain(email, configuration.getInstitutionEmailDomain(),
                configuration.getAllowSubdomains());
        }
    }

    private String generateActivationLink(String language, String activationToken) {
        return clientAppAddress + (clientAppAddress.endsWith("/") ? language : "/" + language) +
            "/activate-account/" + activationToken;
    }

    private void validateEmailUniqueness(String email) {
        if (userRepository.findByEmailIncludingDeleted(email.trim()).isPresent()) {
            throw new UserAlreadyExistsException("emailInUseMessage");
        }
    }

    private void validateEmailDomain(String email, String domain, Boolean allowSubdomains) {
        if (!EmailDomainChecker.isEmailFromInstitution(email, domain, allowSubdomains)) {
            throw new RegistrationException("emailDomainErrorMessage");
        }
    }

    private void validatePasswordStrength(String password) {
        if (!PasswordUtil.validatePasswordStrength(password)) {
            throw new PasswordException(
                "Weak password, use at least 8 characters, one upper and one lower case, and a number.");
        }
    }

    @Override
    @Transactional
    public AuthenticationResponseDTO updateUser(UserUpdateRequestDTO userUpdateRequest,
                                                Integer userId, String fingerprint) {
        var userToUpdate = findOne(userId);
        var userRole = userToUpdate.getAuthority().getName();

        updateNameAndOrgIfAllowed(userUpdateRequest, userToUpdate, userRole);

        updatePreferredLanguages(userToUpdate, userUpdateRequest);

        if (emailChanged(userToUpdate, userUpdateRequest)) {
            createAndSendEmailUpdateRequest(userToUpdate, userUpdateRequest.getEmail());
        }

        userToUpdate.setUserNotificationPeriod(userUpdateRequest.getNotificationPeriod());
        userToUpdate.setReceiveOnlyNewNotifications(
            userUpdateRequest.getSendOnlyNewNotifications());

        validateNotificationSettings(userToUpdate);

        handlePasswordChange(userToUpdate, userUpdateRequest);

        userRepository.save(userToUpdate);

        updateUserIndex(userToUpdate);
        tokenUtil.revokeToken(userToUpdate.getId());

        var refreshTokenValue = createAndSaveRefreshTokenForUser(userToUpdate);
        return new AuthenticationResponseDTO(
            tokenUtil.generateToken(userToUpdate, fingerprint),
            refreshTokenValue
        );
    }

    private void updateNameAndOrgIfAllowed(UserUpdateRequestDTO dto, User user, String role) {
        if (role.equals(UserRole.INSTITUTIONAL_EDITOR.toString())) {
            user.setFirstname(dto.getFirstname());
            user.setLastName(dto.getLastName());
        } else if (Set.of(
            UserRole.ADMIN.toString(),
            UserRole.COMMISSION.toString(),
            UserRole.VICE_DEAN_FOR_SCIENCE.toString(),
            UserRole.INSTITUTIONAL_LIBRARIAN.toString(),
            UserRole.HEAD_OF_LIBRARY.toString(),
            UserRole.PROMOTION_REGISTRY_ADMINISTRATOR.toString()
        ).contains(role)) {
            user.setFirstname(dto.getFirstname());
            user.setLastName(dto.getLastName());
        }
    }

    private void updatePreferredLanguages(User user, UserUpdateRequestDTO dto) {
        var uiLang = languageTagService.findOne(dto.getPreferredUILanguageTagId());
        var refLang =
            languageTagService.findOne(dto.getPreferredReferenceCataloguingLanguageTagId());
        user.setPreferredUILanguage(uiLang);
        user.setPreferredReferenceCataloguingLanguage(refLang);
    }

    private boolean emailChanged(User user, UserUpdateRequestDTO dto) {
        return !user.getEmail().equals(dto.getEmail());
    }

    private void createAndSendEmailUpdateRequest(User user, String newEmail) {
        var emailUpdateRequest = new EmailUpdateRequest();
        emailUpdateRequest.setEmailUpdateToken(UUID.randomUUID().toString());
        emailUpdateRequest.setNewEmailAddress(newEmail);
        emailUpdateRequest.setUser(user);
        emailUpdateRequestRepository.save(emailUpdateRequest);

        var languageCode = user.getPreferredUILanguage().getLanguageTag().toLowerCase();
        var confirmationLink = clientAppAddress +
            (clientAppAddress.endsWith("/") ? languageCode : "/" + languageCode) +
            "/update-email/" + emailUpdateRequest.getEmailUpdateToken();

        var subject = messageSource.getMessage("emailUpdateRequest.mailSubject", null,
            Locale.forLanguageTag(languageCode));
        var message = messageSource.getMessage("emailUpdateRequest.mailBody",
            new Object[] {confirmationLink}, Locale.forLanguageTag(languageCode));

        message =
            emailUtil.constructBodyWithSignature(message,
                BrandingInformationUtil.getSystemName(languageCode), languageCode);

        emailUtil.sendSimpleEmail(user.getEmail(), subject, message);
    }

    private void validateNotificationSettings(User user) {
        if (!user.getUserNotificationPeriod().equals(UserNotificationPeriod.NEVER) &&
            user.getEmail().isBlank()) {
            throw new IllegalArgumentException(
                "You have to setup username before you can receive email notifications.");
        }
    }

    private void handlePasswordChange(User user, UserUpdateRequestDTO dto) {
        if (!dto.getOldPassword().isEmpty()) {
            if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
                throw new PasswordException("wrongOldPasswordError");
            }
            if (!PasswordUtil.validatePasswordStrength(dto.getNewPassword())) {
                throw new PasswordException("weakPasswordError");
            }
            user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        }
    }

    private void updateUserIndex(User user) {
        var index = userAccountIndexRepository.findByDatabaseId(user.getId())
            .orElse(new UserAccountIndex());
        indexUser(user, index);
    }

    @Override
    @Transactional
    public boolean confirmEmailChange(String emailUpdateToken) {
        var emailUpdateRequest =
            emailUpdateRequestRepository.findByEmailUpdateToken(emailUpdateToken);

        if (emailUpdateRequest.isPresent()) {
            var user = emailUpdateRequest.get().getUser();

            user.setEmail(emailUpdateRequest.get().getNewEmailAddress());
            userRepository.save(user);
            emailUpdateRequestRepository.delete(emailUpdateRequest.get());

            userAccountIndexRepository.findByDatabaseId(user.getId())
                .ifPresent(index -> {
                    index.setEmail(user.getEmail());
                    index.setEmailSortable(index.getEmail());
                    userAccountIndexRepository.save(index);
                });

            return true;
        }

        return false;
    }

    @Override
    @Transactional
    public void initiatePasswordResetProcess(ForgotPasswordRequestDTO forgotPasswordRequest) {
        String userEmail = forgotPasswordRequest.getUserEmail();

        if (passwordResetRequestCacheStore.getIfPresent(userEmail) != null) {
            return;
        }

        passwordResetRequestCacheStore.put(userEmail, (byte) 1);

        try {
            var user = (User) loadUserByUsername(userEmail);
            tokenUtil.revokeToken(user.getId());
            var resetToken = UUID.randomUUID().toString();
            var language = user.getPreferredUILanguage().getLanguageTag().toLowerCase();

            String resetLink =
                clientAppAddress + (clientAppAddress.endsWith("/") ? language : "/" + language) +
                    "/reset-password/" + resetToken;
            String emailSubject = messageSource.getMessage(
                "resetPassword.mailSubject",
                new Object[] {},
                Locale.forLanguageTag(
                    user.getPreferredUILanguage().getLanguageTag().toLowerCase())
            );

            var systemName = BrandingInformationUtil.getSystemName(language);
            var preferredLanguage = user.getPreferredUILanguage().getLanguageTag().toLowerCase();
            String emailBody = messageSource.getMessage(
                "resetPassword.mailBody",
                new Object[] {systemName, resetLink},
                Locale.forLanguageTag(preferredLanguage)
            );

            emailBody =
                emailUtil.constructBodyWithSignature(emailBody, systemName, preferredLanguage);

            emailUtil.sendSimpleEmail(user.getEmail(), emailSubject, emailBody);
            passwordResetTokenRepository.save(new PasswordResetToken(resetToken, user));
        } catch (UsernameNotFoundException ignored) {
        }
    }

    @Override
    @Transactional
    public void resetAccountPassword(ResetPasswordRequestDTO resetPasswordRequest) {
        var resetRequest = passwordResetTokenRepository.findByPasswordResetToken(
                resetPasswordRequest.getResetToken())
            .orElseThrow(() -> new NotFoundException("Invalid password reset token"));

        resetRequest.getUser().setPassword(passwordEncoder.encode(
            resetPasswordRequest.getNewPassword()));
        resetRequest.getUser().setLocked(false);

        userRepository.save(resetRequest.getUser());
        passwordResetTokenRepository.delete(resetRequest);
        updateActivationStatusInUserIndex(resetRequest.getUser());
    }

    @Override
    @Transactional
    public void updateResearcherCurrentOrganisationUnitIfBound(Integer personId) {
        var person = personService.findOne(personId);
        var boundUser = userRepository.findForResearcher(personId);

        if (boundUser.isEmpty()) {
            return;
        }

        var latestInvolvement = personService.getLatestResearcherInvolvement(person);

        var userToUpdate = boundUser.get();
        userToUpdate.setOrganisationUnit(
            Objects.nonNull(latestInvolvement) ? latestInvolvement.getOrganisationUnit() : null);
        userRepository.save(userToUpdate);
        var index = userAccountIndexRepository.findByDatabaseId(userToUpdate.getId())
            .orElse(new UserAccountIndex());
        indexUser(userToUpdate, index);
    }

    @Override
    @Transactional
    public UserResponseDTO getUserFromPerson(Integer personId) {
        var boundUser = userRepository.findForResearcher(personId)
            .orElseThrow(() -> new NotFoundException("personNotBound"));

        return UserConverter.toUserResponseDTO(boundUser);
    }

    @Override
    @Transactional
    public List<Integer> getAccountsWithRoleTakingAllowed() {
        return userRepository.getIdsOfUsersWhoAllowedAccountTakeover();
    }

    @Override
    @Async("reindexExecutor")
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexUsers(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            userAccountIndexRepository.deleteAll();
        }

        FunctionalUtil.performBulkOperation(
            this::findAll,
            Sort.by(Sort.Direction.ASC, "id"),
            (user) -> {
                if (resumeState.isIndexed(user.getId())) {
                    return;
                }

                indexUser(user, new UserAccountIndex());
            }
        );

        return null;
    }

    @Override
    @Transactional
    public List<Commission> findCommissionForOrganisationUnitId(Integer organisationUnitId) {
        return userRepository.findUserCommissionForOrganisationUnit(organisationUnitId);
    }

    @Override
    @Transactional
    public List<User> findAllCommissionUsers() {
        return userRepository.findAllCommissionUsers();
    }

    @Override
    @Transactional
    public List<User> findAllSystemAdminUsers() {
        return userRepository.findAllSystemAdminUsers();
    }

    @Override
    @Transactional
    public List<User> findAllLibrarianUsers() {
        return userRepository.findAllLibrarianUsers();
    }

    @Override
    @Transactional
    public List<User> findInstitutionalEditorUsersForInstitutionId(Integer institutionId) {
        return userRepository.findInstitutionalEditorUsersForInstitutionId(institutionId);
    }

    @Override
    @Transactional
    public void deleteUserAccount(Integer userId) {
        var userToDelete = findOne(userId);

        if (userToDelete.getAuthority().getName().equals(UserRole.ADMIN.name())) {
            throw new CantEditException("You can't delete an admin user.");
        }

        if (userRepository.hasUserAssignedIndicators(userId)) {
            throw new ReferenceConstraintException("userHasAssignedIndicatorsMessage");
        }

        tokenUtil.revokeToken(userId);
        userRepository.deleteAllNotificationsForUser(userId);
        userRepository.deleteAllAccountActivationsForUser(userId);
        userRepository.deleteAllPasswordResetsForUser(userId);
        userRepository.deleteRefreshTokenForUser(userId);

        userToDelete.setPerson(null);
        userToDelete.setLocked(true);
        userToDelete.setDeleted(true);
        userToDelete.setTombstone(LocalDate.now().plusMonths(1));
        userRepository.save(userToDelete);

        userAccountIndexRepository.findByDatabaseId(userId)
            .ifPresent(userAccountIndexRepository::delete);

        if (userToDelete.getAuthority().getName().equals(UserRole.COMMISSION.name())) {
            applicationEventPublisher.publishEvent(
                new CommissionInstitutionUpdatedEvent(userToDelete.getCommission().getId()));
        }
    }

    @Override
    @Transactional
    public void migrateUserAccountData(Integer userToUpdateId,
                                       Integer userToDeleteId) {
        if (Objects.equals(userToUpdateId, userToDeleteId)) {
            throw new ReferenceConstraintException("Can't migrate data to same user.");
        }

        var userToUpdate = findOne(userToUpdateId);
        var userToDelete = findOne(userToDeleteId);

        if ((!userToUpdate.getAuthority().getName().equals(UserRole.COMMISSION.name()) &&
            !userToUpdate.getAuthority().getName().equals(UserRole.RESEARCHER.name())) ||
            !userToUpdate.getAuthority().getName().equals(userToDelete.getAuthority().getName())) {
            throw new ReferenceConstraintException(
                "Only applicable for commission and researcher users.");
        }

        userRepository.migrateEntityIndicatorsToAnotherUser(userToUpdateId, userToDeleteId);
    }

    @Override
    @Transactional
    public boolean generateNewPasswordForUser(Integer userId) {
        var savedUser = findOne(userId);
        tokenUtil.revokeToken(userId);

        SecureRandom random;
        try {
            random = SecureRandom.getInstance("SHA1PRNG");
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e); // should never happen
        }

        var generatedPassword = PasswordUtil.generatePassword(12 + random.nextInt(6));

        var language = savedUser.getPreferredUILanguage().getLanguageTag().toLowerCase();

        var subject = messageSource.getMessage(
            "adminPasswordReset.mailSubject",
            new Object[] {},
            Locale.forLanguageTag(language)
        );

        var systemName = BrandingInformationUtil.getSystemName(language);

        var message = messageSource.getMessage(
            "adminPasswordReset.mailBodyEmployee",
            new Object[] {systemName, new String(generatedPassword)},
            Locale.forLanguageTag(language)
        );

        message =
            emailUtil.constructBodyWithSignature(message, systemName, language);

        var emailIsSent = emailUtil.sendSimpleEmail(savedUser.getEmail(), subject, message);
        try {
            if (emailIsSent.get()) {
                savedUser.setPassword(passwordEncoder.encode(new String(generatedPassword)));
                return true;
            }
        } catch (InterruptedException | ExecutionException ignored) {
            // handled in the code block below
        }

        Arrays.fill(generatedPassword, '\0');
        return false;
    }

    @Override
    @Transactional
    public void logout(String jti) {
        tokenUtil.revokeToken(jti);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    private String createAndSaveRefreshTokenForUser(User user) {
        var refreshTokenValue = UUID.randomUUID().toString();
        var hashedRefreshToken =
            Hashing.sha256().hashString(refreshTokenValue, StandardCharsets.UTF_8).toString();

        refreshTokenRepository.deleteAllByUserId(user.getId());
        refreshTokenRepository.save(new RefreshToken(hashedRefreshToken, user));

        return refreshTokenValue;
    }

    private void indexUserEmployment(UserAccountIndex index, OrganisationUnit employment) {
        var orgUnitNameSr = new StringBuilder();
        var orgUnitNameOther = new StringBuilder();

        if (Objects.nonNull(employment)) {
            multilingualContentService.buildLanguageStrings(orgUnitNameSr, orgUnitNameOther,
                employment.getName(), true);
            index.setOrganisationUnitId(employment.getId());
        }

        StringUtil.removeTrailingDelimiters(orgUnitNameSr, orgUnitNameOther);
        index.setOrganisationUnitNameSr(
            !orgUnitNameSr.isEmpty() ? orgUnitNameSr.toString() : orgUnitNameOther.toString());
        index.setOrganisationUnitNameOther(
            !orgUnitNameOther.isEmpty() ? orgUnitNameOther.toString() : orgUnitNameSr.toString());
    }

    @Transactional(readOnly = true)
    private void indexUser(User user, UserAccountIndex index) {
        index.setDatabaseId(user.getId());

        indexCommonFields(index, user);

        userAccountIndexRepository.save(index);
    }

    private void indexCommonFields(UserAccountIndex index, User user) {
        index.setFullName(user.getFirstname() + " " + user.getLastName());
        index.setFullNameSortable(index.getFullName());
        index.setEmail(user.getEmail());
        index.setEmailSortable(user.getEmail());
        index.setUserRole(user.getAuthority().getName());
        index.setActive(!user.getLocked());
        indexUserEmployment(index, user.getOrganisationUnit());
        index.setOrganisationUnitNameSortableSr(index.getOrganisationUnitNameSr());
        index.setOrganisationUnitNameSortableOther(index.getOrganisationUnitNameOther());
        index.setReceiveOnlyNewNotifications(user.getReceiveOnlyNewNotifications());
    }

    private Query buildSimpleSearchQuery(List<String> tokens, List<UserRole> allowedRoles) {
        return BoolQuery.of(q -> {
            var mustClauses = new ArrayList<Query>();

            for (String token : tokens) {
                var cleanedToken = token.replace("\\\"", "");
                var perTokenShould = new ArrayList<Query>();

                if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                    perTokenShould.add(MatchPhraseQuery.of(
                            mq -> mq.field("org_unit_name_sr").query(cleanedToken))
                        ._toQuery());
                    perTokenShould.add(MatchPhraseQuery.of(
                            mq -> mq.field("org_unit_name_other").query(cleanedToken))
                        ._toQuery());
                } else {
                    if (token.endsWith("\\*") || token.endsWith(".")) {
                        var wildcard = token.replace("\\*", "").replace(".", "");
                        perTokenShould.add(WildcardQuery.of(
                                m -> m.field("full_name")
                                    .value(StringUtil.performSimpleLatinPreprocessing(wildcard) + "*")
                                    .caseInsensitive(true))
                            ._toQuery());
                    } else {
                        perTokenShould.add(WildcardQuery.of(
                                m -> m.field("full_name")
                                    .value(StringUtil.performSimpleLatinPreprocessing(token) + "*")
                                    .caseInsensitive(true))
                            ._toQuery());
                    }

                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("email").query(token).boost(0.7f))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("org_unit_name_sr").query(token).boost(0.5f))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("org_unit_name_other").query(token).boost(0.5f))._toQuery());
                    perTokenShould.add(MatchQuery.of(
                        m -> m.field("user_role").query(token))._toQuery());
                }

                mustClauses.add(BoolQuery.of(b -> b.should(perTokenShould))._toQuery());
            }

            // Add allowedRoles as a filter
            if (Objects.nonNull(allowedRoles) && !allowedRoles.isEmpty()) {
                mustClauses.add(TermsQuery.of(t -> t
                    .field("user_role")
                    .terms(v -> v.value(
                        allowedRoles.stream()
                            .map(String::valueOf)
                            .map(FieldValue::of)
                            .toList()))
                )._toQuery());
            }

            return q.must(mustClauses);
        })._toQuery();
    }

    private void updateActivationStatusInUserIndex(User user) {
        userAccountIndexRepository.findByDatabaseId(user.getId()).ifPresent(index -> {
            index.setActive(!user.getLocked());
            userAccountIndexRepository.save(index);
        });
    }

    @Scheduled(cron = "0 */10 * ? * *") // every ten minutes
    @Transactional
    public void cleanupLongLivedRefreshTokens() {
        var now = new Date();
        var twentyMinutesAgo = new Date(now.getTime() - (20 * 60 * 1000));

        // Use batch delete with query to avoid loading entities
        refreshTokenRepository.deleteAllByCreateDateBefore(twentyMinutesAgo);
    }

    @Scheduled(cron = "0 0 0 * * *") // every day at midnight
    @Transactional
    public void cleanupLongLivedAccountActivationTokens() {
        var now = new Date();
        var sevenDaysAgo = new Date(now.getTime() - (7 * 24 * 60 * 60 * 1000));

        userAccountActivationRepository.deleteAllByCreateDateBefore(sevenDaysAgo);
    }

    @Scheduled(cron = "0 0 0 * * *") // every day at midnight
    @Transactional
    public void cleanupLongLivedPasswordResetTokens() {
        var now = new Date();
        var sevenDaysAgo = new Date(now.getTime() - (7 * 24 * 60 * 60 * 1000));

        passwordResetTokenRepository.deleteAllByCreateDateBefore(sevenDaysAgo);
    }

    @Scheduled(cron = "0 */5 * * * *") // every 5 minutes
    @Transactional
    public void cleanupExpiredTokens() {
        tokenUtil.cleanupExpiredTokens();
    }

    @Scheduled(cron = "0 30 0 * * *") // every day at 00:30
    @Transactional
    public void cleanupDeletedUsers() {
        userRepository.deleteAllThatExpireOnDate(LocalDate.now());
    }
}
