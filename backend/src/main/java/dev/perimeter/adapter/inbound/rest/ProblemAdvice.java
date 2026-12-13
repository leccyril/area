package dev.perimeter.adapter.inbound.rest;

import dev.perimeter.core.entity.DomainException;
import dev.perimeter.core.entity.ProblemCode;
import dev.perimeter.infrastructure.security.ProblemWriter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ProblemAdvice {

    private static final Logger LOG = LoggerFactory.getLogger(ProblemAdvice.class);

    @ExceptionHandler(DomainException.class)
    ResponseEntity<ProblemDetail> onDomain(DomainException e, HttpServletRequest request) {
        return respond(e.code(), e.getMessage(), request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            ServletRequestBindingException.class})
    ResponseEntity<ProblemDetail> onBadRequest(Exception e, HttpServletRequest request) {
        return respond(ProblemCode.VALIDATION_FAILED, "The request could not be read", request);
    }

    @ExceptionHandler({NoHandlerFoundException.class, NoResourceFoundException.class,
            HttpRequestMethodNotSupportedException.class})
    ResponseEntity<ProblemDetail> onNotFound(Exception e, HttpServletRequest request) {
        return respond(ProblemCode.NOT_FOUND, "No such endpoint", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<ProblemDetail> onMediaType(Exception e, HttpServletRequest request) {
        return respond(ProblemCode.UNSUPPORTED_MEDIA_TYPE, "Content-Type is not supported", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> onUnexpected(Exception e, HttpServletRequest request) {
        LOG.error("Unhandled error on {} {}", request.getMethod(), request.getRequestURI(), e);
        return respond(ProblemCode.INTERNAL_ERROR, "An unexpected error occurred", request);
    }

    private static ResponseEntity<ProblemDetail> respond(ProblemCode code, String detail, HttpServletRequest request) {
        return ResponseEntity.status(code.status())
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .body(ProblemWriter.problem(code, detail, request.getRequestURI()));
    }
}
