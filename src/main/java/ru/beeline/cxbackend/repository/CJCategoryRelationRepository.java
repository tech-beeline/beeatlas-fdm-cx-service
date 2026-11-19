/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJCategoryRelation;

import java.util.Collection;
import java.util.List;

@Repository
public interface CJCategoryRelationRepository extends JpaRepository<CJCategoryRelation, Long> {

    @Query("select r.cjId from CJCategoryRelation r where r.categoryId = :categoryId order by r.cjId")
    List<Long> findCjIdsByCategoryId(@Param("categoryId") Long categoryId);

    @Query("select distinct r.cjId from CJCategoryRelation r where r.categoryId in :categoryIds")
    List<Long> findCjIdsByCategoryIdIn(@Param("categoryIds") Collection<Long> categoryIds);

    List<CJCategoryRelation> findAllByCjId(Long cjId);
}
