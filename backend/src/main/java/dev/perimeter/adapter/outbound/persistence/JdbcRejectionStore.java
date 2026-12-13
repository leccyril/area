package dev.perimeter.adapter.outbound.persistence;

import dev.perimeter.core.entity.ParsedLine;
import dev.perimeter.core.entity.RejectedLine;
import dev.perimeter.core.entity.RejectionCode;
import dev.perimeter.core.port.RejectionStore;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcRejectionStore implements RejectionStore {

    private final JdbcTemplate jdbc;

    public JdbcRejectionStore(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(String requestId, List<ParsedLine.Rejected> rejections) {
        if (rejections.isEmpty()) {
            return;
        }
        jdbc.batchUpdate(
                "INSERT INTO rejected_line (request_id, line_no, code, detail, raw, raw_length) VALUES (?, ?, ?, ?, ?, ?)",
                rejections, rejections.size(), (statement, rejection) -> {
                    statement.setString(1, requestId);
                    statement.setInt(2, rejection.line());
                    statement.setString(3, rejection.code().name());
                    statement.setString(4, rejection.detail());
                    statement.setString(5, rejection.raw());
                    statement.setInt(6, rejection.raw().length());
                });
    }

    @Override
    public List<RejectedLine> findPage(long beforeId, int limit) {
        return jdbc.query("""
                SELECT rejected_id, received_at, request_id, line_no, code, detail, raw, raw_length
                FROM rejected_line WHERE rejected_id < ? ORDER BY rejected_id DESC LIMIT ?
                """,
                (row, index) -> new RejectedLine(row.getLong("rejected_id"), row.getTimestamp("received_at").toInstant(),
                        row.getString("request_id"), row.getInt("line_no"), RejectionCode.valueOf(row.getString("code")),
                        row.getString("detail"), row.getString("raw"), row.getInt("raw_length")),
                beforeId, limit);
    }
}
