package org.termx.terminology.terminology.codesystem;

import io.micronaut.context.annotation.Value;
import jakarta.inject.Singleton;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.termx.terminology.ApiError;

/**
 * Refuses to build a whole code system version in memory when the version is too large for that.
 *
 * <p>Some paths load every concept of a version, build the whole result as one object graph, and
 * then turn it into one String or byte[]. These are the GitHub / DevOps export of a CodeSystem
 * resource and the concept CSV/XLSX export. For a version the size of LOINC (~100k concepts with
 * designations and ~40 properties each), that is several copies of a resource that is hundreds of
 * MB. On the 1.8 GB heap these servers run with, that is an OutOfMemoryError. The image runs with
 * {@code ExitOnOutOfMemoryError}, so the container restarts and leaves a heap dump behind.
 *
 * <p>The ceiling is the same knob the FHIR read already uses
 * ({@code termx.fhir.codesystem.read.max-inline-entities}, see {@code CodeSystemResourceStorage}),
 * so one setting decides how big a version this server will hold in memory in one piece.
 */
@Slf4j
@Singleton
public class CodeSystemSizeGuard {
  public static final int DEFAULT_MAX_INLINE_CONCEPTS = 50_000;

  private final int maxInlineConcepts;

  public CodeSystemSizeGuard(@Value("${termx.fhir.codesystem.read.max-inline-entities:50000}") int maxInlineConcepts) {
    this.maxInlineConcepts = maxInlineConcepts;
  }

  public int getMaxInlineConcepts() {
    return maxInlineConcepts;
  }

  /**
   * Throws {@link ApiError#TE810} when {@code total} concepts are too many to build in one piece.
   * A null total (unknown) passes: the guard only stops what it can see is too big.
   */
  public void requireInlineable(String operation, String codeSystem, String version, Integer total) {
    if (total == null || total <= maxInlineConcepts) {
      return;
    }
    log.warn("{} refused for CodeSystem {} version {}: {} concepts exceeds the inline limit {} "
        + "(termx.fhir.codesystem.read.max-inline-entities)", operation, codeSystem, version, total, maxInlineConcepts);
    throw ApiError.TE810.toApiException(Map.of(
        "operation", operation,
        "codeSystem", codeSystem,
        "version", String.valueOf(version),
        "total", total,
        "limit", maxInlineConcepts));
  }
}
