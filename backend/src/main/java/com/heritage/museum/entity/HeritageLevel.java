package com.heritage.museum.entity;

/**
 * 非遗保护级别。
 */
public enum HeritageLevel {
    NATIONAL("国家级"),
    PROVINCIAL("省级"),
    MUNICIPAL("市级"),
    COUNTY("县级");

    private final String label;

    HeritageLevel(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
