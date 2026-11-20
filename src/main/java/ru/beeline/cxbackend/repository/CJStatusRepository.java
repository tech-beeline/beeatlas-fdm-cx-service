/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import ru.beeline.cxbackend.domain.cj.CJStatus;

import java.util.List;

@Repository
public interface CJStatusRepository extends JpaRepository<CJStatus, Long> {

    List<CJStatus> findAllByOrderByIdAsc();

    boolean existsByCodeIgnoreCase(String code);

    boolean existsByNameIgnoreCase(String name);
}
