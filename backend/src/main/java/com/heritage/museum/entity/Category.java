package com.heritage.museum.entity;

import org.hibernate.annotations.ColumnDefault;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 非遗门类（分类字典）。停用后前台不再展示，也不能再被选用；已关联展品的分类不能删除。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "heritage_category")
public class Category extends BaseEntity {

    @Column(nullable = false, unique = true, length = 32)
    private String name;

    @Column(length = 200)
    private String description;

    /** 越小越靠前 */
    @ColumnDefault("0")
    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private boolean enabled = true;
}
