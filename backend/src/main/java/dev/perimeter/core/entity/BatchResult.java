package dev.perimeter.core.entity;

import java.util.List;

public record BatchResult(int received, int accepted, int duplicates, int rejected, List<ParsedLine.Rejected> rejections) {
}
