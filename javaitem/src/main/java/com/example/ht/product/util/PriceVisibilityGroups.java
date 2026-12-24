package com.example.ht.product.util;

import com.example.ht.product.entity.Product;

/** Copies the source product's price visibility without applying transfer overrides. */
public final class PriceVisibilityGroups {
    private PriceVisibilityGroups() {}

    public static void copy(Product source, Product target) {
        target.setPriceType(source.getPriceType());
        target.setPriceUsers(source.getPriceUsers());
        target.setPrice1Type(source.getPrice1Type());
        target.setPrice1Users(source.getPrice1Users());
        target.setPrice2Type(source.getPrice2Type());
        target.setPrice2Users(source.getPrice2Users());
        target.setPrice3Type(source.getPrice3Type());
        target.setPrice3Users(source.getPrice3Users());
        target.setPrice4Type(source.getPrice4Type());
        target.setPrice4Users(source.getPrice4Users());
    }
}
