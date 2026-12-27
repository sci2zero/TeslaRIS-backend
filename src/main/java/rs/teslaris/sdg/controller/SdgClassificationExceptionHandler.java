package rs.teslaris.sdg.controller;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import rs.teslaris.core.util.exceptionhandling.ErrorObject;
import rs.teslaris.core.util.session.TraceMDCKeys;
import rs.teslaris.sdg.exception.SdgClassificationNotConfiguredException;

@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SdgClassificationExceptionHandler {

    @ResponseStatus(HttpStatus.CONFLICT)
    @ExceptionHandler(SdgClassificationNotConfiguredException.class)
    ErrorObject handleSdgClassificationNotConfigured(HttpServletRequest request,
                                                     SdgClassificationNotConfiguredException ex) {
        try {
            return new ErrorObject(request, ex.getMessage(), HttpStatus.CONFLICT);
        } finally {
            MDC.remove(TraceMDCKeys.UNHANDLED_TRACING_CONTEXT_ID);
        }
    }
}
