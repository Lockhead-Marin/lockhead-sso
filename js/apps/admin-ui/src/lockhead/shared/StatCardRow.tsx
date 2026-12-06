import {
  Card,
  CardBody,
  CardTitle,
  Gallery,
  Skeleton,
} from "@patternfly/react-core";
import { useTranslation } from "react-i18next";

export type StatCard = {
  id: string;
  /** Message key of the card label. */
  labelKey: string;
  /** Undefined while loading. */
  value?: number | string;
};

type StatCardRowProps = { stats: StatCard[] };

/** Row of summary numbers above a list page (SRS §6.1: title, stat cards, filters, table). */
export const StatCardRow = ({ stats }: StatCardRowProps) => {
  const { t, i18n } = useTranslation();
  const format = (value: number | string) =>
    typeof value === "number"
      ? new Intl.NumberFormat(i18n.language).format(value)
      : value;

  return (
    <Gallery hasGutter minWidths={{ default: "180px" }}>
      {stats.map(({ id, labelKey, value }) => (
        <Card key={id} isCompact data-testid={`lockhead-stat-${id}`}>
          <CardTitle>{t(labelKey)}</CardTitle>
          <CardBody>
            {value === undefined ? (
              <Skeleton screenreaderText={t("lockhead.loading")} />
            ) : (
              <span className="pf-v5-u-font-size-2xl">{format(value)}</span>
            )}
          </CardBody>
        </Card>
      ))}
    </Gallery>
  );
};
