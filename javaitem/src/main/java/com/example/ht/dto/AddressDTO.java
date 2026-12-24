package com.example.ht.dto;

import lombok.Data;

/**
 * 收货地址传输对象
 */
@Data
public class AddressDTO {
    private Long id;
    private String name;
    private String mobile; // 与前端字段对齐
    private String phone;  // 兼容字段
    private String province;
    private String city;
    private String area;
    private String address;
    private Boolean isDefault;
    private Integer addressType; // 0=收货地址(买家), 1=发货/退货地址(卖家)
}

