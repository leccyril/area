package com.area.adapter.outbound.persistence;

import com.area.core.entity.RejectedLine;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RejectedLineRepository extends JpaRepository<RejectedLine, Long> {

    // Native: one statement for the whole batch. Generated ids would make Hibernate insert row by row.
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO rejected_line (request_id, line_no, code, detail, raw, raw_length)
            SELECT cast(:requestId AS text), line_no, code, detail, raw, raw_length
            FROM unnest(cast(:lines AS integer[]), cast(:codes AS text[]), cast(:details AS text[]),
                        cast(:raws AS text[]), cast(:lengths AS integer[]))
                 WITH ORDINALITY AS t(line_no, code, detail, raw, raw_length, position)
            ORDER BY position
            """)
    void insertAll(@Param("requestId") String requestId, @Param("lines") Integer[] lines,
            @Param("codes") String[] codes, @Param("details") String[] details, @Param("raws") String[] raws,
            @Param("lengths") Integer[] lengths);

    List<RejectedLine> findByIdLessThanOrderByIdDesc(Long id, Limit limit);
}
