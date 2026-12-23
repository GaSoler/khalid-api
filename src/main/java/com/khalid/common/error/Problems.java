package com.khalid.common.error;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

/** Fábrica única do ProblemDetail (RFC 9457) com a propriedade extra "code". */
public final class Problems {

    private Problems() {
    }

    public static ProblemDetail of(HttpStatus status, ErrorCode code, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(status.getReasonPhrase());
        problem.setProperty("code", code.name());
        return problem;
    }
}
