package com.detector.report;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

/**
 * Encapsulates safe file persistence for generated reports.
 * Ensures parent directories are created defensively and manages file streams with try-with-resources.
 */
public class ReportWriter {
    private final String outputDirectory;

    public ReportWriter(String outputDirectory) {
        this.outputDirectory = Objects.requireNonNull(outputDirectory, "Output directory cannot be null");
        ensureOutputDirectoryExists();
    }

    public void ensureOutputDirectoryExists() {
        File dir = new File(outputDirectory);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    /**
     * Writes textual content to a target file within the configured output directory.
     *
     * @param filename target file name
     * @param content  text content to write
     * @return created File object
     * @throws IOException if writing fails
     */
    public File writeReport(String filename, String content) throws IOException {
        if (filename == null || filename.trim().isEmpty()) {
            throw new IllegalArgumentException("Report filename cannot be null or empty.");
        }
        ensureOutputDirectoryExists();
        File dir = new File(outputDirectory);
        if (!dir.exists() || !dir.isDirectory()) {
            throw new IOException("Reports output directory is not accessible: " + dir.getAbsolutePath());
        }

        File targetFile = new File(dir, filename.trim());
        String safeContent = (content != null) ? content : "";

        try (PrintWriter writer = new PrintWriter(
                new OutputStreamWriter(new FileOutputStream(targetFile), StandardCharsets.UTF_8))) {
            writer.print(safeContent);
            writer.flush();
        }

        return targetFile;
    }

    public String getOutputDirectory() {
        return outputDirectory;
    }
}
