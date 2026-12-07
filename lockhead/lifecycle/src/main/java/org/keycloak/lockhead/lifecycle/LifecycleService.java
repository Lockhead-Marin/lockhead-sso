package org.keycloak.lockhead.lifecycle;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import org.keycloak.models.GroupModel;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.models.credential.OTPCredentialModel;
import org.keycloak.models.credential.PasswordCredentialModel;
import org.keycloak.models.credential.RecoveryAuthnCodesCredentialModel;
import org.keycloak.models.credential.WebAuthnCredentialModel;
import org.keycloak.models.utils.KeycloakModelUtils;

import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ACCOUNT_TYPE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ARCHIVED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DISABLED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.DISABLED_REASON;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.EXPIRES_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.JOB_TITLE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.JUSTIFICATION;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_AT;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.LOCKED_REASON;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.ORG_UNIT_CODE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.PHONE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SOURCE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SOURCE_MANUAL;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_EMPLOYEE_ID;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_MISSING_SINCE;
import static org.keycloak.lockhead.lifecycle.LifecycleAttributes.SPONSOR_REMINDED_FOR;

/**
 * Manual account creation and rehire (FR-SSO-06.01, 06.02, 06.07, 06.11, rehire).
 */
public class LifecycleService {

    /** Creates the user from its username and profile attributes; the server implementation applies the user profile. */
    @FunctionalInterface
    public interface UserCreator {
        UserModel create(KeycloakSession session, RealmModel realm, String username, Map<String, List<String>> attributes);
    }

    /** Sends the activation link to {@code recipient}; returns whether it was sent. */
    @FunctionalInterface
    public interface Mailer {
        boolean sendActivation(KeycloakSession session, RealmModel realm, UserModel user, UserModel recipient);
    }

    /** Required actions of a new or rehired account: set a password and enrol TOTP (contractors' minimum, MH-21). */
    public static final List<String> ACTIVATION_ACTIONS = List.of(UserModel.RequiredAction.UPDATE_PASSWORD.name(),
            UserModel.RequiredAction.CONFIGURE_TOTP.name());

    /** Credentials removed on rehire, forcing password and MFA re-enrolment. */
    public static final List<String> RESET_CREDENTIAL_TYPES = List.of(PasswordCredentialModel.TYPE,
            OTPCredentialModel.TYPE, WebAuthnCredentialModel.TYPE_TWOFACTOR, WebAuthnCredentialModel.TYPE_PASSWORDLESS,
            RecoveryAuthnCodesCredentialModel.TYPE);

    public record Created(UserModel user, boolean activationEmailSent) {
    }

    private final KeycloakSession session;
    private final RealmModel realm;
    private final Clock clock;
    private final UserCreator creator;
    private final Mailer mailer;

    public LifecycleService(KeycloakSession session, RealmModel realm, Clock clock, UserCreator creator,
            Mailer mailer) {
        this.session = session;
        this.realm = realm;
        this.clock = clock;
        this.creator = creator;
        this.mailer = mailer;
    }

    public Created create(CreateUserRequest request) {
        ZoneId zone = LifecycleTime.zone(realm);
        AccountRules.Checked checked = AccountRules.check(request, LifecycleTime.today(clock, zone));
        AccountType type = checked.type();
        String employeeId = request.employeeId.strip();
        String email = request.email.strip().toLowerCase();
        String phone = AccountRules.isBlank(request.phone) ? null : request.phone.strip();

        UserModel owner = null;
        String orgUnitCode;
        String username;
        if (type == AccountType.PRIVILEGED) {
            owner = findPerson(employeeId).filter(UserModel::isEnabled)
                    .orElseThrow(() -> LifecycleProblem.invalid(EMPLOYEE_ID,
                            "A privileged account must be linked to the employee_id of an enabled account"));
            if (findPrivileged(employeeId).isPresent()) {
                throw LifecycleProblem.duplicate(EMPLOYEE_ID,
                        "employee_id " + employeeId + " already has a privileged account");
            }
            orgUnitCode = AccountRules.isBlank(request.orgUnitCode) ? owner.getFirstAttribute(ORG_UNIT_CODE)
                    : request.orgUnitCode.strip();
            username = UsernameGenerator.privileged(owner.getUsername(), this::usernameTaken);
        } else {
            if (findPerson(employeeId).isPresent()) {
                throw LifecycleProblem.duplicate(EMPLOYEE_ID, "employee_id " + employeeId + " is already used");
            }
            if (session.users().getUserByEmail(realm, email) != null) {
                throw LifecycleProblem.duplicate("email", "email " + email + " is already used");
            }
            orgUnitCode = request.orgUnitCode.strip();
            username = UsernameGenerator.generate(realm.getAttribute(UsernameGenerator.REALM_ATTRIBUTE),
                    request.firstName, request.lastName, employeeId, this::usernameTaken);
        }
        if (phone != null && type != AccountType.PRIVILEGED
                && session.users().searchForUserByUserAttributeStream(realm, PHONE, phone).findAny().isPresent()) {
            throw LifecycleProblem.duplicate(PHONE, "phone " + phone + " is already used");
        }

        GroupModel unit = orgUnit(orgUnitCode).orElseThrow(
                () -> LifecycleProblem.invalid(ORG_UNIT_CODE, "No org unit with code " + orgUnitCode));
        List<GroupModel> functionalGroups = new ArrayList<>();
        for (String path : request.groups == null ? List.<String>of() : request.groups) {
            GroupModel group = KeycloakModelUtils.findGroupByPath(session, realm, path);
            if (group == null) {
                throw LifecycleProblem.invalid("groups", "No group " + path);
            }
            functionalGroups.add(group);
        }
        if (type.fixedTerm()) {
            checkSponsor(request.sponsorEmployeeId.strip(), unit);
        }

        Map<String, List<String>> attributes = new HashMap<>();
        attributes.put(UserModel.FIRST_NAME, List.of(request.firstName.strip()));
        attributes.put(UserModel.LAST_NAME, List.of(request.lastName.strip()));
        if (type != AccountType.PRIVILEGED) {
            attributes.put(UserModel.EMAIL, List.of(email));
        }
        attributes.put(EMPLOYEE_ID, List.of(employeeId));
        attributes.put(ORG_UNIT_CODE, List.of(orgUnitCode));
        attributes.put(ACCOUNT_TYPE, List.of(type.value()));
        attributes.put(SOURCE, List.of(SOURCE_MANUAL));
        if (!AccountRules.isBlank(request.jobTitle)) {
            attributes.put(JOB_TITLE, List.of(request.jobTitle.strip()));
        }
        if (phone != null) {
            attributes.put(PHONE, List.of(phone));
        }
        if (checked.expiresAt() != null) {
            attributes.put(EXPIRES_AT, List.of(checked.expiresAt().toString()));
        }
        if (type.fixedTerm()) {
            attributes.put(SPONSOR_EMPLOYEE_ID, List.of(request.sponsorEmployeeId.strip()));
        }

        UserModel user = creator.create(session, realm, username, attributes);
        user.setEnabled(true);
        user.setEmailVerified(false);
        user.setSingleAttribute(JUSTIFICATION, request.justification.strip());
        ACTIVATION_ACTIONS.forEach(user::addRequiredAction);
        user.joinGroup(unit);
        functionalGroups.forEach(user::joinGroup);

        boolean sent = mailer.sendActivation(session, realm, user, owner == null ? user : owner);
        return new Created(user, sent);
    }

    /**
     * Rehire: enables a disabled or archived account, clears lifecycle state, removes passwords and MFA credentials
     * so the user enrols again, and sends a new activation link.
     */
    public boolean reactivate(UserModel user, String expiresAt, String sponsorEmployeeId) {
        if (user.isEnabled() && user.getFirstAttribute(ARCHIVED_AT) == null) {
            throw LifecycleProblem.conflict("Only disabled or archived accounts can be reactivated");
        }
        AccountType type = AccountType.of(user.getFirstAttribute(ACCOUNT_TYPE)).orElse(AccountType.EMPLOYEE);
        ZoneId zone = LifecycleTime.zone(realm);
        LocalDate today = LifecycleTime.today(clock, zone);
        if (!AccountRules.isBlank(sponsorEmployeeId)) {
            user.setSingleAttribute(SPONSOR_EMPLOYEE_ID, sponsorEmployeeId.strip());
        }
        if (!AccountRules.isBlank(expiresAt)) {
            user.setSingleAttribute(EXPIRES_AT, AccountRules.parse(expiresAt, EXPIRES_AT).toString());
        }
        String expires = user.getFirstAttribute(EXPIRES_AT);
        LocalDate expiryDate = expires == null ? null : AccountRules.parse(expires, EXPIRES_AT);
        if (type.fixedTerm()) {
            if (expiryDate == null || expiryDate.isBefore(today) || expiryDate.isAfter(today.plusDays(type.maxDays()))) {
                throw LifecycleProblem.invalid(EXPIRES_AT, "A new expires_at within " + type.maxDays()
                        + " days is required to reactivate a " + type.value() + " account");
            }
            String sponsor = user.getFirstAttribute(SPONSOR_EMPLOYEE_ID);
            if (sponsor == null || findPerson(sponsor).filter(UserModel::isEnabled).isEmpty()) {
                throw LifecycleProblem.invalid(SPONSOR_EMPLOYEE_ID, "An enabled sponsor is required");
            }
        } else if (expiryDate != null && expiryDate.isBefore(today)) {
            user.removeAttribute(EXPIRES_AT);
        }

        for (String attribute : List.of(DISABLED_AT, DISABLED_REASON, ARCHIVED_AT, LOCKED_AT, LOCKED_REASON,
                SPONSOR_MISSING_SINCE, SPONSOR_REMINDED_FOR)) {
            user.removeAttribute(attribute);
        }
        RESET_CREDENTIAL_TYPES.forEach(credentialType -> user.credentialManager()
                .getStoredCredentialsByTypeStream(credentialType).toList()
                .forEach(credential -> user.credentialManager().removeStoredCredentialById(credential.getId())));
        ACTIVATION_ACTIONS.forEach(user::addRequiredAction);
        user.setEnabled(true);

        UserModel recipient = user;
        if (type == AccountType.PRIVILEGED) {
            recipient = findPerson(user.getFirstAttribute(EMPLOYEE_ID)).orElse(null);
        }
        return mailer.sendActivation(session, realm, user, recipient);
    }

    /** The non-privileged account with this {@code employee_id}. */
    public Optional<UserModel> findPerson(String employeeId) {
        return byEmployeeId(employeeId).filter(u -> !isPrivileged(u)).findFirst();
    }

    public Optional<UserModel> findPrivileged(String employeeId) {
        return byEmployeeId(employeeId).filter(LifecycleService::isPrivileged).findFirst();
    }

    private Stream<UserModel> byEmployeeId(String employeeId) {
        if (employeeId == null || employeeId.isBlank()) {
            return Stream.empty();
        }
        return session.users().searchForUserByUserAttributeStream(realm, EMPLOYEE_ID, employeeId.strip());
    }

    static boolean isPrivileged(UserModel user) {
        return AccountType.PRIVILEGED.value().equals(user.getFirstAttribute(ACCOUNT_TYPE));
    }

    /** The {@code /org/...} group whose {@code org_unit_code} attribute is {@code code}. */
    public Optional<GroupModel> orgUnit(String code) {
        if (code == null || code.isBlank()) {
            return Optional.empty();
        }
        return session.groups().searchGroupsByAttributes(realm, Map.of(ORG_UNIT_CODE, code), 0, 2).findFirst();
    }

    /** The sponsor must be an enabled employee of the unit or a unit above it (MH-21). */
    private void checkSponsor(String sponsorEmployeeId, GroupModel unit) {
        UserModel sponsor = findPerson(sponsorEmployeeId)
                .filter(UserModel::isEnabled)
                .filter(u -> AccountType.EMPLOYEE.value().equals(u.getFirstAttribute(ACCOUNT_TYPE)))
                .orElseThrow(() -> LifecycleProblem.invalid(SPONSOR_EMPLOYEE_ID,
                        "The sponsor must be an enabled employee"));
        Set<String> unitAndAbove = new LinkedHashSet<>();
        for (GroupModel g = unit; g != null; g = g.getParent()) {
            unitAndAbove.add(g.getId());
        }
        Optional<GroupModel> sponsorUnit = orgUnit(sponsor.getFirstAttribute(ORG_UNIT_CODE));
        if (sponsorUnit.isEmpty() || !unitAndAbove.contains(sponsorUnit.get().getId())) {
            throw LifecycleProblem.invalid(SPONSOR_EMPLOYEE_ID,
                    "The sponsor must belong to the chosen org unit or a unit above it");
        }
    }

    private boolean usernameTaken(String username) {
        return session.users().getUserByUsername(realm, username) != null;
    }
}
