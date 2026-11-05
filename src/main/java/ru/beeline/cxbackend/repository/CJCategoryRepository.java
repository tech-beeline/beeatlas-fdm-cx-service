/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJCategory;

@Repository
public interface CJCategoryRepository extends JpaRepository<CJCategory, Long> {

    boolean existsByNameAndParentIdIsNull(String name);

    boolean existsByNameAndParentId(String name, Long parentId);
}
