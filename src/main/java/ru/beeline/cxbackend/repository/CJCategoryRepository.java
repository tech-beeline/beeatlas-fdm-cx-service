/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJCategory;

import java.util.List;

@Repository
public interface CJCategoryRepository extends JpaRepository<CJCategory, Long> {

    boolean existsByNameAndParentIdIsNull(String name);

    boolean existsByNameAndParentId(String name, Long parentId);

    boolean existsByNameAndParentIdIsNullAndIdNot(String name, Long id);

    boolean existsByNameAndParentIdAndIdNot(String name, Long parentId, Long id);

    @Query("select c.id from CJCategory c where c.parentId = :parentId")
    List<Long> findIdsByParentId(@Param("parentId") Long parentId);

    List<CJCategory> findByParentIdOrderByIdAsc(Long parentId);
}
