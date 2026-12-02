/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import ru.beeline.cxbackend.domain.bi.BI;
import ru.beeline.cxbackend.domain.bi.BiStep;
import ru.beeline.cxbackend.domain.bi.BiStepTypeEnum;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BiStepRepository extends JpaRepository<BiStep, Integer> {
    Optional<BiStep> findByBiAndBpmnIdAndStepType(BI bi, String bpmnId, BiStepTypeEnum biStepTypeEnum);

    @Query("SELECT bs FROM BiStep bs WHERE bs.bi = :bi")
    List<BiStep> findByBi(@Param("bi") BI bi);

    List<BiStep> findByBiIn(List<BI> bi);

    List<BiStep> findAllByIdIn(Collection<Integer> biStepIds);

    Optional<BiStep> findByUniqueIdent(String uniqueIdent);

    @Query(value = """
            SELECT bs.*
            FROM cx.bi_steps bs
            WHERE lower(btrim(bs.unique_ident)) = lower(btrim(:code))
            """, nativeQuery = true)
    Optional<BiStep> findByNormalizedUniqueIdent(@Param("code") String code);

    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = """
            UPDATE cx.bi_steps
            SET reference_process_type = CAST(:referenceProcessType AS text),
                reference_process_code = CAST(:referenceProcessCode AS text)
            WHERE lower(btrim(unique_ident)) = lower(btrim(:code))
            """, nativeQuery = true)
    int updateReferenceProcessByCode(@Param("code") String code,
                                     @Param("referenceProcessType") String referenceProcessType,
                                     @Param("referenceProcessCode") String referenceProcessCode);
}
