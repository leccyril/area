package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.BatchResult;
import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ParsedLine;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.core.usecase.IngestBatchUseCase;
import dev.perimeter.core.usecase.NdjsonReader;
import dev.perimeter.infrastructure.configuration.IngestMetrics;
import dev.perimeter.infrastructure.configuration.RequestIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import org.springframework.http.InvalidMediaTypeException;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class IngestController {

    private static final MediaType NDJSON = MediaType.parseMediaType("application/x-ndjson");
    private static final int MAX_BODY_BYTES = 5 * 1024 * 1024;
    private static final int MAX_LINES = 1000;

    private final NdjsonReader reader;
    private final IngestBatchUseCase ingest;
    private final IngestMetrics metrics;

    public IngestController(NdjsonReader reader, IngestBatchUseCase ingest, IngestMetrics metrics) {
        this.reader = reader;
        this.ingest = ingest;
        this.metrics = metrics;
    }

    @PostMapping("/api/v1/reports/batch")
    public BatchResponse batch(HttpServletRequest request) throws IOException {
        requireNdjson(request.getContentType());
        List<ParsedLine> lines = reader.read(readBody(request));
        if (lines.size() > MAX_LINES) {
            throw new DomainException(ProblemCode.PAYLOAD_TOO_LARGE, "A batch holds at most " + MAX_LINES + " lines");
        }
        BatchResult result = metrics.record(() -> ingest.ingest(lines, RequestIdFilter.current()));
        return BatchResponse.of(result);
    }

    private static void requireNdjson(String contentType) {
        try {
            if (contentType != null && NDJSON.equalsTypeAndSubtype(MediaType.parseMediaType(contentType))) {
                return;
            }
        } catch (InvalidMediaTypeException e) {
            throw new DomainException(ProblemCode.UNSUPPORTED_MEDIA_TYPE, "Content-Type must be application/x-ndjson");
        }
        throw new DomainException(ProblemCode.UNSUPPORTED_MEDIA_TYPE, "Content-Type must be application/x-ndjson");
    }

    private static byte[] readBody(HttpServletRequest request) throws IOException {
        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            throw tooLarge();
        }
        try (InputStream body = request.getInputStream()) {
            byte[] bytes = body.readNBytes(MAX_BODY_BYTES + 1);
            if (bytes.length > MAX_BODY_BYTES) {
                throw tooLarge();
            }
            return bytes;
        }
    }

    private static DomainException tooLarge() {
        return new DomainException(ProblemCode.PAYLOAD_TOO_LARGE, "A batch holds at most 5 MB");
    }

    public record BatchResponse(int received, int accepted, int duplicates, int rejected, List<RejectionDto> rejections) {

        static BatchResponse of(BatchResult result) {
            List<RejectionDto> rejections = result.rejections().stream()
                    .map(line -> new RejectionDto(line.line(), line.code().name(), line.detail()))
                    .toList();
            return new BatchResponse(result.received(), result.accepted(), result.duplicates(), result.rejected(), rejections);
        }
    }

    public record RejectionDto(int line, String code, String detail) {
    }
}
