import { getLocale } from "../../../i18n/core";
import { t } from "../../../i18n/core";
import { useI18n } from "../../../i18n/useI18n";
import type { DashboardOverviewResponse } from "../../../api/dashboard";

const formatChartDate = (value: string) =>
  new Intl.DateTimeFormat(getLocale(), {
    month: "short",
    day: "numeric",
  }).format(new Date(`${value}T12:00:00`));

export const InspectionTrendChart = ({
  data,
}: {
  data: DashboardOverviewResponse["inspectionTrend"];
}) => {
  useI18n();
  if (data.length === 0)
    return (
      <p className="py-16 text-center text-sm text-lt-muted">
        {t("No inspections in this range.")}
      </p>
    );
  const maximum = Math.max(...data.map((point) => point.inspectionCount), 1);
  return (
    <div className="overflow-x-auto pb-2">
      <div
        className="flex h-52 min-w-[560px] items-end gap-2"
        aria-label={t("Daily inspection count chart")}
      >
        {data.map((point) => (
          <div
            key={point.date}
            className="flex min-w-5 flex-1 flex-col items-center justify-end gap-2"
          >
            <span className="text-[10px] font-medium tabular-nums text-lt-muted">
              {point.inspectionCount}
            </span>
            <div
              className="w-full max-w-8 rounded-t-md bg-brand"
              style={{
                height: `${Math.max(4, (point.inspectionCount / maximum) * 132)}px`,
              }}
            />
            <span className="whitespace-nowrap text-[9px] text-lt-dim">
              {formatChartDate(point.date)}
            </span>
          </div>
        ))}
      </div>
    </div>
  );
};

export const ComplianceTrendChart = ({
  data,
}: {
  data: DashboardOverviewResponse["complianceTrend"];
}) => {
  useI18n();
  const points = data.filter(
    (point) =>
      point.averageBlockComplianceScore !== null &&
      point.eligibleSessionCount > 0,
  );
  if (points.length === 0)
    return (
      <p className="py-16 text-center text-sm text-lt-muted">
        {t("No eligible block-compliance-v2 scores in this range.")}
      </p>
    );
  const width = 600;
  const height = 170;
  const coordinates = points.map((point, index) => ({
    ...point,
    x:
      points.length === 1
        ? width / 2
        : 24 + (index / (points.length - 1)) * (width - 48),
    y:
      16 +
      ((100 - (point.averageBlockComplianceScore ?? 0)) / 100) * (height - 44),
  }));
  return (
    <div className="overflow-x-auto">
      <svg
        viewBox={`0 0 ${width} ${height}`}
        className="h-52 min-w-[560px] w-full"
        role="img"
        aria-label={t("Average block compliance percentage trend")}
      >
        {[0, 25, 50, 75, 100].map((score) => {
          const y = 16 + ((100 - score) / 100) * (height - 44);
          return (
            <g key={score}>
              <line
                x1="24"
                y1={y}
                x2={width - 24}
                y2={y}
                stroke="#e5e7eb"
                strokeWidth="1"
              />
              <text x="26" y={y - 4} fontSize="9" fill="#7c7c7c">
                {score}%
              </text>
            </g>
          );
        })}
        {coordinates.length > 1 && (
          <polyline
            fill="none"
            stroke="#3D8B41"
            strokeWidth="3"
            strokeLinejoin="round"
            points={coordinates
              .map((point) => `${point.x},${point.y}`)
              .join(" ")}
          />
        )}
        {coordinates.map((point) => (
          <g key={point.date}>
            <circle cx={point.x} cy={point.y} r="4" fill="#3D8B41">
              <title>
                {formatChartDate(point.date)}:{" "}
                {point.averageBlockComplianceScore?.toFixed(1)}%
              </title>
            </circle>
            <text
              x={point.x}
              y={height - 6}
              textAnchor="middle"
              fontSize="9"
              fill="#7c7c7c"
            >
              {formatChartDate(point.date)}
            </text>
          </g>
        ))}
      </svg>
    </div>
  );
};
