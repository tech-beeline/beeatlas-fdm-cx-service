/*
 * Copyright (c) 2024 PJSC VimpelCom
 */

package ru.beeline.cxbackend.domain.cj;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.SequenceGenerator;
import javax.persistence.Table;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cj_category_relations", schema = "cx")
public class CJCategoryRelation {

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "cj_category_relations_id_generator")
    @SequenceGenerator(name = "cj_category_relations_id_generator", sequenceName = "cj_category_relations_id_seq", allocationSize = 1)
    private Long id;

    @Column(name = "id_cj", nullable = false)
    private Long cjId;

    @Column(name = "id_category", nullable = false)
    private Long categoryId;
}
