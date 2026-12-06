import {
  Alert,
  ClipboardCopy,
  FormGroup,
  Stack,
  StackItem,
} from "@patternfly/react-core";
import { useTranslation } from "react-i18next";

export type OneTimeSecretProps = {
  /** The secret value; the caller must drop it once this component unmounts. */
  secret: string;
  /** Message key of the field label. */
  labelKey?: string;
};

/**
 * Shows a secret once with a copy button (common rule 3, LH-D07).
 * Keep the secret only in the state of the dialog or wizard step that shows it;
 * never store it or fetch it again.
 */
export const OneTimeSecret = ({
  secret,
  labelKey = "lockhead.secret.label",
}: OneTimeSecretProps) => {
  const { t } = useTranslation();
  return (
    <Stack hasGutter>
      <StackItem>
        <Alert
          variant="warning"
          isInline
          title={t("lockhead.secret.showOnce")}
        />
      </StackItem>
      <StackItem>
        <FormGroup label={t(labelKey)} fieldId="lockhead-one-time-secret">
          <ClipboardCopy
            id="lockhead-one-time-secret"
            data-testid="lockhead-one-time-secret"
            isReadOnly
            hoverTip={t("lockhead.secret.copy")}
            clickTip={t("lockhead.secret.copied")}
          >
            {secret}
          </ClipboardCopy>
        </FormGroup>
      </StackItem>
    </Stack>
  );
};
