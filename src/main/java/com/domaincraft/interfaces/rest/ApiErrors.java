package com.domaincraft.interfaces.rest;

import com.domaincraft.application.ModelNotFoundException;
import com.domaincraft.domain.exception.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestControllerAdvice
class ApiErrors {
    @ExceptionHandler
    ProblemDetail notFound(ModelNotFoundException e) { return problem(HttpStatus.NOT_FOUND, e); }

    @ExceptionHandler
    ProblemDetail wrongState(ModelStateException e) { return problem(HttpStatus.CONFLICT, e); }

    @ExceptionHandler
    ProblemDetail rule(DomainException e) { return problem(HttpStatus.UNPROCESSABLE_ENTITY, e); }

    @ExceptionHandler({IllegalArgumentException.class, NullPointerException.class})
    ProblemDetail badInput(RuntimeException e) { return problem(HttpStatus.BAD_REQUEST, e); }

    private ProblemDetail problem(HttpStatus status, Exception e) {
        return ProblemDetail.forStatusAndDetail(status, String.valueOf(e.getMessage()));
    }
}
