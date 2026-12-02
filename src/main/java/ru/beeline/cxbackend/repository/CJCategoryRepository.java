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
import java.util.Optional;

@Repository
public interface CJCategoryRepository extends JpaRepository<CJCategory, Long> {

    boolean existsByNameAndParentIdIsNullAndDeletedDateIsNull(String name);

    boolean existsByNameAndParentIdAndDeletedDateIsNull(String name, Long parentId);

    boolean existsByNameAndParentIdIsNullAndDeletedDateIsNullAndIdNot(String name, Long id);

    boolean existsByNameAndParentIdAndDeletedDateIsNullAndIdNot(String name, Long parentId, Long id);

    Optional<CJCategory> findByIdAndDeletedDateIsNull(Long id);

    boolean existsByIdAndDeletedDateIsNull(Long id);

    List<CJCategory> findByDeletedDateIsNullOrderByIdAsc();

    /** Все дочерние id (включая soft-deleted) — для проверки циклов в графе parent_id. */
    @Query("select c.id from CJCategory c where c.parentId = :parentId")
    List<Long> findIdsByParentId(@Param("parentId") Long parentId);

    /** Только активные дочерние id — для expand фильтра и справочника. */
    @Query("select c.id from CJCategory c where c.parentId = :parentId and c.deletedDate is null")
    List<Long> findActiveIdsByParentId(@Param("parentId") Long parentId);

    List<CJCategory> findByParentIdAndDeletedDateIsNullOrderByIdAsc(Long parentId);

    @Query("select c from CJCategory c"
            + " where c.deletedDate is null"
            + " and c.id in (select r.categoryId from CJCategoryRelation r where r.cjId = :cjId)"
            + " order by c.id")
    List<CJCategory> findAllByCjIdOrderByIdAsc(@Param("cjId") Long cjId);
}
