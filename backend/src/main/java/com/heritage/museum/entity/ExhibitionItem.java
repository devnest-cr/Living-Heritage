package com.heritage.museum.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * 展览中的一个展品（展品编排）。同一展览里一个展品只出现一次，sortOrder 从 0 开始，
 * note 是这件展品在本展览里的解说文字。
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "exhibition_item",
        uniqueConstraints = @UniqueConstraint(name = "uk_exhibition_item", columnNames = {"exhibition_id", "item_id"}),
        indexes = @Index(name = "idx_exhibition_item_item", columnList = "item_id"))
public class ExhibitionItem extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "exhibition_id", nullable = false, updatable = false)
    private Exhibition exhibition;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "item_id", nullable = false, updatable = false)
    private HeritageItem item;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(length = 500)
    private String note;

    public ExhibitionItem(Exhibition exhibition, HeritageItem item) {
        this.exhibition = exhibition;
        this.item = item;
    }
}
