package com.area.adapter.inbound.rest;

import com.area.core.entity.ErrorCode;
import com.area.infrastructure.security.ProblemWriter;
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
        ErrorCode code = codeFor(status instanceof Integer value ? value : SERVER_ERROR_FLOOR);
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemWriter.problem(code, code.title(), path == null ? request.getRequestURI() : path.toString()));
    }

    private static ErrorCode codeFor(int status) {
        if (status >= SERVER_ERROR_FLOOR) {
            return ErrorCode.INTERNAL_ERROR;
        }
        return Arrays.stream(ErrorCode.values())
                .filter(code -> code.status() == status && code != ErrorCode.NOT_ALERT_OWNER)
                .findFirst()
                .orElse(status >= CLIENT_ERROR_FLOOR ? ErrorCode.VALIDATION_FAILED : ErrorCode.INTERNAL_ERROR);
    }
}
