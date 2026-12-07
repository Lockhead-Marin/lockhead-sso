package org.keycloak.lockhead.governance;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import jakarta.ws.rs.NotFoundException;

import org.keycloak.lockhead.governance.jpa.ApprovalRequestEntity;
import org.keycloak.lockhead.governance.jpa.ApprovalRequestStore;
import org.keycloak.lockhead.governance.jpa.JpaApprovalRequestStore;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.models.UserModel;
import org.keycloak.util.JsonSerialization;

/**
 * Core two-person approval lifecycle service (LH-009, LH-D06, FR-SSO-08.05, FR-SSO-10.05).
 * <ul>
 * <li>Requests start in {@code pending} and expire after 72 hours ({@link #EXPIRATION_DURATION}).</li>
 * <li>The approver or rejecter must be a different user from the requester ({@code approver != requester});
 * self-approval returns 403 Forbidden ({@link GovernanceProblem#selfApproval(String)}).</li>
 * <li>Approving re-validates the diff via {@link ApprovalKindHandler#validate} at apply time, transitions
 * {@code pending -> approved -> applied}, and runs {@link ApprovalKindHandler#apply} inside
 * {@link ApprovalExecution}.</li>
 * </ul>
 */
public final class ApprovalService {

    public static final Duration EXPIRATION_DURATION = Duration.ofHours(72);
    public static final long EXPIRATION_MILLIS = EXPIRATION_DURATION.toMillis();

    private final KeycloakSession session;
    private final RealmModel realm;
    private final ApprovalRequestStore store;
    private final ApprovalKindRegistry registry;
    private final Clock clock;
    private final ApprovalEmail.Sender emailSender;

    public ApprovalService(KeycloakSession session, RealmModel realm, ApprovalRequestStore store,
            ApprovalKindRegistry registry, Clock clock, ApprovalEmail.Sender emailSender) {
        this.session = session;
        this.realm = Objects.requireNonNull(realm, "realm");
        this.store = Objects.requireNonNull(store, "store");
        this.registry = Objects.requireNonNull(registry, "registry");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.emailSender = Objects.requireNonNull(emailSender, "emailSender");
    }

    public static ApprovalService forRealm(KeycloakSession session, RealmModel realm) {
        return new ApprovalService(
                session,
                realm,
                new JpaApprovalRequestStore(session),
                ApprovalKindRegistry.shared(),
                GovernanceTime.serverClock(),
                ApprovalEmail::send);
    }

    /**
     * Validates and stores a new {@code pending} approval request.
     */
    public ApprovalRequestEntity submit(UserModel requester, String kind, String target, Map<String, Object> diff,
            String reason) {
        if (requester == null || requester.getId() == null) {
            throw GovernanceProblem.forbidden("Caller identity is required");
        }
        String normalizedKind = ApprovalKind.normalize(kind);
        ApprovalKindHandler handler = registry.require(normalizedKind);
        if (target == null || target.isBlank()) {
            throw GovernanceProblem.invalid("target", "target is required");
        }
        if (diff == null || diff.isEmpty()) {
            throw GovernanceProblem.invalid("diff", "diff must not be empty");
        }
        String trimmedTarget = target.strip();
        handler.validate(session, realm, trimmedTarget, diff);

        long now = clock.millis();
        ApprovalRequestEntity entity = new ApprovalRequestEntity();
        entity.setId(UUID.randomUUID().toString());
        entity.setRealmId(realm.getId());
        entity.setKind(normalizedKind);
        entity.setTarget(trimmedTarget);
        entity.setDiffJson(writeJson(diff));
        entity.setRequestedBy(requester.getId());
        entity.setRequestedByUsername(requester.getUsername());
        entity.setRequestedAt(now);
        entity.setRequestReason(blankToNull(reason));
        entity.setStatus(ApprovalStatus.PENDING.value());
        entity.setExpiresAt(now + EXPIRATION_MILLIS);

        ApprovalRequestEntity saved = store.save(entity);
        emailSender.notify(session, realm, saved, "submitted");
        return saved;
    }

    /**
     * Approves a pending request, re-validates its diff, and applies the change.
     */
    public ApprovalRequestEntity approve(UserModel approver, String id, String note) {
        String cleanNote = requireDecisionNote(note);
        ApprovalRequestEntity entity = getOrThrow(id);
        ensurePendingAndUnexpired(entity);
        ensureDistinctApprover(approver, entity);

        ApprovalKindHandler handler = registry.require(entity.getKind());
        Map<String, Object> diff = readJson(entity.getDiffJson());

        // Re-validate the diff at apply time; convert any validation failure to a 409 re-validation problem if needed.
        handler.validate(session, realm, entity.getTarget(), diff);

        long now = clock.millis();
        entity.setStatus(ApprovalStatus.APPROVED.value());
        entity.setDecidedBy(approver.getId());
        entity.setDecidedByUsername(approver.getUsername());
        entity.setDecidedAt(now);
        entity.setDecisionNote(cleanNote);
        store.save(entity);

        ApprovalExecution.runWithApproval(session, () -> handler.apply(session, realm, entity, diff));

        entity.setStatus(ApprovalStatus.APPLIED.value());
        entity.setAppliedAt(now);
        ApprovalRequestEntity saved = store.save(entity);
        emailSender.notify(session, realm, saved, "approved");
        return saved;
    }

    /**
     * Rejects a pending request with a mandatory note.
     */
    public ApprovalRequestEntity reject(UserModel approver, String id, String note) {
        String cleanNote = requireDecisionNote(note);
        ApprovalRequestEntity entity = getOrThrow(id);
        ensurePendingAndUnexpired(entity);
        ensureDistinctApprover(approver, entity);

        long now = clock.millis();
        entity.setStatus(ApprovalStatus.REJECTED.value());
        entity.setDecidedBy(approver.getId());
        entity.setDecidedByUsername(approver.getUsername());
        entity.setDecidedAt(now);
        entity.setDecisionNote(cleanNote);

        ApprovalRequestEntity saved = store.save(entity);
        emailSender.notify(session, realm, saved, "rejected");
        return saved;
    }

    public ApprovalRequestEntity get(String id) {
        ApprovalRequestEntity entity = getOrThrow(id);
        expireIfPastDeadline(entity);
        return entity;
    }

    public List<ApprovalRequestEntity> list(String status, String kind, String target, int first, int max) {
        store.expirePendingBefore(realm.getId(), clock.millis());
        String normalizedStatus = status == null || status.isBlank() ? null : ApprovalStatus.parse(status).value();
        String normalizedKind = kind == null || kind.isBlank() ? null : registry.require(kind).kind();
        String trimmedTarget = blankToNull(target);
        return store.list(realm.getId(), normalizedStatus, normalizedKind, trimmedTarget, first, max);
    }

    public long count(String status, String kind, String target) {
        store.expirePendingBefore(realm.getId(), clock.millis());
        String normalizedStatus = status == null || status.isBlank() ? null : ApprovalStatus.parse(status).value();
        String normalizedKind = kind == null || kind.isBlank() ? null : registry.require(kind).kind();
        String trimmedTarget = blankToNull(target);
        return store.count(realm.getId(), normalizedStatus, normalizedKind, trimmedTarget);
    }

    private ApprovalRequestEntity getOrThrow(String id) {
        if (id == null || id.isBlank()) {
            throw new NotFoundException("Approval request not found");
        }
        ApprovalRequestEntity entity = store.findById(realm.getId(), id.strip());
        if (entity == null) {
            throw new NotFoundException("Approval request not found");
        }
        return entity;
    }

    private void ensurePendingAndUnexpired(ApprovalRequestEntity entity) {
        if (expireIfPastDeadline(entity)) {
            throw GovernanceProblem.expired("Approval request " + entity.getId() + " has expired");
        }
        if (!ApprovalStatus.PENDING.value().equals(entity.getStatus())) {
            throw GovernanceProblem.conflict(
                    "Approval request " + entity.getId() + " is already " + entity.getStatus());
        }
    }

    private boolean expireIfPastDeadline(ApprovalRequestEntity entity) {
        if (ApprovalStatus.PENDING.value().equals(entity.getStatus()) && clock.millis() >= entity.getExpiresAt()) {
            entity.setStatus(ApprovalStatus.EXPIRED.value());
            store.save(entity);
            return true;
        }
        return ApprovalStatus.EXPIRED.value().equals(entity.getStatus());
    }

    private static void ensureDistinctApprover(UserModel approver, ApprovalRequestEntity entity) {
        if (approver == null || approver.getId() == null) {
            throw GovernanceProblem.forbidden("Approver identity is required");
        }
        if (approver.getId().equals(entity.getRequestedBy())
                || (approver.getUsername() != null
                        && approver.getUsername().equalsIgnoreCase(entity.getRequestedByUsername()))) {
            throw GovernanceProblem.selfApproval("The requester cannot approve or reject their own request");
        }
    }

    public static String requireDecisionNote(String note) {
        if (note == null || note.isBlank()) {
            throw GovernanceProblem.invalid("note", "A decision note is required");
        }
        return note.strip();
    }

    public static String writeJson(Map<String, Object> diff) {
        try {
            return JsonSerialization.writeValueAsString(diff);
        } catch (IOException e) {
            throw GovernanceProblem.invalid("diff", "diff could not be serialized as JSON");
        }
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> readJson(String json) {
        if (json == null || json.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> map = JsonSerialization.readValue(json, Map.class);
            return map == null ? Map.of() : new LinkedHashMap<>(map);
        } catch (IOException e) {
            throw GovernanceProblem.invalid("diff", "Stored diff JSON is invalid");
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
