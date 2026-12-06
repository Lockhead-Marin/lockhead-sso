import {
  EmptyState,
  EmptyStateBody,
  EmptyStateHeader,
  PageSection,
} from "@patternfly/react-core";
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
      <ViewHeader titleKey={titleKey} />
      <PageSection variant="light">
        <EmptyState data-testid="lockhead-placeholder">
          <EmptyStateHeader
            titleText={t("lockhead.placeholder.title")}
            headingLevel="h2"
          />
          <EmptyStateBody>{t("lockhead.placeholder.body")}</EmptyStateBody>
        </EmptyState>
      </PageSection>
    </>
  );
};
