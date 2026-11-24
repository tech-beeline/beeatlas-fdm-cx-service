/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.bi.BI;

import java.util.List;
import java.util.Optional;

@Repository
public interface BusinessInteractionRepository extends
        JpaRepository<BI, Long>,
        JpaSpecificationExecutor<BI> {

    @Query(value = "SELECT COUNT(*) FROM cx.cj " +
            "JOIN cx.cj_steps ON cj.id = cx.cj_steps.id_cj " +
            "JOIN cx.bi_in_cj_step ON cx.cj_steps.id = cx.bi_in_cj_step.id_cj_step " +
            "WHERE cx.bi_in_cj_step.id_bi = :id AND cx.cj.b_draft = false", nativeQuery = true)
    Long countByBiIdAndDraftFalse(@Param("id") Long id);

    @Query(value = "SELECT bi.* FROM cx.business_iteraction bi " +
            "JOIN cx.bi_in_cj_step bics ON bi.id = bics.id_bi " +
            "WHERE bics.id_bi in :ids and bics.id_cj_step = :cjStepId " +
            "ORDER BY bics.\"order\"", nativeQuery = true)
    List<BI> findAllByIdIn(Long cjStepId, List<Long> ids);

    List<BI> findAllByIdInAndDeletedDateIsNull(List<Long> ids);

    Optional<BI> findByIdAndDeletedDateIsNull(Long id);

    @Query(value = "SELECT DISTINCT bi.* FROM cx.business_iteraction bi " +
            "JOIN cx.bi_in_cj_step bics ON bics.id_bi = bi.id " +
            "JOIN cx.cj_steps cs ON cs.id = bics.id_cj_step " +
            "WHERE bi.id_bpmn = :idBpmn AND bi.deleted_date IS NULL AND cs.id_cj = :cjId " +
            "LIMIT 1", nativeQuery = true)
    BI findFirstByIdBpmnAndCjIdAndDeletedDateIsNull(@Param("idBpmn") String idBpmn, @Param("cjId") Long cjId);

    BI findByUniqueIdentAndDeletedDateIsNull(String id);
}