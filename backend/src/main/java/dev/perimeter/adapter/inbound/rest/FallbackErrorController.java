package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.infrastructure.security.ProblemWriter;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Arrays;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class FallbackErrorController implements ErrorController {

    private static final int CLIENT_ERROR_FLOOR = 400;
    private static final int SERVER_ERROR_FLOOR = 500;

    @RequestMapping("/error")
    public ResponseEntity<ProblemDetail> error(HttpServletRequest request) {
        Object status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        Object path = request.getAttribute(RequestDispatcher.ERROR_REQUEST_URI);
        ProblemCode code = codeFor(status instanceof Integer value ? value : SERVER_ERROR_FLOOR);
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemWriter.problem(code, code.title(), path == null ? request.getRequestURI() : path.toString()));
    }

    private static ProblemCode codeFor(int status) {
        if (status >= SERVER_ERROR_FLOOR) {
            return ProblemCode.INTERNAL_ERROR;
        }
        return Arrays.stream(ProblemCode.values())
                .filter(code -> code.status() == status && code != ProblemCode.NOT_ALERT_OWNER)
                .findFirst()
                .orElse(status >= CLIENT_ERROR_FLOOR ? ProblemCode.VALIDATION_FAILED : ProblemCode.INTERNAL_ERROR);
    }
}
