import {
  Alert,
  Card,
  CardBody,
  EmptyState,
  EmptyStateBody,
  EmptyStateHeader,
  EmptyStateIcon,
  PageSection,
} from "@patternfly/react-core";
import { CubesIcon } from "@patternfly/react-icons";
import { useTranslation } from "react-i18next";
import { ViewHeader } from "../../components/view-header/ViewHeader";

type PlaceholderPageProps = {
  /** Message key of the page title. */
  titleKey: string;
};

/** Stand-in page until the card that builds the section replaces it. */
export const PlaceholderPage = ({ titleKey }: PlaceholderPageProps) => {
  const { t } = useTranslation();
  return (
    <>
      <ViewHeader titleKey={titleKey} subKey="lockhead.placeholder.subtitle" />
      <PageSection>
        <Alert
          variant="info"
          isInline
          title={t("lockhead.placeholder.notice")}
          className="pf-v5-u-mb-md"
          data-testid="lockhead-placeholder-notice"
        />
        <Card>
          <CardBody>
            <EmptyState data-testid="lockhead-placeholder">
              <EmptyStateHeader
                titleText={t("lockhead.placeholder.title")}
                icon={<EmptyStateIcon icon={CubesIcon} />}
                headingLevel="h2"
              />
              <EmptyStateBody>{t("lockhead.placeholder.body")}</EmptyStateBody>
            </EmptyState>
          </CardBody>
        </Card>
      </PageSection>
    </>
  );
};
