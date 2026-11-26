/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJCriteriaValue;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface CJCriteriaValueRepository extends JpaRepository<CJCriteriaValue, Long> {

    @Query("select distinct v.cjId from CJCriteriaValue v where v.criteriaId = :criteriaId order by v.cjId")
    List<Long> findCjIdsByCriteriaId(@Param("criteriaId") Integer criteriaId);

    @Query("select distinct v.cjId from CJCriteriaValue v "
            + "where v.criteriaId = :criteriaId and v.grade in :grades")
    List<Long> findCjIdsByCriteriaIdAndGradeIn(@Param("criteriaId") Integer criteriaId,
                                               @Param("grades") Collection<Short> grades);

    Optional<CJCriteriaValue> findByCjIdAndCriteriaId(Long cjId, Integer criteriaId);

    List<CJCriteriaValue> findByCjIdOrderByCriteriaIdAsc(Long cjId);
}
