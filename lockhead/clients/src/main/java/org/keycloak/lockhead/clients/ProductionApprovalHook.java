package org.keycloak.lockhead.clients;

import java.time.Instant;
import java.util.UUID;

import org.keycloak.models.ClientModel;

/**
 * Hook for two-person approval of production client creation and updates (FR-SSO-08.05, LH-D06, LH-009).
 * <p>
 * When a client targets {@code environment=production}, creating or updating it queues a pending approval request
 * ({@code client_create} or {@code client_update}) and places the client in {@code pending_production} state unless an
 * {@code iam.approver} distinct from the requester approves it.
 */
public interface ProductionApprovalHook {

    record ApprovalTicket(String requestId, String kind, String status, String requestedBy, Instant requestedAt) {
    }

    ApprovalTicket onProductionCreate(ClientModel client, ClientRegistrationRequest request, String requester,
            Instant now);

    ApprovalTicket onProductionUpdate(ClientModel client, ClientRegistrationRequest request, String requester,
            Instant now);

    /**
     * Default implementation storing the approval ticket metadata on the client attributes so that {@code lockhead/clients}
     * works standalone and integrates with {@code lockhead/governance} (LH-009).
     */
    ProductionApprovalHook DEFAULT = new ProductionApprovalHook() {
        @Override
        public ApprovalTicket onProductionCreate(ClientModel client, ClientRegistrationRequest request,
                String requester, Instant now) {
            return recordTicket(client, ClientAttributes.APPROVAL_KIND_CLIENT_CREATE, requester, now);
        }

        @Override
        public ApprovalTicket onProductionUpdate(ClientModel client, ClientRegistrationRequest request,
                String requester, Instant now) {
            return recordTicket(client, ClientAttributes.APPROVAL_KIND_CLIENT_UPDATE, requester, now);
        }

        private ApprovalTicket recordTicket(ClientModel client, String kind, String requester, Instant now) {
            String requestId = UUID.randomUUID().toString();
            String actor = requester == null || requester.isBlank() ? "unknown" : requester.strip();
            client.setAttribute(ClientAttributes.STATE, ClientState.PENDING_PRODUCTION.value());
            client.setAttribute(ClientAttributes.APPROVAL_REQUEST_ID, requestId);
            client.setAttribute(ClientAttributes.APPROVAL_KIND, kind);
            client.setAttribute(ClientAttributes.APPROVAL_STATUS, "pending");
            client.setAttribute(ClientAttributes.APPROVAL_REQUESTED_BY, actor);
            client.setAttribute(ClientAttributes.APPROVAL_REQUESTED_AT, now.toString());
            return new ApprovalTicket(requestId, kind, "pending", actor, now);
        }
    };
}
