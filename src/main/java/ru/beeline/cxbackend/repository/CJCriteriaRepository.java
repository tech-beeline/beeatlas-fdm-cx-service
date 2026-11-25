/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJCriteria;

import java.util.List;
import java.util.Optional;

@Repository
public interface CJCriteriaRepository extends JpaRepository<CJCriteria, Integer> {

    List<CJCriteria> findAllByOrderByIdAsc();

    Optional<CJCriteria> findByNameIgnoreCase(String name);
}
