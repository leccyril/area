package dev.perimeter.core.entity;

public class DomainException extends RuntimeException {

    private final ProblemCode code;

    public DomainException(ProblemCode code, String detail) {
        super(detail);
        this.code = code;
    }

    public ProblemCode code() {
        return code;
    }
}
