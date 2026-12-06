import {
  ButtonVariant,
  Form,
  FormGroup,
  TextArea,
} from "@patternfly/react-core";
import { useState } from "react";
import { useTranslation } from "react-i18next";
import { ConfirmDialogModal } from "../../components/confirm-dialog/ConfirmDialog";

export type ReasonDialogProps = {
  open: boolean;
  toggleDialog: () => void;
  titleKey: string;
  /** Message key of the explanation shown above the reason field. */
  messageKey?: string;
  continueButtonLabel?: string;
  continueButtonVariant?: ButtonVariant;
  onConfirm: (reason: string) => void;
};

/**
 * Confirmation for destructive or other-user actions (lock, force logout,
 * revoke secret, disable): the reason is mandatory (common rule 2).
 */
export const ReasonDialog = ({
  open,
  toggleDialog,
  titleKey,
  messageKey,
  continueButtonLabel = "lockhead.reason.confirm",
  continueButtonVariant = ButtonVariant.danger,
  onConfirm,
}: ReasonDialogProps) => {
  const { t } = useTranslation();
  const [reason, setReason] = useState("");
  const trimmed = reason.trim();

  const close = () => {
    setReason("");
    toggleDialog();
  };

  return (
    <ConfirmDialogModal
      open={open}
      toggleDialog={close}
      titleKey={titleKey}
      continueButtonLabel={continueButtonLabel}
      continueButtonVariant={continueButtonVariant}
      confirmButtonDisabled={trimmed === ""}
      onConfirm={() => onConfirm(trimmed)}
    >
      {messageKey && <p className="pf-v5-u-mb-md">{t(messageKey)}</p>}
      <Form onSubmit={(event) => event.preventDefault()}>
        <FormGroup
          label={t("lockhead.reason.label")}
          fieldId="lockhead-reason"
          isRequired
        >
          <TextArea
            id="lockhead-reason"
            data-testid="lockhead-reason"
            value={reason}
            onChange={(_event, value) => setReason(value)}
            isRequired
            autoFocus
            resizeOrientation="vertical"
          />
        </FormGroup>
      </Form>
    </ConfirmDialogModal>
  );
};
