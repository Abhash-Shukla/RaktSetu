package lifeline.eval.study;

import lifeline.eval.metric.TidyMetricRow;
import lifeline.eval.runner.ExperimentRunner;
import lifeline.eval.stats.EvaluationDatasetType;
import lifeline.eval.stats.StatisticalAnalyzer;
import lifeline.eval.stats.StatisticalComparison;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;

/**
 * Shared artifact persistence helper for Phase 6b studies (tidy CSV, statistical summary, manifest).
 */
public final class StudyArtifactWriter {

    private StudyArtifactWriter() {
    }

    public static void sortTidyRows(List<TidyMetricRow> rows) {
        rows.sort(Comparator
            .comparing(TidyMetricRow::experiment)
            .thenComparing(TidyMetricRow::system)
            .thenComparing(TidyMetricRow::responseModel)
            .thenComparingLong(TidyMetricRow::seed)
            .thenComparing(TidyMetricRow::metric)
        );
    }

    public static void writeTidyCsv(List<TidyMetricRow> rows, Path csvPath) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(csvPath, StandardCharsets.UTF_8))) {
            writer.println(TidyMetricRow.csvHeader());
            for (TidyMetricRow row : rows) {
                writer.println(row.toCsvLine());
            }
        }
    }

    public static void writeStatsCsv(List<StatisticalComparison> comparisons, Path statCsvPath) throws IOException {
        try (PrintWriter writer = new PrintWriter(Files.newBufferedWriter(statCsvPath, StandardCharsets.UTF_8))) {
            writer.println(StatisticalComparison.csvHeader());
            for (StatisticalComparison sc : comparisons) {
                writer.println(sc.toCsvLine());
            }
        }
    }

    public static void writeManifest(
        Path manifestPath,
        String experiment,
        Path configPath,
        EvaluationDatasetType datasetType,
        List<String> systems,
        List<String> responseModels,
        List<Long> seeds,
        Instant startTime,
        Instant endTime,
        double durationSeconds,
        int totalRuns,
        int worldGenerations,
        String csvFile,
        String statSummaryFile,
        Map<String, String> extraFields
    ) throws IOException {
        String gitCommit = ExperimentRunner.resolveGitCommit();
        String configHash = ExperimentRunner.computeConfigHash(configPath);

        StringBuilder sb = new StringBuilder();
        sb.append("{\n");
        sb.append(String.format("  \"git_commit\": \"%s\",\n", gitCommit));
        sb.append(String.format("  \"config_hash\": \"%s\",\n", configHash));
        sb.append(String.format("  \"experiment\": \"%s\",\n", experiment));
        sb.append(String.format("  \"dataset_type\": \"%s\",\n", datasetType.name()));
        sb.append(String.format("  \"systems\": %s,\n", toJsonArray(systems)));
        sb.append(String.format("  \"response_models\": %s,\n", toJsonArray(responseModels)));
        sb.append(String.format("  \"seeds\": %s,\n", seeds));
        sb.append(String.format("  \"timestamp_start\": \"%s\",\n", startTime));
        sb.append(String.format("  \"timestamp_end\": \"%s\",\n", endTime));
        sb.append(String.format(Locale.ROOT, "  \"duration_seconds\": %.3f,\n", durationSeconds));
        sb.append(String.format("  \"total_runs\": %d,\n", totalRuns));
        sb.append(String.format("  \"world_generations\": %d,\n", worldGenerations));
        sb.append(String.format("  \"csv_file\": \"%s\",\n", csvFile));
        sb.append(String.format("  \"statistical_summary_file\": %s", statSummaryFile != null ? "\"" + statSummaryFile + "\"" : "null"));
        if (extraFields != null) {
            for (Map.Entry<String, String> e : extraFields.entrySet()) {
                sb.append(",\n  \"").append(e.getKey()).append("\": ").append(e.getValue());
            }
        }
        sb.append("\n}\n");
        Files.writeString(manifestPath, sb.toString(), StandardCharsets.UTF_8);
    }

    private static String toJsonArray(List<String> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append("\"").append(list.get(i)).append("\"");
            if (i < list.size() - 1) sb.append(", ");
        }
        sb.append("]");
        return sb.toString();
    }
}
