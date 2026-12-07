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
  /** Color of the KPI number; "default" renders dark slate. */
  tone?: "default" | "success" | "danger" | "warning";
  /** Message key of the caption under the KPI number. */
  captionKey?: string;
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
    <Gallery
      hasGutter
      minWidths={{ default: "100%", sm: "200px", xl: "220px" }}
    >
      {stats.map(({ id, labelKey, value, tone = "default", captionKey }) => (
        <Card
          key={id}
          isCompact
          className={`lh-stat-card lh-stat-card--${tone}`}
          data-testid={`lockhead-stat-${id}`}
        >
          <CardTitle>{t(labelKey)}</CardTitle>
          <CardBody>
            {value === undefined ? (
              <Skeleton screenreaderText={t("lockhead.loading")} />
            ) : (
              <>
                <span
                  className={`pf-v5-u-font-size-2xl lh-stat-card__value lh-stat-card__value--${tone}`}
                >
                  {format(value)}
                </span>
                {captionKey && (
                  <div className="lh-stat-card__caption">{t(captionKey)}</div>
                )}
              </>
            )}
          </CardBody>
        </Card>
      ))}
    </Gallery>
  );
};
