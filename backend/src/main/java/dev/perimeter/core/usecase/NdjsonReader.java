package dev.perimeter.core.usecase;

import dev.perimeter.core.entity.ParsedLine;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class NdjsonReader {

    private static final byte LINE_FEED = '\n';
    private static final String BYTE_ORDER_MARK = "﻿";

    private final ReportLineParser parser;

    public NdjsonReader(ReportLineParser parser) {
        this.parser = parser;
    }

    public List<ParsedLine> read(byte[] body) {
        List<ParsedLine> lines = new ArrayList<>();
        int start = 0;
        for (int i = 0; i <= body.length; i++) {
            if (i == body.length || body[i] == LINE_FEED) {
                addLine(lines, body, start, i - start);
                start = i + 1;
            }
        }
        return lines;
    }

    private void addLine(List<ParsedLine> lines, byte[] body, int offset, int length) {
        String lossy = new String(body, offset, length, StandardCharsets.UTF_8);
        String text = (lines.isEmpty() && lossy.startsWith(BYTE_ORDER_MARK) ? lossy.substring(1) : lossy).strip();
        if (text.isEmpty()) {
            return;
        }
        int line = lines.size() + 1;
        lines.add(isValidUtf8(body, offset, length) ? parser.parse(line, text) : parser.undecodable(line, text));
    }

    private static boolean isValidUtf8(byte[] body, int offset, int length) {
        try {
            StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(body, offset, length));
            return true;
        } catch (CharacterCodingException e) {
            return false;
        }
    }
}
