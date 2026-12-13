package dev.perimeter.core.entity;

public sealed interface ParsedLine {

    int line();

    record Valid(int line, Report report) implements ParsedLine {
    }

    record Rejected(int line, RejectionCode code, String detail, String raw) implements ParsedLine {
    }
}
