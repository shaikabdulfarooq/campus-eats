package com.campuseats.exception;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.ui.Model;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.net.URI;
import java.util.stream.Collectors;

@Slf4j
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ResourceNotFoundException.class)
    public Object handleNotFound(ResourceNotFoundException ex, HttpServletRequest req,
                                 HttpServletResponse res, Model model) {
        return respond(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "error/404", req, res, model);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public Object handleNoStaticResource(NoResourceFoundException ex, HttpServletRequest req,
                                         HttpServletResponse res, Model model) {
        return respond(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage(), "error/404", req, res, model);
    }

    @ExceptionHandler({UnauthorizedAccessException.class, AccessDeniedException.class})
    public Object handleForbidden(Exception ex, HttpServletRequest req,
                                  HttpServletResponse res, Model model) {
        return respond(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage(), "error/403", req, res, model);
    }

    @ExceptionHandler({
            InsufficientStockException.class,
            InvalidOrderTransitionException.class,
            CartItemStaleException.class
    })
    public Object handleConflict(RuntimeException ex, HttpServletRequest req,
                                 HttpServletResponse res, Model model) {
        return respond(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), "error/500", req, res, model);
    }

    @ExceptionHandler({IllegalArgumentException.class, IllegalStateException.class})
    public Object handleBadRequest(RuntimeException ex, HttpServletRequest req,
                                   HttpServletResponse res, Model model) {
        return respond(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage(), "error/500", req, res, model);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Object handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req,
                                   HttpServletResponse res, Model model) {
        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return respond(HttpStatus.BAD_REQUEST, "Validation Failed", detail, "error/500", req, res, model);
    }

    @ExceptionHandler(Exception.class)
    public Object handleGeneric(Exception ex, HttpServletRequest req,
                                HttpServletResponse res, Model model) {
        log.error("Unhandled exception on {} {}", req.getMethod(), req.getRequestURI(), ex);
        return respond(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error",
                "An unexpected error occurred.", "error/500", req, res, model);
    }

    private Object respond(HttpStatus status, String title, String detail, String viewName,
                           HttpServletRequest req, HttpServletResponse res, Model model) {
        if (isApiRequest(req)) {
            ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
            pd.setTitle(title);
            pd.setInstance(URI.create(req.getRequestURI()));
            return ResponseEntity.status(status).body(pd);
        }
        res.setStatus(status.value());
        model.addAttribute("status", status.value());
        model.addAttribute("error", title);
        model.addAttribute("message", detail);
        model.addAttribute("path", req.getRequestURI());
        return viewName;
    }

    private boolean isApiRequest(HttpServletRequest req) {
        String uri = req.getRequestURI();
        String accept = req.getHeader("Accept");
        return uri.startsWith("/api/")
                || (accept != null && accept.contains("application/json") && !accept.contains("text/html"));
    }
}
